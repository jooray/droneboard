// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictionary

import java.io.File
import java.io.RandomAccessFile

/**
 * Droneboard: checks on a dictionary file a user imports, done before native code reads it. The
 * native reader then checks the whole structure of the file (Ver2DictValidator).
 */
object DictionaryImport {
    /** Larger than any dictionary from aosp-dictionaries (the largest are about 20 MB). */
    const val MAX_FILE_SIZE = 64L * 1024 * 1024

    private const val MAGIC = 0x9BC13AFE.toInt()
    private const val VERSION_202 = 202 // the only single-file format the native reader opens
    private const val HEADER_FIXED_SIZE = 12 // magic, version, flags, header size

    /** Whether [file] starts like a binary dictionary that the native reader accepts. */
    fun isBinaryDictionary(file: File): Boolean {
        val length = file.length()
        if (!file.isFile || length <= HEADER_FIXED_SIZE || length > MAX_FILE_SIZE) return false
        return try {
            RandomAccessFile(file, "r").use { f ->
                val magic = f.readInt()
                val version = f.readUnsignedShort()
                f.readUnsignedShort() // flags
                val headerSize = f.readInt().toLong() and 0xFFFFFFFFL
                magic == MAGIC && version == VERSION_202 && headerSize >= HEADER_FIXED_SIZE && headerSize < length
            }
        } catch (_: Exception) {
            false
        }
    }
}
