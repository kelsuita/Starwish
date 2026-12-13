package com.kelsuita.starswish.sync

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.ByteArrayOutputStream
import java.net.URI
import java.net.URL
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Base64
import java.util.concurrent.TimeUnit
import javax.xml.parsers.DocumentBuilderFactory
import net.lingala.zip4j.ZipFile

internal data class WebDavBackup(val name: String, val modified: Long, val length: Long, val href: String)

internal class WebDavClient(
    private val root: String,
    private val username: String,
    private val password: String,
) {
    private val http = sharedHttp

    /** Newest `.lch` file in the backup folder, following the server's `rel="next"` pages. */
    suspend fun latestBackup(): WebDavBackup = latestBackup(BACKUP_FOLDER, ".lch")

    /** Newest file with [extension] in [folder], following the server's `rel="next"` pages. */
    suspend fun latestBackup(folder: String, extension: String): WebDavBackup =
        listBackups(folder, extension).maxByOrNull { it.modified }
            ?: throw SyncError("webdav.error_no_backup")

    /** Every file with [extension] in [folder], newest first. */
    suspend fun listBackups(folder: String, extension: String): List<WebDavBackup> = withContext(Dispatchers.IO) {
        val base = URL(normalizeRoot(root))
        var directory = resolve(base, folder)
        val backups = ArrayList<WebDavBackup>()
        val visited = LinkedHashSet<String>()
        while (visited.add(directory.toString())) {
            ensureActive()
            if (visited.size > MAX_PAGES) throw SyncError("webdav.error_http", "pages")
            val page = request(directory, "PROPFIND", ALL_PROP, "1")
            backups += parseBackups(page.body, extension)
            directory = page.next?.let {
                URL(directory.toURI().resolve(it).toString()).also { next ->
                    requireSameOrigin(base, next)
                }
            } ?: break
        }
        backups.sortedWith(compareByDescending<WebDavBackup> { it.modified }.thenByDescending { it.name })
    }

    /** Creates [folder] when it is missing. MKCOL returns 405 when the collection already exists. */
    suspend fun ensureFolder(folder: String) = withContext(Dispatchers.IO) {
        val base = URL(normalizeRoot(root))
        ensureCollection(base, resolve(base, folder))
    }

    /** Uploads one file, creating [folder] first when necessary. */
    suspend fun upload(folder: String, name: String, bytes: ByteArray, mediaType: String = "application/octet-stream") =
        withContext(Dispatchers.IO) {
            val base = URL(normalizeRoot(root))
            ensureCollection(base, resolve(base, folder))
            val target = resolve(base, folder + name)
            val request = Request.Builder().url(target)
                .put(bytes.toRequestBody(mediaType.toMediaType()))
                .header("Authorization", authorization())
                .header("User-Agent", "Starwish/1.0")
                .build()
            // runInterruptible answers cancellation with a thread interrupt, which the blocking
            // OkHttp call reports as an IOException; leaving the page stops the transfer.
            runInterruptible {
                http.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw httpError(response.code)
                }
            }
        }

    /** Deletes one remote file. A file that is already gone is treated as deleted. */
    suspend fun delete(backup: WebDavBackup) = withContext(Dispatchers.IO) {
        val base = URL(normalizeRoot(root))
        val target = resolve(base, backup.href)
        val request = Request.Builder().url(target)
            .delete()
            .header("Authorization", authorization())
            .header("User-Agent", "Starwish/1.0")
            .build()
        runInterruptible {
            http.newCall(request).execute().use { response ->
                if (response.code == 404 || response.code == 410) return@use
                if (!response.isSuccessful) throw httpError(response.code)
            }
        }
    }

    /** Downloads a bounded file into memory. Used by the encrypted backup reader. */
    suspend fun downloadBytes(backup: WebDavBackup, limit: Long): ByteArray = withContext(Dispatchers.IO) {
        if (backup.length > limit) throw SyncError("webdav.error_download")
        val base = URL(normalizeRoot(root))
        val url = resolve(base, backup.href)
        val request = Request.Builder().url(url).header("Authorization", authorization()).get().build()
        runInterruptible {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw httpError(response.code)
                response.body.byteStream().use { input ->
                    val bytes = readLimited(input, limit)
                    if (backup.length > 0 && bytes.size.toLong() != backup.length) throw SyncError("webdav.error_download")
                    bytes
                }
            }
        }
    }

    private fun httpError(code: Int): SyncError =
        if (code == 401 || code == 403) SyncError("webdav.error_auth")
        else SyncError("webdav.error_http", code.toString())

    private fun parseBackups(xml: String, extension: String): List<WebDavBackup> {
        // Android's built-in parser rejects the usual JAXP hardening features, so refuse a DTD
        // outright and never expand entity references instead of relying on those features.
        if (xml.contains("<!DOCTYPE", ignoreCase = true)) throw SyncError("webdav.error_http", "doctype")
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = true
        runCatching { factory.isExpandEntityReferences = false }
        runCatching { factory.isXIncludeAware = false }
        val document = factory.newDocumentBuilder().parse(xml.byteInputStream())
        val nodes = document.getElementsByTagNameNS(DAV_NS, "response")
        return (0 until nodes.length).mapNotNull { index ->
            val element = nodes.item(index) as? org.w3c.dom.Element ?: return@mapNotNull null
            val href = element.child("href")?.textContent?.trim() ?: return@mapNotNull null
            // A response may carry several propstat blocks; only a successful one describes the
            // resource. Reading the first block blindly could pick up a 404 stub with no metadata.
            val propstatNodes = element.getElementsByTagNameNS(DAV_NS, "propstat")
            val propstats = (0 until propstatNodes.length)
                .mapNotNull { propstatNodes.item(it) as? org.w3c.dom.Element }
            val prop: org.w3c.dom.Element = if (propstats.isEmpty()) {
                // Some servers omit propstat and put prop directly under response.
                (element.child("prop") as? org.w3c.dom.Element) ?: return@mapNotNull null
            } else {
                val ok = propstats.firstOrNull { isSuccessStatus(it.child("status")?.textContent) }
                    ?: return@mapNotNull null
                (ok.child("prop") as? org.w3c.dom.Element) ?: return@mapNotNull null
            }
            val isCollection = prop.getElementsByTagNameNS(DAV_NS, "resourcetype").item(0)
                ?.let { (it as? org.w3c.dom.Element)?.getElementsByTagNameNS(DAV_NS, "collection")?.length }
                ?: 0
            if (isCollection > 0) return@mapNotNull null
            val name = Uri.decode(href.substringAfterLast('/'))
            if (!name.endsWith(extension, ignoreCase = true)) return@mapNotNull null
            val modified = prop.getElementsByTagNameNS(DAV_NS, "getlastmodified").item(0)?.textContent.orEmpty()
            val length = prop.getElementsByTagNameNS(DAV_NS, "getcontentlength").item(0)?.textContent
                ?.toLongOrNull() ?: 0L
            val timestamp = runCatching {
                ZonedDateTime.parse(modified, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()
            }.getOrDefault(0L)
            WebDavBackup(name, timestamp, length, href)
        }
    }

    suspend fun download(backup: WebDavBackup, output: File) = withContext(Dispatchers.IO) {
        // The size may be unknown (0) on servers that omit getcontentlength; the streaming
        // limit below still bounds the download.
        if (backup.length > MAX_BACKUP_BYTES) throw SyncError("webdav.error_download")
        val base = URL(normalizeRoot(root))
        val url = resolve(base, backup.href)
        val request = Request.Builder().url(url).header("Authorization", authorization()).get().build()
        runInterruptible {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw httpError(response.code)
                val body = response.body ?: throw SyncError("webdav.error_download")
                body.byteStream().use { input ->
                    output.outputStream().use { out ->
                        val buffer = ByteArray(8192)
                        var total = 0L
                        while (true) {
                            ensureActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            if (total > MAX_BACKUP_BYTES) throw SyncError("webdav.error_download")
                            out.write(buffer, 0, count)
                        }
                        if (backup.length > 0 && total != backup.length) throw SyncError("webdav.error_download")
                    }
                }
            }
        }
    }

    private data class DavPage(val body: String, val next: String?)

    private suspend fun request(url: URL, method: String, body: String, depth: String): DavPage = runInterruptible {
        val request = Request.Builder().url(url)
            .method(method, body.toRequestBody(XML_MEDIA_TYPE.toMediaType()))
            .header("Authorization", authorization())
            .header("Depth", depth)
            .header("User-Agent", "Starwish/1.0")
            .build()
        http.newCall(request).execute().use { response ->
            if (response.code != 207 && !response.isSuccessful) {
                throw if (response.code == 401 || response.code == 403) SyncError("webdav.error_auth")
                else SyncError("webdav.error_http", response.code.toString())
            }
            val body = response.body ?: throw SyncError("webdav.error_http", response.code.toString())
            val text = readLimited(body.byteStream(), MAX_DAV_XML_BYTES.toLong())
                .toString(Charsets.UTF_8).takeIf { it.isNotBlank() }
                ?: throw SyncError("webdav.error_http", response.code.toString())
            DavPage(text, nextLink(response.header("Link")))
        }
    }

    /** Jianguoyun pages long folders and points at the next page with `Link: &lt;url&gt;; rel="next"`. */
    private fun nextLink(header: String?): String? = header
        ?.split(',')
        ?.map(String::trim)
        ?.firstOrNull { it.contains("rel=\"next\"", ignoreCase = true) }
        ?.substringAfter('<', "")
        ?.substringBefore('>')
        ?.takeIf { it.isNotBlank() }

    /** `status` looks like `HTTP/1.1 200 OK`; accept only a 2xx code. */
    private fun isSuccessStatus(status: String?): Boolean {
        // Parsed by hand: this runs once per propstat, and compiling the regex each time was the
        // only allocation in the loop.
        val code = status?.trim()?.split(' ', limit = 3)?.getOrNull(1)?.toIntOrNull() ?: return false
        return code in 200..299
    }

    private fun authorization() = "Basic " + Base64.getEncoder()
        .encodeToString("$username:$password".toByteArray(Charsets.UTF_8))

    private fun readLimited(input: java.io.InputStream, limit: Long): ByteArray {
        input.use { stream ->
            val output = ByteArrayOutputStream(minOf(limit, 8192L).toInt())
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                total += count
                if (total > limit) throw SyncError("webdav.error_download")
                output.write(buffer, 0, count)
            }
            return output.toByteArray()
        }
    }

    private fun resolve(base: URL, relative: String): URL {
        val url = base.toURI().resolve(relative).toURL()
        requireSameOrigin(base, url)
        return url
    }

    private suspend fun ensureCollection(base: URL, directory: URL) = runInterruptible {
        val request = Request.Builder().url(directory)
            .method("MKCOL", ByteArray(0).toRequestBody())
            .header("Authorization", authorization())
            .header("User-Agent", "Starwish/1.0")
            .build()
        http.newCall(request).execute().use { response ->
            // 405 means the collection already exists; a 2xx response means it was created.
            if (response.code !in 200..299 && response.code != 405) throw httpError(response.code)
        }
    }

    private fun requireSameOrigin(base: URL, candidate: URL) {
        if (candidate.protocol != base.protocol ||
            !candidate.host.equals(base.host, ignoreCase = true) ||
            effectivePort(candidate) != effectivePort(base) ||
            candidate.userInfo != null
        ) throw SyncError("webdav.error_host")
    }

    private fun effectivePort(url: URL): Int = if (url.port != -1) url.port else url.defaultPort

    private fun org.w3c.dom.Node.child(name: String) =
        (this as? org.w3c.dom.Element)?.getElementsByTagNameNS(DAV_NS, name)?.item(0)

    private fun normalizeRoot(value: String): String {
        val trimmed = value.trim().ifEmpty { WebDavSettings.DEFAULT_URL }
        val parsed = Uri.parse(trimmed)
        // The app does not allow cleartext traffic, so an http:// endpoint would always fail
        // with an opaque platform error. Reject it up front with an actionable message.
        if (parsed.scheme != "https") throw SyncError("webdav.error_https")
        if (parsed.host == null || parsed.userInfo != null) throw SyncError("webdav.error_url")
        return if (trimmed.endsWith('/')) trimmed else "$trimmed/"
    }

    /** Drops this read's idle sockets. The client itself is shared, so nothing is shut down. */
    fun close() {
        runCatching { http.connectionPool.evictAll() }
    }

    companion object {
        /**
         * One client for the whole process: OkHttp owns a connection pool and dispatcher threads,
         * and rebuilding both for every read threw away the connection the next read would reuse.
         */
        private val sharedHttp: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .callTimeout(2, TimeUnit.MINUTES)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
        private const val DAV_NS = "DAV:"
        private const val BACKUP_FOLDER = "小星记账备份/"
        private const val XML_MEDIA_TYPE = "text/xml; charset=utf-8"
        private const val MAX_BACKUP_BYTES = 256L * 1024 * 1024
        private const val MAX_DAV_XML_BYTES = 4 * 1024 * 1024
        private const val MAX_PAGES = 20
        private const val ALL_PROP = """<?xml version="1.0" encoding="utf-8"?><d:propfind xmlns:d="DAV:"><d:allprop/></d:propfind>"""
    }
}

internal object XiaoxingBackupDecryptor {
    private const val PASSWORD = "EuIDl^FFs29x1sw@"
    /** The single database entry a Xiaoxing backup carries. */
    private const val DATABASE_ENTRY_NAME = "v4.0.8_db2"
    // The whole database is loaded into memory by the LMDB reader, so keep this well below
    // typical phone heap limits. Real Xiaoxing backups are a few megabytes.
    private const val MAX_DATABASE_BYTES = 64L * 1024 * 1024

    fun decrypt(archive: File, destination: File): File {
        val zip = ZipFile(archive, PASSWORD.toCharArray())
        val entry = zip.fileHeaders.singleOrNull { !it.isDirectory && it.fileName == DATABASE_ENTRY_NAME }
            ?: throw SyncError("webdav.error_version")
        if (entry.uncompressedSize !in 1..MAX_DATABASE_BYTES) throw SyncError("webdav.error_download")
        zip.extractFile(entry, requireNotNull(destination.parentFile).absolutePath, destination.name)
        if (!destination.isFile || destination.length() != entry.uncompressedSize) {
            throw SyncError("webdav.error_download")
        }
        return destination
    }
}
