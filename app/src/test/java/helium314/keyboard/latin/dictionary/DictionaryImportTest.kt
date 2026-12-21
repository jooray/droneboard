// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictionary

import helium314.keyboard.latin.common.FileUtils
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** An imported dictionary file is checked before native code reads it (issue #3). */
class DictionaryImportTest {
    private val dir = File(System.getProperty("java.io.tmpdir"), "dictionary-import-test-${System.nanoTime()}").apply { mkdirs() }

    @AfterTest fun cleanUp() { dir.deleteRecursively() }

    private fun file(bytes: ByteArray) = File(dir, "d${System.nanoTime()}.dict").apply { writeBytes(bytes) }

    private fun header(magic: Int = 0x9BC13AFE.toInt(), version: Int = 202, headerSize: Int = 16, total: Int = 64): ByteArray =
        ByteBuffer.allocate(total).putInt(magic).putShort(version.toShort()).putShort(0).putInt(headerSize).array()

    @Test fun bundledDictionariesPass() {
        val dicts = File("src/main/assets/dicts").listFiles { f -> f.name.endsWith(".dict") }.orEmpty()
        assertTrue(dicts.isNotEmpty(), "no bundled dictionaries found from ${File(".").absolutePath}")
        dicts.forEach { assertTrue(DictionaryImport.isBinaryDictionary(it), it.name) }
    }

    @Test fun wellFormedHeaderPasses() {
        assertTrue(DictionaryImport.isBinaryDictionary(file(header())))
    }

    @Test fun malformedFilesAreRejected() {
        assertFalse(DictionaryImport.isBinaryDictionary(file(ByteArray(0))), "empty")
        assertFalse(DictionaryImport.isBinaryDictionary(file(header().copyOf(10))), "truncated header")
        assertFalse(DictionaryImport.isBinaryDictionary(file(header(magic = 0x504B0304))), "zip, not a dictionary")
        assertFalse(DictionaryImport.isBinaryDictionary(file("DKPD".toByteArray() + ByteArray(60))), "swipe dictionary")
        assertFalse(DictionaryImport.isBinaryDictionary(file(header(version = 2))), "version 2")
        assertFalse(DictionaryImport.isBinaryDictionary(file(header(version = 403))), "version 403 is a directory format")
        assertFalse(DictionaryImport.isBinaryDictionary(file(header(headerSize = 64))), "header as large as the file")
        assertFalse(DictionaryImport.isBinaryDictionary(file(header(headerSize = -1))), "header size past the file")
        assertFalse(DictionaryImport.isBinaryDictionary(file(header(headerSize = 4))), "header size too small")
        assertFalse(DictionaryImport.isBinaryDictionary(File(dir, "missing.dict")), "missing file")
    }

    @Test fun copyStopsAtTheLimit() {
        val out = File(dir, "copy")
        FileUtils.copyStreamToNewFile(ByteArrayInputStream(ByteArray(1000)), out, 1000)
        assertTrue(out.length() == 1000L)
        assertFailsWith<IOException> { FileUtils.copyStreamToNewFile(ByteArrayInputStream(ByteArray(1001)), out, 1000) }
        assertFalse(out.exists(), "a too large copy leaves no file")
    }
}
