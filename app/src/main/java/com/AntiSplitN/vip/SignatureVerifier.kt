package com.AntiSplitN.vip

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import java.security.MessageDigest
import java.util.Locale

internal object SignatureVerifier {
    private val encodedDigest = byteArrayOf(
        63, -77, 19, -48, 71, -70, -21, 106,
        49, -123, 45, -29, -109, 87, 47, -65,
        -93, -127, 120, 92, -7, -24, -17, -55,
        62, -5, 37, 67, 91, 54, -79, -32
    )

    fun enforce(context: Context) {
        val trusted = try {
            val debuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
            (BuildConfig.BUILD_TYPE != "release" || !debuggable) && hasExpectedSigner(context)
        } catch (_: Exception) {
            false
        }
        if (!trusted) {
            Process.killProcess(Process.myPid())
            System.exit(1)
        }
    }

    @Suppress("DEPRECATION")
    private fun hasExpectedSigner(context: Context): Boolean {
        val packages = context.packageManager
        val name = context.packageName
        val signers = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packages.getPackageInfo(name, PackageManager.GET_SIGNING_CERTIFICATES)
                .signingInfo?.apkContentsSigners
        } else {
            packages.getPackageInfo(name, PackageManager.GET_SIGNATURES).signatures
        }
        val signer = signers?.singleOrNull() ?: return false
        val digest = MessageDigest.getInstance("SHA-256").digest(signer.toByteArray())
        val expected = ByteArray(encodedDigest.size) { (encodedDigest[it].toInt() xor 0x59).toByte() }
        return fingerprint(digest) == fingerprint(expected)
    }

    private fun fingerprint(bytes: ByteArray) =
        bytes.joinToString(":") { String.format(Locale.ROOT, "%02X", it.toInt() and 0xff) }
}
