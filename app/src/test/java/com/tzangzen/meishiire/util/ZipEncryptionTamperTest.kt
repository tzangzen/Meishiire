package com.tzangzen.meishiire.util

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Random

class ZipEncryptionTamperTest {

    @Test
    fun testCiphertextTamperFailsMacValidation() {
        val pwd = "tamper_test_pwd".toCharArray()
        val random = Random(999)
        val payload = ByteArray(4096)
        random.nextBytes(payload)

        val bos = ByteArrayOutputStream()
        ZipEncryptionUtil.writeSingleEncryptedEntry(bos, "data.bin", pwd) { out ->
            out.write(payload)
        }
        val zipBytes = bos.toByteArray()

        val buf = ByteBuffer.wrap(zipBytes).order(ByteOrder.LITTLE_ENDIAN)
        val nameLen = buf.getShort(26).toInt() and 0xFFFF
        val extraLen = buf.getShort(28).toInt() and 0xFFFF
        val cipherStart = 30 + nameLen + extraLen + 18

        val tampered = zipBytes.clone()
        tampered[cipherStart + 500] = (tampered[cipherStart + 500].toInt() xor 0xFF).toByte()

        val valResult = ZipEncryptionUtil.validatePassword(ByteArrayInputStream(tampered), pwd)
        assertTrue(
            valResult is PasswordValidationResult.InvalidFormat &&
                valResult.message == PasswordValidationResult.InvalidFormat.MSG_CORRUPTED_ARCHIVE
        )

        var caughtExpectedIoException = false
        try {
            ZipEncryptionUtil.openZipInputStream(ByteArrayInputStream(tampered), pwd).use { zis ->
                val entry = zis.nextEntry
                val buffer = ByteArray(1024)
                while (zis.read(buffer) != -1) {}
            }
        } catch (_: IOException) {
            caughtExpectedIoException = true
        }
        assertTrue(caughtExpectedIoException)
    }
}
