package com.tzangzen.meishiire.util

import net.lingala.zip4j.exception.ZipException
import net.lingala.zip4j.io.inputstream.ZipInputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.Random
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream as JavaZipOutputStream

class ZipEncryptionUtilTest {

    private class SingleByteInputStream(private val delegate: InputStream) : InputStream() {
        override fun read(): Int = delegate.read()
        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (len == 0) return 0
            val byte = delegate.read()
            if (byte == -1) return -1
            b[off] = byte.toByte()
            return 1
        }
    }

    private class TrackingOutputStream(private val target: OutputStream) : OutputStream() {
        var isClosed = false
            private set
        override fun write(b: Int) = target.write(b)
        override fun write(b: ByteArray, off: Int, len: Int) = target.write(b, off, len)
        override fun flush() = target.flush()
        override fun close() {
            isClosed = true
            target.close()
        }
    }

    @Test
    fun probeFormat_plainCsvReturnsPlain() {
        val csvData = "company,name,email\nTest,User,user@example.com".toByteArray(StandardCharsets.UTF_8)
        val result = ZipEncryptionUtil.probeFormat(ByteArrayInputStream(csvData))
        assertEquals(ZipProbeResult.PLAIN, result)
    }

    @Test
    fun probeFormat_standardZipReturnsZipPlain() {
        val baos = ByteArrayOutputStream()
        JavaZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("manifest.json"))
            zos.write("{}".toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()
        }
        val result = ZipEncryptionUtil.probeFormat(ByteArrayInputStream(baos.toByteArray()))
        assertEquals(ZipProbeResult.ZIP_PLAIN, result)
    }

    @Test
    fun probeFormat_encryptedZipReturnsZipEncrypted() {
        val baos = ByteArrayOutputStream()
        val pwd = charArrayOf('p', 'a', 's', 's', '1')
        ZipEncryptionUtil.writeSingleEncryptedEntry(baos, "cards.csv", pwd) { out ->
            out.write("1,2,3".toByteArray(StandardCharsets.UTF_8))
        }
        val result = ZipEncryptionUtil.probeFormat(ByteArrayInputStream(baos.toByteArray()))
        assertEquals(ZipProbeResult.ZIP_ENCRYPTED, result)
    }

    @Test
    fun probeFormat_truncatedZipReturnsZipPlainWithoutThrowing() {
        val fourBytesMagic = byteArrayOf(0x50, 0x4B, 0x03, 0x04)
        val result = ZipEncryptionUtil.probeFormat(ByteArrayInputStream(fourBytesMagic))
        assertEquals(ZipProbeResult.ZIP_PLAIN, result)

        val emptyStream = ByteArrayInputStream(ByteArray(0))
        assertEquals(ZipProbeResult.PLAIN, ZipEncryptionUtil.probeFormat(emptyStream))
    }

    @Test
    fun probeFormat_singleByteStreamStillIdentifiesEncryptedZip() {
        val baos = ByteArrayOutputStream()
        val pwd = charArrayOf('t', 'e', 's', 't')
        ZipEncryptionUtil.writeSingleEncryptedEntry(baos, "test.txt", pwd) { out ->
            out.write("content".toByteArray(StandardCharsets.UTF_8))
        }
        val singleByteIs = SingleByteInputStream(ByteArrayInputStream(baos.toByteArray()))
        val result = ZipEncryptionUtil.probeFormat(singleByteIs)
        assertEquals(ZipProbeResult.ZIP_ENCRYPTED, result)
    }

    @Test
    fun validatePassword_emptyThrowsIllegalArgument() {
        val emptyPwd = charArrayOf()
        try {
            ZipEncryptionUtil.validatePassword(ByteArrayInputStream(ByteArray(0)), emptyPwd)
            fail("Expected IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            assertEquals("Password cannot be empty", e.message)
            assertFalse(e.message?.contains("pass") == true && e.message != "Password cannot be empty")
        }
    }

    @Test
    fun validatePassword_notEncryptedArchive() {
        val baos = ByteArrayOutputStream()
        JavaZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("data.txt"))
            zos.write("hello".toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()
        }
        val pwd = charArrayOf('1', '2', '3')
        val res = ZipEncryptionUtil.validatePassword(ByteArrayInputStream(baos.toByteArray()), pwd)
        assertTrue(res is PasswordValidationResult.NotEncrypted)
    }

    @Test
    fun validatePassword_emptyArchiveReturnsInvalidFormat() {
        val baos = ByteArrayOutputStream()
        JavaZipOutputStream(baos).use { /* no entries */ }
        val pwd = charArrayOf('a', 'b', 'c')
        val res = ZipEncryptionUtil.validatePassword(ByteArrayInputStream(baos.toByteArray()), pwd)
        assertTrue(res is PasswordValidationResult.InvalidFormat)
        assertEquals(PasswordValidationResult.InvalidFormat.MSG_EMPTY_ARCHIVE, (res as PasswordValidationResult.InvalidFormat).message)
    }

    @Test
    fun validatePassword_correctPasswordPreservesInputArray() {
        val baos = ByteArrayOutputStream()
        val originalPwd = charArrayOf('S', 'e', 'c', 'u', 'r', 'e', '!', '9')
        val pwdCopy = originalPwd.clone()
        ZipEncryptionUtil.writeSingleEncryptedEntry(baos, "notes.txt", originalPwd) { out ->
            out.write("Secret notes".toByteArray(StandardCharsets.UTF_8))
        }

        val res = ZipEncryptionUtil.validatePassword(ByteArrayInputStream(baos.toByteArray()), originalPwd)
        assertTrue(res is PasswordValidationResult.Valid)
        assertArrayEquals("Input password array must not be modified by the utility", pwdCopy, originalPwd)
    }

    @Test
    fun validatePassword_wrongPasswordReturnsWrongPassword() {
        val baos = ByteArrayOutputStream()
        val rightPwd = charArrayOf('r', 'i', 'g', 'h', 't')
        val wrongPwd = charArrayOf('w', 'r', 'o', 'n', 'g')
        ZipEncryptionUtil.writeSingleEncryptedEntry(baos, "notes.txt", rightPwd) { out ->
            out.write("Secret".toByteArray(StandardCharsets.UTF_8))
        }

        val res = ZipEncryptionUtil.validatePassword(ByteArrayInputStream(baos.toByteArray()), wrongPwd)
        assertTrue(res is PasswordValidationResult.WrongPassword)
    }

    @Test
    fun openZipInputStream_emptyPasswordThrowsIllegalArgument() {
        val emptyPwd = charArrayOf()
        try {
            ZipEncryptionUtil.openZipInputStream(ByteArrayInputStream(ByteArray(0)), emptyPwd)
            fail("Expected IllegalArgumentException for empty password")
        } catch (e: IllegalArgumentException) {
            assertEquals("Password cannot be empty", e.message)
        }
    }

    @Test
    fun openZipInputStream_readEncryptedWithoutPasswordThrowsOnNextEntry() {
        val baos = ByteArrayOutputStream()
        val pwd = charArrayOf('a', 'b', 'c')
        ZipEncryptionUtil.writeSingleEncryptedEntry(baos, "doc.txt", pwd) { out ->
            out.write("Content".toByteArray(StandardCharsets.UTF_8))
        }

        // 实测断言：不带密码（null）读取加密 ZIP 时，zip4j 在 getNextEntry 初始化 AES 解密器时即抛出 ZipException
        ZipEncryptionUtil.openZipInputStream(ByteArrayInputStream(baos.toByteArray()), null).use { zis ->
            try {
                zis.nextEntry
                fail("Expected ZipException on nextEntry when opening encrypted entry without password")
            } catch (ze: ZipException) {
                assertNotNull(ze)
            }
        }
    }

    @Test
    fun writeSingleEncryptedEntry_isolatesInnerClose() {
        val baos = ByteArrayOutputStream()
        val pwd = charArrayOf('p', 'a', 's', 's')
        // 验证即使内部代码（如 OutputStreamWriter.use）调用了 close()，也不会提前截断外层流
        ZipEncryptionUtil.writeSingleEncryptedEntry(baos, "nested.csv", pwd) { out ->
            java.io.OutputStreamWriter(out, StandardCharsets.UTF_8).use { writer ->
                writer.write("col1,col2\r\nval1,val2\r\n")
            }
        }

        // 外层流应为合法可解密的 ZIP
        val res = ZipEncryptionUtil.validatePassword(ByteArrayInputStream(baos.toByteArray()), pwd)
        assertEquals(PasswordValidationResult.Valid, res)
    }

    @Test
    fun writeSingleEncryptedEntry_exceptionClosesUnderlyingStream() {
        val trackingOut = TrackingOutputStream(ByteArrayOutputStream())
        val pwd = charArrayOf('t', 'e', 's', 't')
        try {
            ZipEncryptionUtil.writeSingleEncryptedEntry(trackingOut, "error.txt", pwd) { _ ->
                throw IllegalStateException("Simulated error in writerAction")
            }
            fail("Expected IllegalStateException")
        } catch (e: IllegalStateException) {
            assertEquals("Simulated error in writerAction", e.message)
            assertTrue("Underlying stream must be closed when an exception occurs", trackingOut.isClosed)
        }
    }

    @Test
    fun multiEntry_allEntriesAreEncrypted() {
        val baos = ByteArrayOutputStream()
        val pwd = charArrayOf('m', 'u', 'l', 't', 'i', '1')
        val zos = ZipEncryptionUtil.createEncryptedZipOutputStream(baos, pwd)
        val entries = listOf("manifest.json", "database.json", "photos/card_01.jpg")
        for (name in entries) {
            ZipEncryptionUtil.putEncryptedEntry(zos, name)
            zos.write("Content of $name".toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()
        }
        zos.close()

        val readEntries = mutableListOf<String>()
        ZipEncryptionUtil.openZipInputStream(ByteArrayInputStream(baos.toByteArray()), pwd).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                readEntries.add(entry.fileName)
                assertTrue("Entry ${entry.fileName} must be encrypted", entry.isEncrypted)
                entry = zis.nextEntry
            }
        }
        assertEquals(entries, readEntries)
    }

    @Test
    fun largeData_roundtripWithChineseNamesAndContent() {
        val baos = ByteArrayOutputStream()
        val pwd = charArrayOf('密', '码', '1', '2', '3')
        val largeSize = 3 * 1024 * 1024 + 128 // 约 3MB+
        val originalData = ByteArray(largeSize)
        Random(42).nextBytes(originalData)

        val entryName = "名片数据_backup_2026.bin"
        ZipEncryptionUtil.writeSingleEncryptedEntry(baos, entryName, pwd) { out ->
            out.write(originalData)
        }

        val restoredBaos = ByteArrayOutputStream()
        ZipEncryptionUtil.openZipInputStream(ByteArrayInputStream(baos.toByteArray()), pwd).use { zis ->
            val entry = zis.nextEntry
            assertNotNull(entry)
            assertEquals(entryName, entry.fileName)
            val buf = ByteArray(8192)
            var n: Int
            while (zis.read(buf).also { n = it } != -1) {
                restoredBaos.write(buf, 0, n)
            }
        }
        assertArrayEquals(originalData, restoredBaos.toByteArray())
    }

    @Test
    fun wipeAfter_clearsArrayCompletely() {
        val pwd = charArrayOf('S', 'e', 'c', 'r', 'e', 't', '1', '2', '3')
        val expectedWiped = CharArray(pwd.size) { '\u0000' }
        val executed = ZipEncryptionUtil.wipeAfter(pwd) { array ->
            assertEquals('S', array[0])
            true
        }
        assertTrue(executed)
        assertArrayEquals(expectedWiped, pwd)
    }

    @Test
    fun nonClosingOutputStream_writeArray_delegatesDirectlyWithoutSingleByteWrites() {
        class CallCountingOutputStream : OutputStream() {
            var singleByteWriteCount = 0
            var arrayWriteCount = 0

            override fun write(b: Int) {
                singleByteWriteCount++
            }

            override fun write(b: ByteArray, off: Int, len: Int) {
                arrayWriteCount++
            }
        }

        val countingStream = CallCountingOutputStream()
        val nonClosing = ZipEncryptionUtil.NonClosingOutputStream(countingStream)
        val data = ByteArray(3 * 1024 * 1024) // 3MB

        nonClosing.write(data, 0, data.size)

        assertEquals("write(Int) must not be called", 0, countingStream.singleByteWriteCount)
        assertTrue("write(ByteArray, Int, Int) must be called", countingStream.arrayWriteCount > 0)
    }
}
