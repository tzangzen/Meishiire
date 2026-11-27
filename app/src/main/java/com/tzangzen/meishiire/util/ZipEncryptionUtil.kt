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
 * 纯 Kotlin 加密 ZIP 工具类。
 * 遵循红线要求：
 * 1. 内部绝不擦除调用方传入的 CharArray；
 * 2. 密码参数只使用 CharArray，绝不转为 String，绝不打印到日志或异常信息中；
 * 3. 调用方须在所有相关的流彻底关闭之后，方可擦除传入的密码数组。
 */
object ZipEncryptionUtil {

    private val ZIP_MAGIC = byteArrayOf(0x50.toByte(), 0x4B.toByte(), 0x03.toByte(), 0x04.toByte())

    /**
     * 探测输入流类型。
     * 循环读满前 4 字节，不足 4 字节返回 PLAIN。若非 PK\x03\x04 返回 PLAIN。
     * 若包含魔数，使用 SequenceInputStream 将 4 字节魔数接回流头部，通过 HeaderReader 读取首个条目的 LocalFileHeader。
     *
     * 使用 HeaderReader 的原因：
     * 仅纯粹解析条目头部元数据以判定 isEncrypted，避免无密码时 ZipInputStream 抛出
     * "empty or null password provided for AES decryption" 异常。
     *
     * 注意事项：
     * 1. HeaderReader 属于 zip4j 内部解析实现而非文档化的主 API，当前版本固定在 2.11.6，后续升级版本时须重新核对内部行为与兼容性；
     * 2. 本函数不关闭传入的流，由调用方负责关闭；
     * 3. 本函数会消费流中前置字节，调用方在探测完成后必须重新打开流。
     * 若文件截断或无法读取条目（如仅有 4 字节魔数），容错返回 ZIP_PLAIN，不抛异常。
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
     * 密码预检（零落盘、零写库）。
     * 读取首个条目全部内容直至 EOF 并丢弃。
     * 若密码为空数组抛出 IllegalArgumentException。
     * 调用方须在操作完成且流彻底关闭后自行擦除密码数组。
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
                    // 读取丢弃，不落盘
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
     * 单条目加密 ZIP 写入（专用于 CSV 导出）。
     * 正常结束时会关闭 ZipOutputStream 并连带关闭底层 outputStream。
     * 若 writerAction 抛出异常，直接关闭底层 outputStream 而不 close ZipOutputStream（避免产生截断但外观合法的 ZIP），再重新抛出异常。
     * 若发生异常中断，调用方须负责删除不完整的输出文件。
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
     * 创建多条目加密 ZIP 输出流。
     * 调用方须在流完全关闭之后才可擦除传入的 password 数组。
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
     * 在加密 ZIP 输出流中开启一个新加密条目。
     * 所有条目配置 AES-256 与 Deflate 压缩。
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
     * 打开解密 ZIP 输入流。
     * 若 password 非空但长度为 0 抛出 IllegalArgumentException；null 表示未加密读取。
     * 调用方须在流完全关闭之后才可擦除传入的 password 数组。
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
     * 供调用方使用的密码擦除辅助函数，在 block 执行完毕后用 '\u0000' 填充密码数组。
     * 工具内部所有函数不会主动擦除传入的 password 数组。
     */
    /**
     * 流式遍历 ZIP 条目抽象函数。
     * 未加密路径与加密路径内部均不增加流包装，由调用方传入的流决定。
     * action 回调返回 true 表示继续遍历下一个条目，返回 false 表示提前中断遍历。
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
            // 阻断内层关闭信号，防止内层操作提前连带关闭底层外层流；刷新缓冲区后由外层统一关闭
            flush()
        }
    }
}
