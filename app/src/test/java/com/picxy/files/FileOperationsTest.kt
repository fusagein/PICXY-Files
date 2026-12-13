package com.picxy.files

import com.picxy.files.util.FileCategory
import com.picxy.files.util.FileOperations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class FileOperationsTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun zipAndUnzip_roundTripsFilesCleanly() {
        val srcDir = tempFolder.newFolder("src")
        val f1 = File(srcDir, "hello.txt").apply { writeText("PICXY Files native test") }
        val sub = File(srcDir, "nested").apply { mkdirs() }
        File(sub, "data.json").apply { writeText("{\"ok\":true}") }

        val zip = File(tempFolder.root, "bundle.zip")
        assertTrue(FileOperations.zipFiles(listOf(f1, sub), zip))
        assertTrue(zip.exists() && zip.length() > 0L)

        val outDir = File(tempFolder.root, "extracted")
        assertTrue(FileOperations.unzipFile(zip, outDir))
        assertEquals("PICXY Files native test", File(outDir, "hello.txt").readText())
        assertEquals("{\"ok\":true}", File(outDir, "nested/data.json").readText())
    }

    @Test
    fun unzip_blocksZipSlipTraversal() {
        val evilZip = File(tempFolder.root, "evil.zip")
        ZipOutputStream(FileOutputStream(evilZip)).use { zos ->
            zos.putNextEntry(ZipEntry("../../escaped.txt"))
            zos.write("malicious".toByteArray())
            zos.closeEntry()
        }
        val dest = File(tempFolder.root, "safe_out")
        assertFalse(FileOperations.unzipFile(evilZip, dest))
    }

    @Test
    fun sha256_computesExactDigest() {
        val f = tempFolder.newFile("sample.txt")
        f.writeText("abc")
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            FileOperations.computeSha256(f)
        )
    }

    @Test
    fun classifyAndConflictNaming_workProperly() {
        assertEquals(FileCategory.IMAGES, FileOperations.classifyExtension("PNG"))
        assertEquals(FileCategory.ARCHIVES, FileOperations.classifyExtension("zip"))
        assertEquals(FileCategory.APKS, FileOperations.classifyExtension("apk"))

        val dir = tempFolder.newFolder("conflicts")
        File(dir, "doc.txt").writeText("1")
        val next = FileOperations.resolveNonConflictingFile(dir, "doc.txt")
        assertEquals("doc (1).txt", next.name)
    }
}
