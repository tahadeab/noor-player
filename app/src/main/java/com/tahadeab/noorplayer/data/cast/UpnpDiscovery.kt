package com.tahadeab.noorplayer.data.cast

import android.content.Context
import android.net.wifi.WifiManager
import android.util.Xml
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URL
import java.util.concurrent.TimeUnit

/** Minimal SSDP/UPnP discovery for DLNA media servers and renderers on the local network. */
object UpnpDiscovery {
    private const val SSDP_ADDR = "239.255.255.250"
    private const val SSDP_PORT = 1900

    private val searchTargets = listOf(
        "urn:schemas-upnp-org:device:MediaServer:1",
        "urn:schemas-upnp-org:device:MediaRenderer:1"
    )

    private fun httpClient() = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .build()

    /**
     * Sends SSDP M-SEARCH probes and resolves device descriptions.
     * Blocking: call from an IO dispatcher. Returns an empty list when nothing is found.
     */
    fun discover(context: Context, timeoutMs: Int = 2500): List<UpnpDevice> {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val multicastLock = wifi?.createMulticastLock("noor-dlna")?.apply {
            setReferenceCounted(false)
            runCatching { acquire() }
        }
        try {
            val locations = linkedSetOf<String>()
            DatagramSocket().use { socket ->
                socket.broadcast = true
                socket.soTimeout = 350
                val group = InetAddress.getByName(SSDP_ADDR)
                for (st in searchTargets) {
                    val message = buildString {
                        append("M-SEARCH * HTTP/1.1\r\n")
                        append("HOST: $SSDP_ADDR:$SSDP_PORT\r\n")
                        append("MAN: \"ssdp:discover\"\r\n")
                        append("MX: 1\r\n")
                        append("ST: $st\r\n")
                        append("USER-AGENT: Android/UPnP NoorPlayer/1.0\r\n")
                        append("\r\n")
                    }
                    val bytes = message.toByteArray(Charsets.UTF_8)
                    runCatching { socket.send(DatagramPacket(bytes, bytes.size, group, SSDP_PORT)) }
                }
                val deadline = System.currentTimeMillis() + timeoutMs
                val buffer = ByteArray(4096)
                while (System.currentTimeMillis() < deadline) {
                    val packet = DatagramPacket(buffer, buffer.size)
                    try {
                        socket.receive(packet)
                    } catch (e: SocketTimeoutException) {
                        continue
                    }
                    val response = String(packet.data, 0, packet.length, Charsets.UTF_8)
                    val location = response.lineSequence()
                        .firstOrNull { it.startsWith("LOCATION:", ignoreCase = true) }
                        ?.substringAfter(':')
                        ?.trim()
                    if (!location.isNullOrBlank() && location.startsWith("http", ignoreCase = true)) {
                        locations.add(location)
                    }
                }
            }

            if (locations.isEmpty()) return emptyList()
            val client = httpClient()
            return locations.mapNotNull { location ->
                runCatching {
                    val request = Request.Builder().url(location).get().build()
                    client.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) return@use null
                        response.body?.string()
                    }
                }.getOrNull()?.let { xml -> parseDeviceDescription(location, xml) }
            }.distinctBy { it.udn.ifBlank { it.location } }
        } catch (e: Exception) {
            return emptyList()
        } finally {
            runCatching { multicastLock?.release() }
        }
    }

    /** Parses a UPnP device description XML document into a [UpnpDevice]. */
    fun parseDeviceDescription(location: String, xml: String): UpnpDevice? {
        return runCatching {
            val parser = Xml.newPullParser()
            parser.setInput(StringReader(xml))

            var deviceDepth = 0
            var deviceType = ""
            var friendlyName = ""
            var udn = ""
            var currentTag: String? = null
            var currentServiceType: String? = null
            var currentControlUrl: String? = null
            var contentDirType: String? = null
            var contentDirUrl: String? = null
            var avTransportType: String? = null
            var avTransportUrl: String? = null

            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                val local = localName(parser.name)
                when (event) {
                    XmlPullParser.START_TAG -> {
                        if (local == "device") {
                            deviceDepth++
                        } else if (deviceDepth == 1) {
                            currentTag = local
                            if (local == "service") {
                                currentServiceType = null
                                currentControlUrl = null
                            }
                        }
                    }
                    XmlPullParser.TEXT -> {
                        if (deviceDepth == 1 && currentTag != null) {
                            val text = parser.text?.trim().orEmpty()
                            when (currentTag) {
                                "deviceType" -> if (deviceType.isEmpty()) deviceType = text
                                "friendlyName" -> if (friendlyName.isEmpty()) friendlyName = text
                                "UDN" -> if (udn.isEmpty()) udn = text
                                "serviceType" -> currentServiceType = text
                                "controlURL" -> currentControlUrl = text
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (local == "service" && deviceDepth == 1) {
                            val absUrl = currentControlUrl?.let { resolveUrl(location, it) }
                            when {
                                currentServiceType?.contains("ContentDirectory", ignoreCase = true) == true && contentDirUrl == null -> {
                                    contentDirType = currentServiceType
                                    contentDirUrl = absUrl
                                }
                                currentServiceType?.contains("AVTransport", ignoreCase = true) == true && avTransportUrl == null -> {
                                    avTransportType = currentServiceType
                                    avTransportUrl = absUrl
                                }
                            }
                            currentServiceType = null
                            currentControlUrl = null
                        }
                        if (local == "device") deviceDepth--
                        if (deviceDepth == 1 && local == currentTag) currentTag = null
                    }
                }
                event = parser.next()
            }

            if (deviceType.isEmpty() && friendlyName.isEmpty()) return null
            UpnpDevice(
                name = friendlyName.ifBlank { "DLNA device" },
                udn = udn,
                location = location,
                deviceType = deviceType,
                contentDirectoryControlUrl = contentDirUrl,
                contentDirectoryServiceType = contentDirType,
                avTransportControlUrl = avTransportUrl,
                avTransportServiceType = avTransportType
            )
        }.getOrNull()
    }

    internal fun localName(name: String?): String? = name?.substringAfter(':')

    internal fun resolveUrl(base: String, relative: String): String {
        return runCatching {
            if (relative.startsWith("http", ignoreCase = true)) relative else URL(URL(base), relative).toString()
        }.getOrDefault(relative)
    }
}
