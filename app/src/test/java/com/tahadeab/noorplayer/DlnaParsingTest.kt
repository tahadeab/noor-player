package com.tahadeab.noorplayer

import com.tahadeab.noorplayer.data.cast.DlnaClient
import com.tahadeab.noorplayer.data.cast.UpnpDiscovery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DlnaParsingTest {

    private val deviceXml = """
        <?xml version="1.0"?>
        <root xmlns="urn:schemas-upnp-org:device-1-0">
          <device>
            <deviceType>urn:schemas-upnp-org:device:MediaRenderer:1</deviceType>
            <friendlyName>Living Room TV</friendlyName>
            <UDN>uuid:1234-abcd</UDN>
            <serviceList>
              <service>
                <serviceType>urn:schemas-upnp-org:service:AVTransport:1</serviceType>
                <controlURL>/upnp/control/AVTransport1</controlURL>
              </service>
            </serviceList>
          </device>
        </root>
    """.trimIndent()

    private val didlXml = """
        <DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/" xmlns:dc="http://purl.org/dc/elements/1.1/">
          <container id="1" parentID="0" childCount="2">
            <dc:title>Movies</dc:title>
          </container>
          <item id="2" parentID="1">
            <dc:title>Clip &amp; Sample</dc:title>
            <res protocolInfo="http-get:*:video/mp4:DLNA.ORG_OP=01">http://192.168.1.5/clip.mp4</res>
          </item>
        </DIDL-Lite>
    """.trimIndent()

    @Test
    fun `parses renderer description with resolved control url`() {
        val device = UpnpDiscovery.parseDeviceDescription(
            "http://192.168.1.5:8080/description.xml",
            deviceXml
        )
        assertNotNull(device)
        assertEquals("Living Room TV", device!!.name)
        assertEquals("uuid:1234-abcd", device.udn)
        assertTrue(device.isRenderer)
        assertEquals("http://192.168.1.5:8080/upnp/control/AVTransport1", device.avTransportControlUrl)
    }

    @Test
    fun `parses didl containers and items`() {
        val entries = DlnaClient.parseDidl(didlXml)
        assertEquals(2, entries.size)
        assertTrue(entries[0].isContainer)
        assertEquals("Movies", entries[0].title)
        assertNull(entries[0].url)

        val item = entries[1]
        assertEquals("2", item.id)
        assertEquals("Clip & Sample", item.title)
        assertEquals("http://192.168.1.5/clip.mp4", item.url)
        assertEquals("video/mp4", item.mimeType)
    }

    @Test
    fun `extracts browse result and escapes xml`() {
        val soap = """
            <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/">
              <s:Body><u:BrowseResponse xmlns:u="urn:schemas-upnp-org:service:ContentDirectory:1"><Result>&lt;DIDL-Lite&gt;&lt;item id="1"&gt;&lt;dc:title&gt;A&lt;/dc:title&gt;&lt;/item&gt;&lt;/DIDL-Lite&gt;</Result></u:BrowseResponse></s:Body>
            </s:Envelope>
        """.trimIndent()
        val result = DlnaClient.extractElementText(soap, "Result")
        assertNotNull(result)
        assertTrue(result!!.contains("DIDL-Lite"))

        assertEquals("a &amp; b &lt; c &gt; &quot;d&quot; &apos;e&apos;", DlnaClient.xmlEscape("a & b < c > \"d\" 'e'"))
        assertEquals("http://host/x", UpnpDiscovery.resolveUrl("http://host/base/desc.xml", "/x"))
        assertEquals("http://host/base/y", UpnpDiscovery.resolveUrl("http://host/base/desc.xml", "y"))
    }

    @Test
    fun `builds didl metadata for cast payload`() {
        val metadata = DlnaClient.didlMetadata("http://host/v.mp4", "My <Video>", "video/mp4")
        assertTrue(metadata.contains("<dc:title>My &lt;Video&gt;</dc:title>"))
        assertTrue(metadata.contains("protocolInfo=\"http-get:*:video/mp4:*\""))
    }
}

