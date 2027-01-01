package com.tahadeab.noorplayer.data.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebDavClientTest {

    private val propfindXml = """
        <?xml version="1.0" encoding="utf-8"?>
        <d:multistatus xmlns:d="DAV:">
          <d:response>
            <d:href>/dav/</d:href>
            <d:propstat>
              <d:prop>
                <d:displayname>Movies</d:displayname>
                <d:resourcetype><d:collection/></d:resourcetype>
              </d:prop>
              <d:status>HTTP/1.1 200 OK</d:status>
            </d:propstat>
          </d:response>
          <d:response>
            <d:href>/dav/Season%201/</d:href>
            <d:propstat>
              <d:prop>
                <d:displayname>Season 1</d:displayname>
                <d:resourcetype><d:collection/></d:resourcetype>
              </d:prop>
              <d:status>HTTP/1.1 200 OK</d:status>
            </d:propstat>
          </d:response>
          <d:response>
            <d:href>/dav/Season%201/episode.mp4</d:href>
            <d:propstat>
              <d:prop>
                <d:displayname>episode.mp4</d:displayname>
                <d:resourcetype/>
                <d:getcontentlength>1048576</d:getcontentlength>
                <d:getlastmodified>Tue, 01 Jan 2026 10:00:00 GMT</d:getlastmodified>
              </d:prop>
              <d:status>HTTP/1.1 200 OK</d:status>
            </d:propstat>
          </d:response>
        </d:multistatus>
    """.trimIndent()

    @Test
    fun parsesPropfindCollectionsAndFiles() {
        val entries = WebDavParser.parsePropfind(propfindXml)
        assertEquals(3, entries.size)

        assertEquals("Movies", entries[0].name)
        assertTrue(entries[0].isCollection)
        assertEquals("/dav/", entries[0].href)

        assertEquals("Season 1", entries[1].name)
        assertTrue(entries[1].isCollection)

        assertEquals("episode.mp4", entries[2].name)
        assertFalse(entries[2].isCollection)
        assertEquals(1048576L, entries[2].sizeBytes)
        assertEquals("Tue, 01 Jan 2026 10:00:00 GMT", entries[2].lastModified)
    }

    @Test
    fun malformedXmlYieldsEmptyList() {
        assertTrue(WebDavParser.parsePropfind("<not-xml").isEmpty())
        assertTrue(WebDavParser.parsePropfind("").isEmpty())
    }

    @Test
    fun resolvesRelativeAndAbsoluteHrefs() {
        assertEquals(
            "http://nas.local:8080/dav/Season%201/",
            WebDavParser.resolveHref("http://nas.local:8080/dav", "/dav/Season%201/")
        )
        assertEquals(
            "https://nas.local/files/sub/a.mp4",
            WebDavParser.resolveHref("https://nas.local/files", "sub/a.mp4")
        )
        assertEquals(
            "https://other.local/a.mp4",
            WebDavParser.resolveHref("https://nas.local/files", "https://other.local/a.mp4")
        )
    }

    @Test
    fun validatesAndNormalizesWebDavAndSmbBookmarks() {
        assertEquals("nas.local:8080", NetworkUrlValidator.normalizeHost("http://nas.local:8080/dav/"))
        assertTrue(NetworkUrlValidator.isValidHost("192.168.1.20"))
        assertTrue(NetworkUrlValidator.isValidHost("nas.local:5006"))
        assertFalse(NetworkUrlValidator.isValidHost(""))
        assertFalse(NetworkUrlValidator.isValidHost("bad host"))
        assertFalse(NetworkUrlValidator.isValidHost("nas.local:99999"))

        assertEquals("http://nas.local:8080/dav", NetworkUrlValidator.webDavBaseUrl("nas.local:8080", "/dav/", false))
        assertEquals("https://nas.local/dav", NetworkUrlValidator.webDavBaseUrl("https://nas.local", "dav", true))
        assertEquals("smb://nas.local/Movies", NetworkUrlValidator.smbBaseUrl("smb://nas.local", "Movies"))

        assertNull(NetworkUrlValidator.validate(NetworkProtocol.WEBDAV, "nas.local", "dav"))
        assertEquals("host", NetworkUrlValidator.validate(NetworkProtocol.WEBDAV, "bad host", "dav"))
        assertNull(NetworkUrlValidator.validate(NetworkProtocol.SMB, "nas.local", "Movies"))
        assertEquals("smb_path", NetworkUrlValidator.validate(NetworkProtocol.SMB, "nas.local", ""))
    }

    @Test
    fun parsesSmbUrlsAndBuildsPlayableUrls() {
        val location = NetworkUrlValidator.parseSmbUrl("smb://nas.local/Movies/Season 1/episode.mkv")
        assertNotNull(location)
        assertEquals("nas.local", location!!.host)
        assertEquals("Movies", location.share)
        assertEquals("Season 1/episode.mkv", location.path)
        assertNull(NetworkUrlValidator.parseSmbUrl("smb://nas.local"))
        assertNull(NetworkUrlValidator.parseSmbUrl("http://nas.local/Movies"))

        assertEquals(
            "smb://nas.local/Movies/Season 1/episode.mkv",
            SmbClient.buildSmbUrl("nas.local:445", "Movies", "/Season 1/episode.mkv")
        )
    }

    @Test
    fun basicAuthHeaderUsesBase64Credentials() {
        assertEquals("Basic dXNlcjpwYXNz", WebDavClient.basicAuthHeader("user", "pass"))
        assertNull(WebDavClient.basicAuthHeader("", ""))
    }

    @Test
    fun credentialRegistryMatchesHostWithAndWithoutPort() {
        NetworkCredentialRegistry.clear()
        NetworkCredentialRegistry.put(NetworkProtocol.WEBDAV, "nas.local:8080", "user", "secret")
        assertEquals("secret", NetworkCredentialRegistry.get(NetworkProtocol.WEBDAV, "nas.local")?.password)
        assertEquals("user", NetworkCredentialRegistry.get(NetworkProtocol.WEBDAV, "nas.local:8080")?.username)
        assertNull(NetworkCredentialRegistry.get(NetworkProtocol.SMB, "nas.local"))
        NetworkCredentialRegistry.remove(NetworkProtocol.WEBDAV, "nas.local:8080")
        assertNull(NetworkCredentialRegistry.get(NetworkProtocol.WEBDAV, "nas.local"))
    }
}
