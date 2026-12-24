package com.tzangzen.meishiire.util

import net.lingala.zip4j.exception.ZipException
import net.lingala.zip4j.headers.HeaderReader
import net.lingala.zip4j.io.inputstream.ZipInputStream
import net.lingala.zip4j.io.outputstream.ZipOutputStream
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.CompressionMethod
import net.lingala.zip4j.model.enums.EncryptionMethod
import java.io.ByteArrayInputStream
import java.io.FilterOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.SequenceInputStream
import java.nio.charset.StandardCharsets
import java.util.Arrays

enum class ZipProbeResult {
    PLAIN,
    ZIP_PLAIN,
    ZIP_ENCRYPTED
}

sealed class PasswordValidationResult {
    object Valid : PasswordValidationResult()
    object WrongPassword : PasswordValidationResult()
    object NotEncrypted : PasswordValidationResult()
    data class InvalidFormat(val message: String) : PasswordValidationResult() {
        companion object {
            const val MSG_EMPTY_ARCHIVE = "EMPTY_ARCHIVE"
            const val MSG_CORRUPTED_ARCHIVE = "CORRUPTED_ARCHIVE"
        }
    }
}

/**
 * Pure Kotlin encrypted ZIP utility.
 * Requirements:
 * 1. Never wipes the caller-provided CharArray internally;
 * 2. Password parameter is CharArray only—never converted to String, logged, or put in exception messages;
 * 3. Callers must wipe the password array only after all related streams are fully closed.
 */
object ZipEncryptionUtil {

    private val ZIP_MAGIC = byteArrayOf(0x50.toByte(), 0x4B.toByte(), 0x03.toByte(), 0x04.toByte())

    /**
     * Probe the input stream format.
     * Reads up to 4 bytes; returns PLAIN if fewer than 4 bytes or not PK\x03\x04.
     * Otherwise prepends the 4-byte magic via SequenceInputStream and parses the first LocalFileHeader with HeaderReader.
     *
     * Why HeaderReader:
     * Parses only header metadata to check isEncrypted without ZipInputStream throwing
     * "empty or null password provided for AES decryption" when no password is supplied.
     *
     * Notes:
     * 1. HeaderReader is an internal zip4j class, not a documented public API; version is pinned to 2.11.6—recheck on upgrades;
     * 2. Does not close the input stream; caller owns closing it;
     * 3. Consumes leading bytes, so caller must reopen the stream after probing.
     * Returns ZIP_PLAIN if truncated or unreadable (e.g. only 4 magic bytes), without throwing.
     */
    fun probeFormat(inputStream: InputStream): ZipProbeResult {
        val magic = ByteArray(4)
        var totalRead = 0
        while (totalRead < 4) {
            val count = inputStream.read(magic, totalRead, 4 - totalRead)
            if (count == -1) break
            totalRead += count
        }
        if (totalRead < 4 || !magic.contentEquals(ZIP_MAGIC)) {
            return ZipProbeResult.PLAIN
        }

        val restoredStream = SequenceInputStream(ByteArrayInputStream(magic), inputStream)
        return try {
            val localFileHeader = HeaderReader().readLocalFileHeader(restoredStream, StandardCharsets.UTF_8)
            when {
                localFileHeader == null -> ZipProbeResult.ZIP_PLAIN
                localFileHeader.isEncrypted -> ZipProbeResult.ZIP_ENCRYPTED
                else -> ZipProbeResult.ZIP_PLAIN
            }
        } catch (_: Exception) {
            ZipProbeResult.ZIP_PLAIN
        }
    }

    /**
     * Password pre-check (no disk writes, no DB writes).
     * Reads and discards the entire first entry until EOF.
     * Throws IllegalArgumentException if password is empty.
     * Caller must wipe the password array after completion and stream close.
     */
    fun validatePassword(inputStream: InputStream, password: CharArray): PasswordValidationResult {
        if (password.isEmpty()) {
            throw IllegalArgumentException("Password cannot be empty")
        }
        val buffer = ByteArray(4096)
        try {
            ZipInputStream(inputStream, password, StandardCharsets.UTF_8).use { zis ->
                val entry = zis.nextEntry ?: return PasswordValidationResult.InvalidFormat(
                    PasswordValidationResult.InvalidFormat.MSG_EMPTY_ARCHIVE
                )
                if (!entry.isEncrypted) {
                    return PasswordValidationResult.NotEncrypted
                }
                while (zis.read(buffer) != -1) {
                    // Read and discard without writing to disk
                }
            }
            return PasswordValidationResult.Valid
        } catch (ze: ZipException) {
            return if (ze.type == ZipException.Type.WRONG_PASSWORD) {
                PasswordValidationResult.WrongPassword
            } else {
                PasswordValidationResult.InvalidFormat(PasswordValidationResult.InvalidFormat.MSG_CORRUPTED_ARCHIVE)
            }
        } catch (_: Exception) {
            return PasswordValidationResult.InvalidFormat(PasswordValidationResult.InvalidFormat.MSG_CORRUPTED_ARCHIVE)
        }
    }

    /**
     * Write a single encrypted ZIP entry (for CSV export).
     * On success, closes ZipOutputStream along with the underlying outputStream.
     * If writerAction throws, closes outputStream directly without closing ZipOutputStream (to avoid a truncated yet seemingly valid ZIP), then rethrows.
     * Caller must delete the incomplete output file on failure.
     */
    fun writeSingleEncryptedEntry(
        outputStream: OutputStream,
        entryName: String,
        password: CharArray,
        writerAction: (OutputStream) -> Unit
    ) {
        if (password.isEmpty()) {
            throw IllegalArgumentException("Password cannot be empty")
        }
        val params = ZipParameters().apply {
            fileNameInZip = entryName
            isEncryptFiles = true
            encryptionMethod = EncryptionMethod.AES
            aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
            compressionMethod = CompressionMethod.DEFLATE
        }
        val zos = ZipOutputStream(outputStream, password, StandardCharsets.UTF_8)
        try {
            zos.putNextEntry(params)
            writerAction(NonClosingOutputStream(zos))
            zos.closeEntry()
            zos.close()
        } catch (e: Throwable) {
            try {
                outputStream.close()
            } catch (_: Throwable) {
            }
            throw e
        }
    }

    /**
     * Create a multi-entry encrypted ZIP output stream.
     * Caller must wipe the password array only after the stream is fully closed.
     */
    fun createEncryptedZipOutputStream(
        outputStream: OutputStream,
        password: CharArray
    ): ZipOutputStream {
        if (password.isEmpty()) {
            throw IllegalArgumentException("Password cannot be empty")
        }
        return ZipOutputStream(outputStream, password, StandardCharsets.UTF_8)
    }

    /**
     * Start a new encrypted entry in an encrypted ZIP output stream.
     * All entries use AES-256 and Deflate compression.
     */
    fun putEncryptedEntry(zos: ZipOutputStream, entryName: String) {
        val params = ZipParameters().apply {
            fileNameInZip = entryName
            isEncryptFiles = true
            encryptionMethod = EncryptionMethod.AES
            aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
            compressionMethod = CompressionMethod.DEFLATE
        }
        zos.putNextEntry(params)
    }

    /**
     * Open a decrypting ZIP input stream.
     * Throws IllegalArgumentException if password is non-null and empty; null reads unencrypted.
     * Caller must wipe the password array only after the stream is fully closed.
     */
    fun openZipInputStream(
        inputStream: InputStream,
        password: CharArray?
    ): ZipInputStream {
        if (password != null && password.isEmpty()) {
            throw IllegalArgumentException("Password cannot be empty")
        }
        return if (password == null) {
            ZipInputStream(inputStream, StandardCharsets.UTF_8)
        } else {
            ZipInputStream(inputStream, password, StandardCharsets.UTF_8)
        }
    }

    /**
     * Helper for callers to wipe password array with '\u0000' after `block` completes.
     * Functions in this utility never wipe the caller's password array internally.
     */
    /**
     * Stream entries in a ZIP archive.
     * Adds no extra stream wrappers on either plain or encrypted paths.
     * Return true from `action` to continue, or false to stop early.
     */
    inline fun forEachZipEntry(
        inputStream: InputStream,
        password: CharArray?,
        crossinline action: (entryName: String, isDirectory: Boolean, entryStream: InputStream) -> Boolean
    ) {
        if (password == null) {
            java.util.zip.ZipInputStream(inputStream).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val continueNext = action(entry.name, entry.isDirectory, zis)
                    if (!continueNext) break
                    entry = zis.nextEntry
                }
            }
        } else {
            openZipInputStream(inputStream, password).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val continueNext = action(entry.fileName, entry.isDirectory, zis)
                    if (!continueNext) break
                    entry = zis.nextEntry
                }
            }
        }
    }

    inline fun <T> wipeAfter(password: CharArray, block: (CharArray) -> T): T {
        try {
            return block(password)
        } finally {
            Arrays.fill(password, '\u0000')
        }
    }

    internal class NonClosingOutputStream(out: OutputStream) : FilterOutputStream(out) {
        override fun write(b: ByteArray, off: Int, len: Int) {
            out.write(b, off, len)
        }

        override fun write(b: ByteArray) {
            out.write(b, 0, b.size)
        }

        override fun close() {
            // Block inner close() so inner code cannot prematurely close the outer stream; flush and let caller close
            flush()
        }
    }
}
