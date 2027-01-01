package com.tahadeab.noorplayer.data.network

import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.w3c.dom.Element
import okio.ByteString.Companion.encodeUtf8
import org.xml.sax.InputSource
import java.io.StringReader
import java.net.URI
import java.util.concurrent.TimeUnit
import javax.xml.parsers.DocumentBuilderFactory

data class WebDavEntry(
    val name: String,
    val href: String,
    val isCollection: Boolean,
    val sizeBytes: Long = 0L,
    val lastModified: String = ""
)

/** Pure WebDAV `PROPFIND` XML parser (JVM + Android compatible, XXE hardened). */
object WebDavParser {

    fun parsePropfind(xml: String): List<WebDavEntry> = runCatching {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            runCatching { isXIncludeAware = false }
            runCatching { isExpandEntityReferences = false }
        }
        val document = factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
        val responses = document.getElementsByTagNameNS("*", "response")
        val entries = mutableListOf<WebDavEntry>()
        for (i in 0 until responses.length) {
            val response = responses.item(i) as? Element ?: continue
            val href = firstChildText(response, "href")?.trim().orEmpty()
            if (href.isEmpty()) continue
            val prop = firstDescendant(response, "prop") ?: response
            val displayName = firstChildText(prop, "displayname")?.trim().orEmpty()
            val isCollection = firstDescendant(prop, "collection") != null ||
                firstDescendant(prop, "resourcetype")?.let { hasElementChild(it, "collection") } == true
            val size = firstChildText(prop, "getcontentlength")?.trim()?.toLongOrNull() ?: 0L
            val modified = firstChildText(prop, "getlastmodified")?.trim().orEmpty()
            val decodedHref = runCatching { URI(href).path }.getOrNull() ?: href
            val fallbackName = decodedHref.trimEnd('/').substringAfterLast('/')
            val name = displayName.ifBlank { fallbackName }.ifBlank { href }
            entries += WebDavEntry(
                name = name,
                href = href,
                isCollection = isCollection,
                sizeBytes = size.coerceAtLeast(0L),
                lastModified = modified
            )
        }
        entries
    }.getOrDefault(emptyList())

    private fun localName(element: Element): String =
        (element.localName ?: element.tagName.substringAfter(':')).lowercase()

    private fun firstChildText(parent: Element, name: String): String? {
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node is Element && localName(node) == name.lowercase()) {
                return node.textContent
            }
        }
        return null
    }

    private fun firstDescendant(parent: Element, name: String): Element? {
        val nodes = parent.getElementsByTagNameNS("*", name)
        if (nodes.length > 0) return nodes.item(0) as? Element
        val all = parent.getElementsByTagName("*")
        for (i in 0 until all.length) {
            val el = all.item(i) as? Element ?: continue
            if (localName(el) == name.lowercase()) return el
        }
        return null
    }

    private fun hasElementChild(parent: Element, name: String): Boolean {
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node is Element && localName(node) == name.lowercase()) return true
        }
        return false
    }

    /** Resolves a WebDAV href (relative or absolute) against the request base URL. */
    fun resolveHref(baseUrl: String, href: String): String {
        val trimmed = href.trim()
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return trimmed
        }
        val base = baseUrl.trim().trimEnd('/')
        val schemeEnd = base.indexOf("://").takeIf { it >= 0 } ?: return "$base/${trimmed.trimStart('/')}"
        val authorityStart = schemeEnd + 3
        val pathStart = base.indexOf('/', authorityStart)
        val origin = if (pathStart < 0) base else base.substring(0, pathStart)
        val basePath = if (pathStart < 0) "" else base.substring(pathStart)
        val resolvedPath = if (trimmed.startsWith("/")) trimmed else "$basePath/${trimmed.trimStart('/')}"
        return "$origin$resolvedPath"
    }
}

/**
 * Minimal WebDAV client built on the already-bundled OkHttp. Supports PROPFIND directory listing
 * and HTTP Basic auth; media bytes are streamed by Media3 through [createAuthenticatedClient].
 */
class WebDavClient(
    private val client: OkHttpClient = createAuthenticatedClient(),
    private val username: String = "",
    private val password: String = ""
) {
    fun list(baseUrl: String, username: String = this.username, password: String = this.password): Result<List<WebDavEntry>> =
        runCatching {
            val requestBody = PROPFIND_BODY.toRequestBody("application/xml; charset=utf-8".toMediaTypeOrNull())
            val builder = Request.Builder()
                .url(baseUrl.trimEnd('/') + "/")
                .method("PROPFIND", requestBody)
                .header("Depth", "1")
            basicAuthHeader(username, password)?.let { builder.header("Authorization", it) }
            client.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("WebDAV HTTP ${response.code}")
                }
                val body = response.body?.string().orEmpty()
                WebDavParser.parsePropfind(body).map { entry ->
                    entry.copy(href = WebDavParser.resolveHref(baseUrl, entry.href))
                }
            }
        }

    companion object {
        private const val PROPFIND_BODY =
            "<?xml version=\"1.0\" encoding=\"utf-8\" ?>" +
                "<d:propfind xmlns:d=\"DAV:\"><d:prop>" +
                "<d:displayname/><d:resourcetype/><d:getcontentlength/><d:getlastmodified/>" +
                "</d:prop></d:propfind>"

        fun basicAuthHeader(username: String, password: String): String? {
            if (username.isBlank() && password.isBlank()) return null
            return "Basic " + "$username:$password".encodeUtf8().base64()
        }

        /** OkHttp client that adds Basic auth from [NetworkCredentialRegistry] per request host. */
        fun createAuthenticatedClient(): OkHttpClient {
            val interceptor = Interceptor { chain ->
                val request = chain.request()
                val host = request.url.host +
                    if (request.url.port != 80 && request.url.port != 443) ":${request.url.port}" else ""
                val creds = NetworkCredentialRegistry.get(NetworkProtocol.WEBDAV, host)
                    ?: NetworkCredentialRegistry.get(NetworkProtocol.WEBDAV, request.url.host)
                val header = creds?.let { basicAuthHeader(it.username, it.password) }
                val newRequest = if (header != null && request.header("Authorization") == null) {
                    request.newBuilder().header("Authorization", header).build()
                } else request
                chain.proceed(newRequest)
            }
            return OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .addInterceptor(interceptor)
                .build()
        }
    }
}
