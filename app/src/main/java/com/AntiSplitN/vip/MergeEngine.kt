package com.AntiSplitN.vip

import android.content.Context
import android.net.Uri
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.android.apksig.ApkSigner
import com.android.apksig.ApkVerifier
import com.reandroid.apk.AndroidManifestBlockMerger
import com.reandroid.apk.ApkModule
import com.reandroid.app.AndroidManifest
import java.io.File
import java.io.OutputStream
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.cert.X509Certificate
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import javax.security.auth.x500.X500Principal

data class Part(val file: File, val label: String, val split: String?, val pkg: String, val version: Int)

object MergeEngine {
    fun unpack(context: Context, uri: Uri, dir: File): List<Pair<File, String>> {
        val archive = File(dir, "bundle")
        requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
            archive.outputStream().use { input.copyTo(it) }
        }
        return ZipFile(archive).use { zip ->
            val entries = zip.entries().asSequence().filter { it.name.endsWith(".apk", true) }.toList()
            val splits = entries.filter { it.name.startsWith("splits/") }.ifEmpty { entries }
            require(splits.isNotEmpty()) { "El archivo no contiene módulos APK legibles." }
            require(splits.size <= 2048) { "Demasiados módulos." }
            splits.mapIndexed { i, entry ->
                val file = File(dir, "module-$i.apk")
                require(entry.size in 1..dir.usableSpace) { "Tamaño de módulo inválido o espacio insuficiente." }
                zip.getInputStream(entry).use { input -> file.outputStream().use { input.copyTo(it) } }
                file to entry.name
            }
        }.also { archive.delete() }
    }

    fun inspect(file: File, label: String): Part = ApkModule.loadApkFile(file).use { module ->
        module.setLoadDefaultFramework(false)
        val manifest = requireNotNull(module.androidManifest)
        Part(file, label, manifest.split?.takeIf { it.isNotEmpty() }, manifest.packageName, module.versionCode)
    }

    fun forDevice(context: Context, parts: List<Part>): Set<Part> {
        val config = context.resources.configuration
        val languages = (0 until config.locales.size()).map { config.locales[it].language }
        val abis = Build.SUPPORTED_ABIS.map { it.replace('-', '_') }
        val knownAbis = setOf("arm64_v8a", "armeabi_v7a", "armeabi", "x86", "x86_64", "mips", "mips64", "riscv64")
        val densities = mapOf("ldpi" to 120, "mdpi" to 160, "tvdpi" to 213, "hdpi" to 240, "xhdpi" to 320, "xxhdpi" to 480, "xxxhdpi" to 640)
        fun qualifier(part: Part) = part.split.orEmpty().substringAfter("config.", "")
        fun density(q: String) = densities[q] ?: q.removeSuffix("dpi").takeIf { q.endsWith("dpi") }?.toIntOrNull()
        return parts.groupBy { it.split.orEmpty().substringBefore("config.") }.values.flatMap { group ->
            val present = group.map(::qualifier)
            val abi = abis.firstOrNull { it in present }
            val dpi = present.mapNotNull(::density).minByOrNull { kotlin.math.abs(it - config.densityDpi) }
            group.filter {
                val q = qualifier(it)
                when {
                    q in knownAbis -> q == abi
                    density(q) != null -> density(q) == dpi
                    q.matches(Regex("[a-z]{2,3}([_-]r?[A-Z]{2})?")) -> q.takeWhile(Char::isLowerCase) in languages
                    else -> true
                }
            }
        }.toSet()
    }

    fun merge(parts: List<Part>, force: Boolean, level: Int, sign: Boolean, dir: File, log: (String) -> Unit): File {
        val base = requireNotNull(parts.singleOrNull { it.split == null }) { "Selecciona exactamente un módulo base." }
        require(force || parts.all { it.pkg == base.pkg && it.version == base.version }) { "Paquetes o versiones incompatibles." }
        val modules = mutableListOf<ApkModule>()
        val unsigned = File(dir, "combined.apk")
        log("Found modules: ${parts.size}")
        try {
            val hashes = mutableSetOf<java.nio.ByteBuffer>()
            ApkModule().use { result ->
                result.setLoadDefaultFramework(false)
                val manifests = AndroidManifestBlockMerger()
                for (part in listOf(base) + parts.filter { it != base }.sortedBy { it.split }) {
                    val module = ApkModule.loadApkFile(part.file)
                    modules += module
                    module.setLoadDefaultFramework(false)
                    for (dex in module.listDexFiles()) {
                        val digest = MessageDigest.getInstance("SHA-256")
                        dex.openStream().use { input ->
                            val buffer = ByteArray(65536)
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                digest.update(buffer, 0, count)
                            }
                        }
                        if (!hashes.add(java.nio.ByteBuffer.wrap(digest.digest()))) module.removeInputSource(dex.alias)
                    }
                    result.merge(module)
                    if (part == base) manifests.initializeBase(result.androidManifest)
                    else manifests.merge(module.androidManifest)
                }
                log("Saneando manifiesto…")
                manifests.sanitize(result)
                val manifest = result.androidManifest
                manifest.getNamedElement(AndroidManifest.PATH_APPLICATION_META_DATA, "com.android.vending.splits")?.removeSelf()
                result.refreshManifest()
                if (result.hasTableBlock()) result.refreshTable()
                log("Guardando…")
                writeAligned(result, unsigned, level)
            }
        } finally {
            modules.forEach { it.close() }
        }
        if (!sign) return unsigned
        log("Firmando APK…")
        val output = File(dir, "signed.apk")
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val alias = "AntiSplitN-output"
        if (!store.containsAlias(alias)) {
            val generator = KeyPairGenerator.getInstance("RSA", "AndroidKeyStore")
            val spec = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
                .setKeySize(2048).setDigests("SHA-256", "SHA-512").setSignaturePaddings("PKCS1")
                .setCertificateSubject(X500Principal("CN=AntiSplit N")).build()
            generator.initialize(spec)
            generator.generateKeyPair()
        }
        val key = store.getEntry(alias, null) as KeyStore.PrivateKeyEntry
        val signer = ApkSigner.SignerConfig.Builder(alias, key.privateKey, key.certificateChain.map { it as X509Certificate }).build()
        ApkSigner.Builder(listOf(signer)).setInputApk(unsigned).setOutputApk(output)
            .setMinSdkVersion(24).setV1SigningEnabled(true).setV2SigningEnabled(true).setV3SigningEnabled(true)
            .setV4SigningEnabled(false).setLibraryPageAlignmentBytes(16384).build().sign()
        check(ApkVerifier.Builder(output).setMinCheckedPlatformVersion(24).build().verify().isVerified) { "Firma inválida." }
        return output
    }

    private fun writeAligned(module: ApkModule, file: File, level: Int) {
        val signature = Regex("META-INF/(MANIFEST\\.MF|[^/]+\\.(SF|RSA|DSA|EC)|SIG-[^/]+)", RegexOption.IGNORE_CASE)
        file.outputStream().buffered().use { stream ->
            val counter = object : OutputStream() {
                var size = 0L
                override fun write(b: Int) { stream.write(b); size++ }
                override fun write(b: ByteArray, off: Int, len: Int) { stream.write(b, off, len); size += len }
            }
            ZipOutputStream(counter).use { zip ->
                zip.setLevel(level)
                for (source in module.inputSources.sortedBy { it.alias }) {
                    val name = source.alias
                    if (signature.matches(name)) continue
                    val entry = ZipEntry(name)
                    entry.time = 1_000_000_000_000L
                    val native = name.startsWith("lib/") && name.endsWith(".so")
                    if (native || name == "resources.arsc" || level == 0 || (level == -1 && source.isUncompressed)) {
                        entry.method = ZipEntry.STORED
                        entry.size = source.length
                        entry.compressedSize = entry.size
                        entry.crc = source.crc
                        val align = if (native) 16384 else 4
                        val offset = counter.size + 30 + name.toByteArray(Charsets.UTF_8).size
                        if (offset % align != 0L) {
                            val padding = 2 + ((align - (offset + 6) % align) % align).toInt()
                            entry.extra = ByteArray(4 + padding).apply {
                                this[0] = 0x35; this[1] = 0xD9.toByte()
                                this[2] = padding.toByte(); this[3] = (padding shr 8).toByte()
                                this[4] = align.toByte(); this[5] = (align shr 8).toByte()
                            }
                        }
                    }
                    zip.putNextEntry(entry)
                    source.write(zip)
                    zip.closeEntry()
                }
            }
        }
    }
}
