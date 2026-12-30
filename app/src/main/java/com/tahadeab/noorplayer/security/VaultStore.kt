package com.tahadeab.noorplayer.security

import android.content.Context
import java.io.DataOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.security.SecureRandom

data class VaultWriteResult(val sizeBytes: Long, val sha256: String)

/**
 * Chunked authenticated-encryption file format:
 *   header: "NVLT1" + int chunkSize
 *   record: int recordLength (12 + ciphertextLength), 12-byte IV, ciphertext+tag
 * Each chunk has a fixed plaintext size (except the last), which allows direct random access
 * to any chunk for streaming playback and export without writing plaintext temp files.
 */
class VaultStore(private val context: Context) {
    private val dir: File get() = File(context.filesDir, "vault").apply { mkdirs() }

    fun fileFor(id: String): File = File(dir, "$id.nvault")
    fun exists(id: String): Boolean = fileFor(id).isFile
    fun sizeOf(id: String): Long = fileFor(id).length()
    fun originalPlainSize(id: String): Long = incrementalSize(fileFor(id))
    fun delete(id: String) { fileFor(id).delete() }

    fun encryptFrom(input: InputStream, id: String): VaultWriteResult {
        val tmp = File(dir, "$id.tmp")
        val target = fileFor(id)
        val digest = MessageDigest.getInstance("SHA-256")
        var total = 0L
        val buffer = ByteArray(CHUNK_SIZE)
        DataOutputStream(tmp.outputStream().buffered()).use { out ->
            out.write(MAGIC)
            out.writeInt(CHUNK_SIZE)
            while (true) {
                var filled = 0
                while (filled < CHUNK_SIZE) {
                    val read = input.read(buffer, filled, CHUNK_SIZE - filled)
                    if (read == -1) break
                    filled += read
                }
                if (filled == 0) break
                digest.update(buffer, 0, filled)
                val blob = VaultCrypto.encryptChunk(buffer, 0, filled)
                out.writeInt(blob.size)
                out.write(blob)
                total += filled
                if (filled < CHUNK_SIZE) break
            }
        }
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
        return VaultWriteResult(total, digest.digest().toHex())
    }

    fun decryptTo(id: String, out: OutputStream) {
        val file = fileFor(id)
        RandomAccessFile(file, "r").use { raf ->
            val (chunkSize, headerLen) = readHeader(raf)
            val recordSize = 4 + 12 + chunkSize + 16
            val count = chunkCount(file.length(), headerLen, chunkSize)
            val digest = MessageDigest.getInstance("SHA-256")
            for (i in 0 until count) {
                val plain = readChunkAt(raf, headerLen, chunkSize, recordSize, i, digest)
                out.write(plain)
            }
        }
    }

    fun verify(id: String, expectedSize: Long, expectedSha: String): Boolean = runCatching {
        val file = fileFor(id)
        if (!file.isFile) return false
        RandomAccessFile(file, "r").use { raf ->
            val (chunkSize, headerLen) = readHeader(raf)
            val recordSize = 4 + 12 + chunkSize + 16
            val count = chunkCount(file.length(), headerLen, chunkSize)
            val digest = MessageDigest.getInstance("SHA-256")
            var total = 0L
            for (i in 0 until count) {
                val plain = readChunkAt(raf, headerLen, chunkSize, recordSize, i, digest)
                total += plain.size
            }
            total == expectedSize && (expectedSha.isBlank() || digest.digest().toHex() == expectedSha)
        }
    }.getOrDefault(false)

    /** Reads decrypted bytes starting at [offset] into [out], returns bytes written or -1 at EOF. */
    fun readAt(id: String, offset: Long, out: ByteArray): Int {
        val file = fileFor(id)
        if (!file.isFile) return -1
        RandomAccessFile(file, "r").use { raf ->
            val (chunkSize, headerLen) = readHeader(raf)
            val recordSize = 4 + 12 + chunkSize + 16
            val count = chunkCount(file.length(), headerLen, chunkSize)
            if (count == 0) return -1
            val dataSize = dataLength(raf)
            if (offset >= dataSize) return -1
            var pos = offset
            var written = 0
            val digest = MessageDigest.getInstance("SHA-256")
            while (written < out.size && pos < dataSize) {
                val chunkIndex = (pos / chunkSize).toInt()
                if (chunkIndex >= count) break
                val inChunk = (pos % chunkSize).toInt()
                val plain = readChunkAt(raf, headerLen, chunkSize, recordSize, chunkIndex, digest)
                val available = (plain.size - inChunk).coerceAtLeast(0)
                if (available == 0) break
                val take = minOf(available, out.size - written)
                System.arraycopy(plain, inChunk, out, written, take)
                written += take
                pos += take
            }
            return if (written == 0) -1 else written
        }
    }

    fun newId(): String {
        val bytes = ByteArray(8)
        SecureRandom().nextBytes(bytes)
        return "v" + System.currentTimeMillis().toString(36) + bytes.toHex()
    }

    private fun dataLength(raf: RandomAccessFile): Long {
        val saved = raf.filePointer
        raf.seek(0); raf.readFully(ByteArray(MAGIC.size))
        val chunkSize = raf.readInt()
        raf.seek(saved)
        val recordSize = 4 + 12 + chunkSize + 16
        val count = chunkCount(raf.length(), HEADER_LEN, chunkSize)
        val fullChunks = (count - 1).coerceAtLeast(0)
        val tailStart = HEADER_LEN + fullChunks.toLong() * recordSize
        raf.seek(tailStart)
        val tailLen = raf.readInt() - 12
        raf.seek(saved)
        return fullChunks.toLong() * chunkSize + (tailLen - 16).coerceAtLeast(0)
    }

    private fun incrementalSize(file: File): Long = runCatching {
        RandomAccessFile(file, "r").use { raf ->
            val (chunkSize, headerLen) = readHeader(raf)
            val recordSize = 4 + 12 + chunkSize + 16
            val count = chunkCount(raf.length(), headerLen, chunkSize)
            if (count == 0) 0L else (count - 1).toLong() * chunkSize + lastPlainSize(raf, headerLen, recordSize, count - 1)
        }
    }.getOrDefault(0L)

    private fun lastPlainSize(raf: RandomAccessFile, headerLen: Int, recordSize: Int, lastIndex: Int): Long {
        raf.seek(headerLen + lastIndex.toLong() * recordSize)
        val len = raf.readInt()
        return (len - 12 - 16).coerceAtLeast(0).toLong()
    }

    private fun readHeader(raf: RandomAccessFile): Pair<Int, Int> {
        val magic = ByteArray(MAGIC.size)
        raf.seek(0); raf.readFully(magic)
        require(magic.contentEquals(MAGIC)) { "Not a Noor vault file" }
        val chunkSize = raf.readInt()
        require(chunkSize in 1024..(4 * 1024 * 1024)) { "Invalid vault chunk size" }
        return chunkSize to HEADER_LEN
    }

    private fun chunkCount(fileLength: Long, headerLen: Int, chunkSize: Int): Int {
        val recordSize = 4 + 12 + chunkSize + 16
        if (fileLength <= headerLen) return 0
        return (((fileLength - headerLen) + recordSize - 1) / recordSize).toInt()
    }

    private fun readChunkAt(
        raf: RandomAccessFile,
        headerLen: Int,
        chunkSize: Int,
        recordSize: Int,
        index: Int,
        digest: MessageDigest
    ): ByteArray {
        raf.seek(headerLen + index.toLong() * recordSize)
        val len = raf.readInt()
        require(len in 12..(chunkSize + 12 + 16)) { "Corrupt vault record" }
        val blob = ByteArray(len)
        raf.readFully(blob)
        val plain = VaultCrypto.decryptChunk(blob, 0, len)
        digest.update(plain)
        return plain
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    companion object {
        private val MAGIC = byteArrayOf('N'.code.toByte(), 'V'.code.toByte(), 'L'.code.toByte(), 'T'.code.toByte(), '1'.code.toByte())
        private const val HEADER_LEN = 9
        const val CHUNK_SIZE = 64 * 1024
    }
}
