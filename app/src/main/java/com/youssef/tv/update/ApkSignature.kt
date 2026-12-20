package com.youssef.tv.update

import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import java.io.File
import java.security.MessageDigest

/**
 * The update is ours only if it carries the certificate this install was signed with.
 *
 * GitHub serves the release asset, and the app trusts the tag it reads there. That trust is
 * worth one check the phone can make by itself: the signature. The certificate is not written
 * into the source; it is read from the copy of the app that is already installed, which is the
 * key any update has to match for Android to accept it at all.
 */
object ApkSignature {

    /** SHA-256 of the certificate that signed the APK at [path], or null when it cannot be read. */
    fun certificateSha256(context: Context, path: File): String? = runCatching {
        if (!path.exists() || path.length() <= 0L) return null
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val archive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageArchiveInfo(
                path.absolutePath,
                PackageManager.PackageInfoFlags.of(flags.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageArchiveInfo(path.absolutePath, flags)
        } ?: return null
        @Suppress("DEPRECATION")
        val signatures: Array<Signature>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archive.signingInfo?.apkContentsSigners
        } else {
            archive.signatures
        }
        val certificate = signatures?.firstOrNull()?.toByteArray() ?: return null
        MessageDigest.getInstance("SHA-256").digest(certificate)
            .joinToString("") { byte -> "%02x".format(byte) }
    }.getOrNull()

    /** SHA-256 of the certificate this installation was signed with. */
    private fun installedSha256(context: Context): String? = runCatching {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(flags.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, flags)
        }
        @Suppress("DEPRECATION")
        val signatures: Array<Signature>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners
        } else {
            info.signatures
        }
        val certificate = signatures?.firstOrNull()?.toByteArray() ?: return null
        MessageDigest.getInstance("SHA-256").digest(certificate)
            .joinToString("") { byte -> "%02x".format(byte) }
    }.getOrNull()

    /** True when the file carries the same certificate as this install. An unreadable file is not. */
    fun isOurs(context: Context, path: File): Boolean {
        val theirs = certificateSha256(context, path) ?: return false
        val ours = installedSha256(context) ?: return false
        return theirs.equals(ours, ignoreCase = true)
    }
}
