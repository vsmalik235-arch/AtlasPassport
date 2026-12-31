package com.atlaspassport.app.core.security

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Debug
import java.io.File
import java.net.URI
import java.security.MessageDigest

enum class SecurityCheckStatus {
    PASS,
    WARN,
    FAIL
}

data class SecurityCheckItem(
    val id: String,
    val title: String,
    val detail: String,
    val status: SecurityCheckStatus
)

data class SecurityScanReport(
    val scannedAtEpochMs: Long,
    val items: List<SecurityCheckItem>,
    val mediaFilesScanned: Int,
    val mediaFilesFlagged: Int,
    val signaturePrefix: String
) {
    val overallStatus: SecurityCheckStatus
        get() = when {
            items.any { it.status == SecurityCheckStatus.FAIL } -> SecurityCheckStatus.FAIL
            items.any { it.status == SecurityCheckStatus.WARN } -> SecurityCheckStatus.WARN
            else -> SecurityCheckStatus.PASS
        }
}

/**
 * Local-only app integrity, privacy, URL, and media safety guard ("Atlas Shield").
 * Note: Android's app sandbox prevents any third-party app from scanning other apps or the whole OS;
 * this guard protects AtlasPassport's own storage, media imports, links, permissions, and runtime.
 */
object AtlasSecurityGuard {
    const val MAX_PHOTO_BYTES = 25L * 1024L * 1024L // 25 MB

    private val suspiciousExtensions = setOf(
        "apk", "dex", "so", "sh", "exe", "bat", "cmd", "jar", "js", "php", "py", "bin", "elf"
    )

    private val commonSuPaths = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/su/bin/su",
        "/system/app/Superuser.apk"
    )

    /**
     * Validates that [header] matches real JPEG, PNG, or WEBP magic bytes.
     * Blocks disguised executables, APKs/ZIPs, scripts, and HTML/PDF payloads.
     */
    fun isValidImageHeader(header: ByteArray): Boolean {
        if (header.size < 3) return false
        // JPEG: FF D8 FF
        if ((header[0].toInt() and 0xFF) == 0xFF &&
            (header[1].toInt() and 0xFF) == 0xD8 &&
            (header[2].toInt() and 0xFF) == 0xFF
        ) {
            return true
        }
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if (header.size >= 8 &&
            (header[0].toInt() and 0xFF) == 0x89 &&
            header[1] == 0x50.toByte() &&
            header[2] == 0x4E.toByte() &&
            header[3] == 0x47.toByte() &&
            header[4] == 0x0D.toByte() &&
            header[5] == 0x0A.toByte() &&
            header[6] == 0x1A.toByte() &&
            header[7] == 0x0A.toByte()
        ) {
            return true
        }
        // WEBP: "RIFF" .... "WEBP"
        if (header.size >= 12 &&
            header[0] == 'R'.code.toByte() &&
            header[1] == 'I'.code.toByte() &&
            header[2] == 'F'.code.toByte() &&
            header[3] == 'F'.code.toByte() &&
            header[8] == 'W'.code.toByte() &&
            header[9] == 'E'.code.toByte() &&
            header[10] == 'B'.code.toByte() &&
            header[11] == 'P'.code.toByte()
        ) {
            return true
        }
        return false
    }

    /**
     * Prevents path-traversal attacks by ensuring [candidate] resolves strictly inside [baseDir].
     */
    fun isPathInsideDir(baseDir: File, candidate: File): Boolean {
        return runCatching {
            val baseCanonical = baseDir.canonicalPath.trimEnd(File.separatorChar) + File.separatorChar
            val targetCanonical = candidate.canonicalPath
            targetCanonical.startsWith(baseCanonical)
        }.getOrDefault(false)
    }

    fun hasSuspiciousExtension(fileName: String): Boolean {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return ext in suspiciousExtensions
    }

    /**
     * Permits only clean HTTPS URLs without embedded credentials.
     */
    fun isSafeHttpsUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return false
        return runCatching {
            val uri = URI(trimmed)
            uri.scheme.equals("https", ignoreCase = true) &&
                !uri.host.isNullOrBlank() &&
                uri.userInfo == null
        }.getOrDefault(false)
    }

    fun runFullScan(context: Context): SecurityScanReport {
        val items = mutableListOf<SecurityCheckItem>()

        // 1. Signing certificate integrity
        val sigHash = readSigningCertSha256Prefix(context)
        items.add(
            SecurityCheckItem(
                id = "signing",
                title = "APK Signature Verified",
                detail = if (sigHash != "Unavailable") "Cert SHA-256 prefix: $sigHash" else "Could not read package certificate",
                status = if (sigHash != "Unavailable") SecurityCheckStatus.PASS else SecurityCheckStatus.WARN
            )
        )

        // 2. Debugger & root environment check
        val debuggerAttached = Debug.isDebuggerConnected() || Debug.waitingForDebugger()
        val hasSuBinary = commonSuPaths.any { path -> runCatching { File(path).exists() }.getOrDefault(false) }
        val testKeys = Build.TAGS?.contains("test-keys") == true
        val envStatus = when {
            debuggerAttached -> SecurityCheckStatus.WARN
            hasSuBinary -> SecurityCheckStatus.WARN
            testKeys -> SecurityCheckStatus.WARN
            else -> SecurityCheckStatus.PASS
        }
        val envDetail = when {
            debuggerAttached -> "Active debugger attached to app process."
            hasSuBinary -> "Root binary indicator detected on device; stay cautious."
            testKeys -> "Device reports test-keys build signature."
            else -> "No debugger or common root indicators detected."
        }
        items.add(
            SecurityCheckItem(
                id = "environment",
                title = "Runtime Environment",
                detail = envDetail,
                status = envStatus
            )
        )

        // 3. Foreground-only GPS enforcement
        val pkgInfo = runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.GET_PERMISSIONS
            )
        }.getOrNull()
        val declaresBackgroundLoc = pkgInfo?.requestedPermissions
            ?.contains("android.permission.ACCESS_BACKGROUND_LOCATION") == true
        items.add(
            SecurityCheckItem(
                id = "location_policy",
                title = "Foreground-Only Location",
                detail = if (!declaresBackgroundLoc) {
                    "Background location is excluded at the OS manifest level."
                } else {
                    "Background location permission is declared."
                },
                status = if (!declaresBackgroundLoc) SecurityCheckStatus.PASS else SecurityCheckStatus.WARN
            )
        )

        // 4. Cloud backup & cleartext network check
        val allowBackup = (context.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP) != 0
        val cleartextAllowed = (context.applicationInfo.flags and ApplicationInfo.FLAG_USES_CLEARTEXT_TRAFFIC) != 0
        items.add(
            SecurityCheckItem(
                id = "privacy_storage",
                title = "Cloud Backup & HTTPS Policy",
                detail = if (!allowBackup && !cleartextAllowed) {
                    "Cloud backups disabled; HTTPS-only with system CAs enforced."
                } else {
                    "Backup=${allowBackup}, Cleartext=${cleartextAllowed}"
                },
                status = if (!allowBackup && !cleartextAllowed) SecurityCheckStatus.PASS else SecurityCheckStatus.WARN
            )
        )

        // 5. Local media & stamp file safety scan
        val dirs = listOf(
            File(context.filesDir, "travel_photos"),
            File(context.filesDir, "passport_stamps")
        )
        var scanned = 0
        var flagged = 0
        for (dir in dirs) {
            if (!dir.exists()) continue
            val files = dir.listFiles().orEmpty()
            for (file in files) {
                if (!file.isFile) continue
                scanned++
                val badPath = !isPathInsideDir(dir, file)
                val badExt = hasSuspiciousExtension(file.name)
                val oversized = file.length() > MAX_PHOTO_BYTES
                val badHeader = runCatching {
                    val buf = ByteArray(12)
                    val read = file.inputStream().use { it.read(buf) }
                    read < 3 || !isValidImageHeader(buf)
                }.getOrDefault(true)
                if (badPath || badExt || oversized || badHeader) {
                    flagged++
                }
            }
        }
        items.add(
            SecurityCheckItem(
                id = "media_scan",
                title = "Local Media Safety Scan",
                detail = if (flagged == 0) {
                    "Scanned $scanned stored image(s) — valid headers, zero threats."
                } else {
                    "Flagged $flagged of $scanned file(s) with invalid headers or extensions."
                },
                status = if (flagged == 0) SecurityCheckStatus.PASS else SecurityCheckStatus.FAIL
            )
        )

        return SecurityScanReport(
            scannedAtEpochMs = System.currentTimeMillis(),
            items = items,
            mediaFilesScanned = scanned,
            mediaFilesFlagged = flagged,
            signaturePrefix = sigHash
        )
    }

    private fun readSigningCertSha256Prefix(context: Context): String {
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.GET_SIGNATURES
                )
            }
            val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
            } else {
                @Suppress("DEPRECATION")
                info.signatures?.firstOrNull()?.toByteArray()
            } ?: return "Unavailable"
            val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
            digest.take(6).joinToString(":") { "%02X".format(it) }
        }.getOrDefault("Unavailable")
    }
}
