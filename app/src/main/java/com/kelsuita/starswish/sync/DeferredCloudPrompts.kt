package com.kelsuita.starswish.sync

/** Process lifetime only. DAV href spelling can vary between listings of the same file. */
internal class DeferredCloudPrompts {
    private data class Version(val url: String, val account: String, val name: String, val modified: Long, val size: Long)
    private val dismissed = java.util.concurrent.ConcurrentHashMap.newKeySet<Version>()

    private fun version(url: String, account: String, file: WebDavBackup) =
        Version(url.trimEnd('/'), account, file.name, file.modified, file.length)

    fun defer(url: String, account: String, file: WebDavBackup) {
        dismissed.add(version(url, account, file))
    }

    fun contains(url: String, account: String, file: WebDavBackup) = version(url, account, file) in dismissed
}
