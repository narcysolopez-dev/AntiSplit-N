package com.AntiSplitN.vip

import android.app.Application
import android.content.ContentValues
import android.content.Context
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import org.json.JSONObject

const val latestReleaseUrl = "https://github.com/narcysolopez-dev/AntiSplit-N/releases/latest"
data class Options(val theme: Int, val logs: Boolean, val choose: Boolean, val auto: Boolean,
    val sign: Boolean, val force: Boolean, val updates: Boolean, val save: Int, val compression: Int, val suffix: String)

class Session(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("options", Context.MODE_PRIVATE)
    private val context get() = getApplication<Application>()
    var options by mutableStateOf(Options(prefs.getInt("theme",3), prefs.getBoolean("logs",true),
        prefs.getBoolean("choose",false), prefs.getBoolean("auto",false), prefs.getBoolean("sign",true),
        prefs.getBoolean("force",false), prefs.getBoolean("updates",true), prefs.getInt("save",0),
        prefs.getInt("compression",0), prefs.getString("suffix","_antisplit")!!))
        private set
    fun update(o: Options) {
        options = o
        prefs.edit().putInt("theme",o.theme).putBoolean("logs",o.logs).putBoolean("choose",o.choose)
            .putBoolean("auto",o.auto).putBoolean("sign",o.sign).putBoolean("force",o.force)
            .putBoolean("updates",o.updates).putInt("save",o.save).putInt("compression",o.compression)
            .putString("suffix",o.suffix).apply()
        if (!o.logs) lines.clear()
    }

    val lines = mutableStateListOf<String>()
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
    var parts by mutableStateOf<List<Part>>(emptyList())
        private set
    var selected by mutableStateOf<Set<Part>>(emptySet())
    var exportReady by mutableStateOf(false)
    var result by mutableStateOf(prefs.getString("result", null)?.let(::File)?.takeIf { it.isFile })
        private set
    private var work: File? = null
    private var label: String? = null

    fun open(uri: Uri) = prepare(null) { dir -> MergeEngine.unpack(context, uri, dir) }
    fun installed(app: ApplicationInfo) = prepare(app.loadLabel(context.packageManager).toString()) {
        (listOf(app.sourceDir) + app.splitSourceDirs.orEmpty()).map { File(it) to File(it).name }
    }
    private fun prepare(name: String?, source: (File) -> List<Pair<File,String>>) {
        if (busy || parts.isNotEmpty()) return
        busy = true
        label = name
        lines.clear()
        viewModelScope.launch {
            try {
                val dir = File(context.cacheDir, UUID.randomUUID().toString()).apply { check(mkdirs()) }
                work = dir
                val found = withContext(Dispatchers.IO) { source(dir).map { MergeEngine.inspect(it.first, it.second) } }
                selected = if (options.auto) MergeEngine.forDevice(context, found) else found.toSet()
                busy = false
                if (options.choose) parts = found else combine()
            } catch (e: Exception) { fail(e) }
        }
    }
    fun cancel() {
        work?.deleteRecursively()
        work = null
        parts = emptyList()
        selected = emptySet()
    }
    private fun fail(e: Exception) {
        error = generateSequence<Throwable>(e) { it.cause }
            .joinToString("\n") { cause -> "${cause.javaClass.simpleName}: ${cause.message.orEmpty()}" }
        if (options.logs) lines += error.orEmpty()
        cancel()
        busy = false
    }
    fun combine() {
        val dir = work ?: return
        if (busy) return
        busy = true
        val input = selected.toList()
        val opts = options
        parts = emptyList()
        viewModelScope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    val built = MergeEngine.merge(context, input, opts.force, listOf(6,0,6,9)[opts.compression], opts.sign, dir) { msg ->
                        if (opts.logs) android.os.Handler(android.os.Looper.getMainLooper()).post { if (options.logs) lines += msg }
                    }
                    val base = input.single { it.split == null }
                    val info = context.packageManager.getPackageArchiveInfo(base.file.path, 0)?.applicationInfo
                    val appName = label ?: info?.let {
                        it.sourceDir = base.file.path
                        it.publicSourceDir = base.file.path
                        it.loadLabel(context.packageManager).toString()
                    } ?: base.pkg
                    val stem = (appName + opts.suffix).replace(Regex("[^\\p{L}\\p{N}._ -]"), "_").take(100)
                    val dest = File(context.filesDir, "results/${UUID.randomUUID()}/$stem.apk")
                    check(dest.parentFile!!.mkdirs())
                    check(built.renameTo(dest)) { "No se pudo guardar el APK." }
                    dest
                }
                cancel()
                readyToSave(file)
            } catch (e: Exception) { fail(e) }
        }
    }

    private fun readyToSave(file: File) {
        val previous = result
        result = file
        prefs.edit().putString("result", file.path).apply()
        previous?.parentFile?.deleteRecursively()
        exportReady = true
    }

    fun extract(app: ApplicationInfo) {
        if (busy) return
        busy = true
        lines.clear()
        viewModelScope.launch {
            try {
                val apk = withContext(Dispatchers.IO) {
                    val pm = context.packageManager
                    val pkg = pm.getPackageInfo(app.packageName, 0)
                    val info = requireNotNull(pkg.applicationInfo)
                    require(info.splitSourceDirs.isNullOrEmpty() && pkg.splitNames.isNullOrEmpty()) { context.getString(R.string.use_split) }
                    val source = File(info.sourceDir)
                    val version = pkg.versionName
                    val stem = if (version.isNullOrBlank()) pkg.packageName else "${info.loadLabel(pm)}_v$version"
                    val name = stem.replace(Regex("[^\\p{L}\\p{N}._ -]"), "_").take(60)
                    val dest = File(context.filesDir, "results/${UUID.randomUUID()}/$name.apk")
                    check(dest.parentFile!!.mkdirs())
                    try {
                        val size = source.length()
                        check(size > 0)
                        source.inputStream().use { input ->
                            dest.outputStream().use { output ->
                                val buffer = ByteArray(64 * 1024)
                                var copied = 0L
                                var last = -1
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    output.write(buffer, 0, count)
                                    copied += count
                                    val percent = (copied * 100 / size).toInt()
                                    if (percent / 10 != last) {
                                        last = percent / 10
                                        withContext(Dispatchers.Main) {
                                            if (options.logs) lines += context.getString(R.string.copy_progress, dest.name, percent)
                                        }
                                    }
                                }
                                check(copied == size)
                            }
                        }
                        dest
                    } catch (e: Exception) {
                        dest.parentFile!!.deleteRecursively()
                        throw e
                    }
                }
                readyToSave(apk)
            } catch (e: Exception) { fail(e) }
        }
    }

    var saved by mutableStateOf(false)
    fun endSave(message: Int) {
        if (options.logs) lines += context.getString(message)
        busy = false
    }

    fun saveTo(uri: Uri?) {
        val file = result ?: return
        busy = true
        viewModelScope.launch {
            try {
                val destination = export(uri, file)
                if (options.logs) lines += "${context.getString(R.string.saved)} • $destination"
                saved = true
                busy = false
            } catch (e: Exception) { fail(e) }
        }
    }

    private suspend fun export(uri: Uri?, file: File) = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        if (uri != null) {
            requireNotNull(resolver.openOutputStream(uri,"wt")).use { out -> file.inputStream().use { it.copyTo(out) } }
            uri.toString()
        } else if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, file.name)
                put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
                put(MediaStore.Downloads.RELATIVE_PATH, "Download/AntiSplit N")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val dest = requireNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values))
            try {
                requireNotNull(resolver.openOutputStream(dest)).use { out -> file.inputStream().use { it.copyTo(out) } }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                check(resolver.update(dest, values, null, null) == 1)
                dest.toString()
            } catch (e: Exception) { resolver.delete(dest,null,null); throw e }
        } else {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "AntiSplit N")
            check(dir.isDirectory || dir.mkdirs())
            val temp = File.createTempFile("export-", ".tmp", dir)
            try {
                file.copyTo(temp, true)
                var dest = File(dir, file.name)
                var i = 1
                while (dest.exists()) dest = File(dir, "${file.nameWithoutExtension} (${i++}).apk")
                check(temp.renameTo(dest))
                dest.path
            } finally { temp.delete() }
        }
    }

    suspend fun newerRelease(): String? = withContext(Dispatchers.IO) {
        val url = URL("https://api.github.com/repos/narcysolopez-dev/AntiSplit-N/releases/latest")
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 6000
            connection.readTimeout = 6000
            if (connection.responseCode != 200) return@withContext null
            val tag = connection.inputStream.bufferedReader().use { JSONObject(it.readText()).getString("tag_name") }
            val version = tag.removePrefix("v").substringBefore('-').split('.').map { it.toInt() }
            val installed = BuildConfig.VERSION_NAME.split('.').map(String::toInt)
            val diff = (0..2).firstOrNull { version.getOrElse(it) { 0 } != installed[it] }
            tag.takeIf { diff != null && version.getOrElse(diff) { 0 } > installed[diff] }
        } catch (_: Exception) { null } finally { connection.disconnect() }
    }
}
