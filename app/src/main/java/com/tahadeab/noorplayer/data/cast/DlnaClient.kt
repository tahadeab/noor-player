package com.tahadeab.noorplayer.data.cast

import android.util.Xml
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.util.concurrent.TimeUnit

/** SOAP client for DLNA ContentDirectory browsing and AVTransport playback control. */
object DlnaClient {
    private const val XML_MEDIA_TYPE = "text/xml; charset=\"utf-8\""
    private const val DEFAULT_CONTENT_DIRECTORY = "urn:schemas-upnp-org:service:ContentDirectory:1"
    private const val DEFAULT_AV_TRANSPORT = "urn:schemas-upnp-org:service:AVTransport:1"

    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .writeTimeout(4, TimeUnit.SECONDS)
        .build()

    private fun envelope(serviceType: String, action: String, argsXml: String): String =
        "<?xml version=\"1.0\" encoding=\"utf-8\"?>" +
            "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" " +
            "s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">" +
            "<s:Body><u:$action xmlns:u=\"$serviceType\">$argsXml</u:$action></s:Body></s:Envelope>"

    private fun call(controlUrl: String, serviceType: String, action: String, argsXml: String): String {
        val body = envelope(serviceType, action, argsXml)
        val request = Request.Builder()
            .url(controlUrl)
            .post(body.toRequestBody(XML_MEDIA_TYPE.toMediaType()))
            .header("SOAPACTION", "\"$serviceType#$action\"")
            .build()
        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                error("UPnP $action failed (${response.code})")
            }
            return text
        }
    }

    /** Browses one ContentDirectory object. Blocking; call from an IO dispatcher. */
    fun browse(server: UpnpDevice, objectId: String = "0"): List<DlnaEntry> {
        val controlUrl = server.contentDirectoryControlUrl ?: return emptyList()
        val serviceType = server.contentDirectoryServiceType ?: DEFAULT_CONTENT_DIRECTORY
        val args = "<ObjectID>${xmlEscape(objectId)}</ObjectID>" +
            "<BrowseFlag>BrowseDirectChildren</BrowseFlag>" +
            "<Filter>*</Filter>" +
            "<StartingIndex>0</StartingIndex>" +
            "<RequestedCount>60</RequestedCount>" +
            "<SortCriteria></SortCriteria>"
        val responseXml = call(controlUrl, serviceType, "Browse", args)
        val didl = extractElementText(responseXml, "Result") ?: return emptyList()
        return parseDidl(didl)
    }

    /**
     * Tells a renderer (TV / speaker) to play [mediaUrl].
     * Returns a [Result] so the UI can surface failures without crashing.
     */
    fun castToRenderer(
        renderer: UpnpDevice,
        mediaUrl: String,
        title: String,
        mimeType: String? = null
    ): Result<Unit> = runCatching {
        val controlUrl = renderer.avTransportControlUrl ?: error("Device does not expose AVTransport")
        val serviceType = renderer.avTransportServiceType ?: DEFAULT_AV_TRANSPORT
        val metadata = didlMetadata(mediaUrl, title, mimeType)
        call(
            controlUrl,
            serviceType,
            "SetAVTransportURI",
            "<InstanceID>0</InstanceID>" +
                "<CurrentURI>${xmlEscape(mediaUrl)}</CurrentURI>" +
                "<CurrentURIMetaData>${xmlEscape(metadata)}</CurrentURIMetaData>"
        )
        call(
            controlUrl,
            serviceType,
            "Play",
            "<InstanceID>0</InstanceID><Speed>1</Speed>"
        )
    }

    /** Extracts the text content of the first element with the given local name. */
    internal fun extractElementText(xml: String, tagName: String): String? {
        return runCatching {
            val parser = Xml.newPullParser()
            parser.setInput(StringReader(xml))
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && UpnpDiscovery.localName(parser.name) == tagName) {
                    return parser.nextText()
                }
                event = parser.next()
            }
            null
        }.getOrNull()
    }

    /** Parses a DIDL-Lite document (as returned inside SOAP Browse results). */
    fun parseDidl(didl: String): List<DlnaEntry> {
        val entries = mutableListOf<DlnaEntry>()
        runCatching {
            val parser = Xml.newPullParser()
            parser.setInput(StringReader(didl))
            var event = parser.eventType
            var inEntry = false
            var isContainer = false
            var id: String? = null
            var title: String? = null
            var url: String? = null
            var protocolInfo: String? = null

            while (event != XmlPullParser.END_DOCUMENT) {
                val local = UpnpDiscovery.localName(parser.name)
                when (event) {
                    XmlPullParser.START_TAG -> when (local) {
                        "container", "item" -> {
                            inEntry = true
                            isContainer = local == "container"
                            id = parser.getAttributeValue(null, "id")
                            title = null
                            url = null
                            protocolInfo = null
                        }
                        "title" -> if (inEntry) title = parser.nextText()?.trim()
                        "res" -> if (inEntry && url == null) {
                            protocolInfo = parser.getAttributeValue(null, "protocolInfo")
                            url = parser.nextText()?.trim()
                        }
                    }
                    XmlPullParser.END_TAG -> if (local == "container" || local == "item") {
                        val entryId = id
                        val entryTitle = title
                        if (inEntry && !entryId.isNullOrBlank() && !entryTitle.isNullOrBlank()) {
                            val mime = protocolInfo
                                ?.split(":")
                                ?.getOrNull(2)
                                ?.takeIf { it.isNotBlank() && it != "*" }
                            entries.add(
                                DlnaEntry(
                                    id = entryId,
                                    title = entryTitle,
                                    isContainer = isContainer,
                                    url = if (isContainer) null else url,
                                    mimeType = mime
                                )
                            )
                        }
                        inEntry = false
                    }
                }
                event = parser.next()
            }
        }
        return entries
    }

    internal fun didlMetadata(mediaUrl: String, title: String, mimeType: String?): String {
        val mime = mimeType ?: "video/mp4"
        return "<DIDL-Lite xmlns=\"urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/\" " +
            "xmlns:dc=\"http://purl.org/dc/elements/1.1/\" " +
            "xmlns:upnp=\"urn:schemas-upnp-org:metadata-1-0/upnp/\">" +
            "<item id=\"noor-${mediaUrl.hashCode()}\" parentID=\"0\" restricted=\"1\">" +
            "<dc:title>${xmlEscape(title)}</dc:title>" +
            "<upnp:class>object.item.videoItem</upnp:class>" +
            "<res protocolInfo=\"http-get:*:$mime:*\">${xmlEscape(mediaUrl)}</res>" +
            "</item></DIDL-Lite>"
    }

    internal fun xmlEscape(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
