package com.AntiSplitN.vip

import android.app.Application
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class ReleaseAsset(val address: String, val size: Long, val digest: String)
data class UpdateRelease(val tag: String, val page: String, val asset: ReleaseAsset?)
data class UpdateDestination(val page: String, val apk: File?)

private val semanticVersion = Regex(
    """(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)(?:-([0-9A-Za-z-]+(?:\.[0-9A-Za-z-]+)*))?(?:\+[0-9A-Za-z-]+(?:\.[0-9A-Za-z-]+)*)?"""
)

internal fun isNewerVersion(tag: String, installed: String): Boolean {
    val remote = semanticVersion.matchEntire(tag.removePrefix("v"))?.groupValues ?: return false
    val local = semanticVersion.matchEntire(installed)?.groupValues ?: return false
    val a = remote[4].split('.')
    val b = local[4].split('.')
    if ((a + b).any { it.length > 1 && it.startsWith('0') && it.all(Char::isDigit) }) return false
    for (i in 1..3) {
        val cmp = remote[i].toBigInteger().compareTo(local[i].toBigInteger())
        if (cmp != 0) return cmp > 0
    }
    if (remote[4].isEmpty() || local[4].isEmpty()) return remote[4].isEmpty() && local[4].isNotEmpty()
    for ((left, right) in a.zip(b)) {
        val x = left.toBigIntegerOrNull().takeIf { left.all(Char::isDigit) }
        val y = right.toBigIntegerOrNull().takeIf { right.all(Char::isDigit) }
        val cmp = when {
            x != null && y != null -> x.compareTo(y)
            x != null -> -1
            y != null -> 1
            else -> left.compareTo(right)
        }
        if (cmp != 0) return cmp > 0
    }
    return a.size > b.size
}

class ReleaseUpdater(private val app: Application, private val scope: CoroutineScope) {
    companion object {
        private var hasCheckedUpdateOnLaunch = false
        private const val releases = "https://github.com/narcysolopez-dev/AntiSplit-N/releases"
    }
    var release by mutableStateOf<UpdateRelease?>(null)
        private set
    var progress by mutableStateOf<Int?>(null)
        private set
    var destination by mutableStateOf<UpdateDestination?>(null)

    fun checkOnLaunch(enabled: Boolean) {
        if (hasCheckedUpdateOnLaunch) return
        hasCheckedUpdateOnLaunch = true
        if (!enabled) return
        scope.launch {
            try {
                release = withContext(Dispatchers.IO) {
                    request("https://api.github.com/repos/narcysolopez-dev/AntiSplit-N/releases/latest") { conn ->
                        val json = conn.inputStream.bufferedReader().use { JSONObject(it.readText()) }
                        val tag = json.getString("tag_name")
                        if (!isNewerVersion(tag, BuildConfig.VERSION_NAME)) return@request null
                        val assets = json.optJSONArray("assets")
                        val asset = (0 until (assets?.length() ?: 0)).asSequence()
                            .map { assets!!.getJSONObject(it) }
                            .firstOrNull { it.optString("name").endsWith(".apk", true) &&
                                it.optString("browser_download_url").startsWith("$releases/download/") }
                        UpdateRelease("v" + tag.removePrefix("v"), "$releases/tag/$tag", asset?.let {
                            ReleaseAsset(it.getString("browser_download_url"), it.getLong("size"), it.optString("digest"))
                        })
                    }
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { /* A failed launch check stays silent. */ }
        }
    }

    fun dismiss() {
        if (progress == null) release = null
    }

    fun download() {
        val update = release ?: return
        if (progress != null) return
        progress = 0
        scope.launch {
            val apk = try {
                withContext(Dispatchers.IO) { update.asset?.let { fetchApk(it) } }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { null }
            release = null
            progress = null
            destination = UpdateDestination(update.page, apk)
        }
    }

    private suspend fun fetchApk(asset: ReleaseAsset): File {
        require(asset.size > 0)
        val dir = File(app.cacheDir, "updates")
        check(dir.isDirectory || dir.mkdirs())
        val temp = File.createTempFile("download-", ".part", dir)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            var copied = 0L
            var last = 0
            request(asset.address) { conn ->
                conn.inputStream.use { input ->
                    temp.outputStream().use { output ->
                        val buffer = ByteArray(65536)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            copied += count
                            check(copied <= asset.size)
                            output.write(buffer, 0, count)
                            digest.update(buffer, 0, count)
                            val percent = (copied * 100 / asset.size).toInt()
                            if (percent != last) {
                                last = percent
                                withContext(Dispatchers.Main) { progress = percent }
                            }
                        }
                    }
                }
            }
            check(copied == asset.size)
            if (asset.digest.startsWith("sha256:")) {
                val actual = digest.digest().joinToString("") { "%02x".format(it) }
                check(asset.digest.substringAfter(':').equals(actual, true))
            }
            val apk = File(dir, "AntiSplit-N.apk")
            check(temp.renameTo(apk))
            return apk
        } finally { temp.delete() }
    }

    private inline fun <T> request(address: String, read: (HttpURLConnection) -> T): T {
        val conn = URL(address).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 10000
            conn.readTimeout = 30000
            check(conn.responseCode == HttpURLConnection.HTTP_OK)
            return read(conn)
        } finally { conn.disconnect() }
    }
}
