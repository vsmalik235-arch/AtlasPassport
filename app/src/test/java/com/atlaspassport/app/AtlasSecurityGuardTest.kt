package com.atlaspassport.app

import com.atlaspassport.app.core.security.AtlasSecurityGuard
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class AtlasSecurityGuardTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun isValidImageHeader_acceptsJpegPngWebp_andRejectsSpoofedFiles() {
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0, 0)
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0)
        val webp = byteArrayOf('R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(), 1, 2, 3, 4, 'W'.code.toByte(), 'E'.code.toByte(), 'B'.code.toByte(), 'P'.code.toByte())

        // Disguised APK / ZIP ("PK\x03\x04"), ELF binary, shell script
        val apkZip = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0, 0, 0, 0, 0, 0, 0, 0)
        val elf = byteArrayOf(0x7F, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte(), 0, 0)
        val shellScript = "#!/bin/sh\nrm -rf /".toByteArray()

        assertTrue(AtlasSecurityGuard.isValidImageHeader(jpeg))
        assertTrue(AtlasSecurityGuard.isValidImageHeader(png))
        assertTrue(AtlasSecurityGuard.isValidImageHeader(webp))

        assertFalse(AtlasSecurityGuard.isValidImageHeader(apkZip))
        assertFalse(AtlasSecurityGuard.isValidImageHeader(elf))
        assertFalse(AtlasSecurityGuard.isValidImageHeader(shellScript))
        assertFalse(AtlasSecurityGuard.isValidImageHeader(byteArrayOf(0x01, 0x02)))
    }

    @Test
    fun isSafeHttpsUrl_blocksHttpJavascriptFileIntentAndCredentials() {
        assertTrue(AtlasSecurityGuard.isSafeHttpsUrl("https://en.wikivoyage.org/wiki/Singapore"))
        assertTrue(AtlasSecurityGuard.isSafeHttpsUrl("https://tiles.openfreemap.org/styles/liberty"))

        assertFalse(AtlasSecurityGuard.isSafeHttpsUrl("http://example.com/map"))
        assertFalse(AtlasSecurityGuard.isSafeHttpsUrl("javascript:alert(1)"))
        assertFalse(AtlasSecurityGuard.isSafeHttpsUrl("file:///etc/passwd"))
        assertFalse(AtlasSecurityGuard.isSafeHttpsUrl("intent://scan/#Intent"))
        assertFalse(AtlasSecurityGuard.isSafeHttpsUrl("https://user:pass@evil.example/path"))
        assertFalse(AtlasSecurityGuard.isSafeHttpsUrl(""))
    }

    @Test
    fun isPathInsideDir_blocksPathTraversal() {
        val baseDir = tempFolder.newFolder("travel_photos")
        val safeFile = File(baseDir, "photo_123.jpg")
        val traversal = File(baseDir, "../secret.db")

        assertTrue(AtlasSecurityGuard.isPathInsideDir(baseDir, safeFile))
        assertFalse(AtlasSecurityGuard.isPathInsideDir(baseDir, traversal))
    }

    @Test
    fun hasSuspiciousExtension_flagsExecutablesAndScripts() {
        assertTrue(AtlasSecurityGuard.hasSuspiciousExtension("update.apk"))
        assertTrue(AtlasSecurityGuard.hasSuspiciousExtension("payload.sh"))
        assertTrue(AtlasSecurityGuard.hasSuspiciousExtension("lib.so"))
        assertFalse(AtlasSecurityGuard.hasSuspiciousExtension("singapore_sunset.jpg"))
        assertFalse(AtlasSecurityGuard.hasSuspiciousExtension("kyoto_stamp.png"))
    }
}
