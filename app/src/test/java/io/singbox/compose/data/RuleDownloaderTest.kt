package io.singbox.compose.data

import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.DeflaterOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RuleDownloaderTest {
    @Test
    fun detectsValidBinaryAndSourceRuleSets() {
        val srs = tempFile("SRS".toByteArray() + byteArrayOf(2) + zlib(byteArrayOf(1, 2, 3)))
        val json = tempFile("""{"version":1,"rules":[]}""".toByteArray())

        assertEquals(RuleSetFormat.BINARY, RuleDownloader.detectFormat(srs))
        assertEquals(RuleSetFormat.SOURCE, RuleDownloader.detectFormat(json))
    }

    @Test
    fun rejectsTruncatedOrUnsupportedBinaryRuleSets() {
        val validZlib = zlib(ByteArray(256) { 7 })
        val truncated = tempFile(
            "SRS".toByteArray() + byteArrayOf(2) + validZlib.copyOf(8),
        )
        val unsupportedVersion = tempFile(
            "SRS".toByteArray() + byteArrayOf(9) + validZlib,
        )
        val tooShort = tempFile(byteArrayOf(0x53, 0x52))

        assertThrows(IllegalArgumentException::class.java) {
            RuleDownloader.detectFormat(truncated)
        }
        assertThrows(IllegalArgumentException::class.java) {
            RuleDownloader.detectFormat(unsupportedVersion)
        }
        assertThrows(IllegalArgumentException::class.java) {
            RuleDownloader.detectFormat(tooShort)
        }
    }

    @Test
    fun rejectsMalformedJsonRuleSets() {
        val brokenJson = tempFile("{not json".toByteArray())
        val missingRules = tempFile("""{"version":1}""".toByteArray())
        val notJson = tempFile("plain text".toByteArray())

        assertThrows(IllegalArgumentException::class.java) {
            RuleDownloader.detectFormat(brokenJson)
        }
        assertThrows(IllegalArgumentException::class.java) {
            RuleDownloader.detectFormat(missingRules)
        }
        assertThrows(IllegalArgumentException::class.java) {
            RuleDownloader.detectFormat(notJson)
        }
    }

    private fun tempFile(bytes: ByteArray): File =
        File.createTempFile("rule-test", ".tmp").apply {
            writeBytes(bytes)
            deleteOnExit()
        }

    private fun zlib(bytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        DeflaterOutputStream(out).use { it.write(bytes) }
        return out.toByteArray()
    }
}
