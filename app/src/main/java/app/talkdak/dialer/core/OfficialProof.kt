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

    /** SHA-256 of the pinned PUBLIC debug key (debug.keystore.b64).
     *  A build signed with it is a test build, never an official
     *  release, and About says so instead of implying proof. */
    const val DEBUG_SHA256 =
        "6D:73:F0:7B:ED:B0:42:78:68:88:0B:60:C6:59:D1:A1:" +
        "78:03:B0:C4:97:7F:2F:F1:57:ED:27:F9:D5:62:C1:CE"

    fun isDebugSigned(context: Context): Boolean =
        signingSha256(context) == DEBUG_SHA256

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
