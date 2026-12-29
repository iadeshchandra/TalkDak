package app.talkdak.dialer.core

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest

/** Anti-clone proof shown in Settings → About: this build's package id and
 *  its actual signing-certificate SHA-256, computed on-device. Users compare
 *  with docs/OFFICIAL.md in the official repo; mismatch = not official.
 *  A clone can copy every pixel but not the release signing key. */
object OfficialProof {
    const val OFFICIAL_REPO = "https://github.com/iadeshchandra/TalkDak"

    fun signingSha256(context: Context): String? = runCatching {
        val pm = context.packageManager
        val certs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(
                context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            info.signingInfo?.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
                .signatures
        }
        val first = certs?.firstOrNull() ?: return null
        MessageDigest.getInstance("SHA-256").digest(first.toByteArray())
            .joinToString(":") { "%02X".format(it) }
    }.getOrNull()
}
