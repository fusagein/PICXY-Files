package com.picxy.files

import com.picxy.files.util.FileOperations
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class FileSecurityTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun unzip_blocksPathTraversalEntries() {
        val evil = File(tempFolder.root, "evil.zip")
        ZipOutputStream(FileOutputStream(evil)).use { zos ->
            zos.putNextEntry(ZipEntry("../../escape.txt"))
            zos.write("pwned".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("ok.txt"))
            zos.write("fine".toByteArray())
            zos.closeEntry()
        }
        val dest = tempFolder.newFolder("out")
        // must refuse the archive because one entry escapes the destination
        assertFalse(FileOperations.unzipFile(evil, dest))
        // nothing may exist outside the destination directory
        assertFalse(File(dest, "../../escape.txt").canonicalFile.exists())
    }

    @Test
    fun unzip_safeArchiveStillWorks() {
        val zip = File(tempFolder.root, "good.zip")
        ZipOutputStream(FileOutputStream(zip)).use { zos ->
            zos.putNextEntry(ZipEntry("nested/hello.txt"))
            zos.write("picxy".toByteArray())
            zos.closeEntry()
        }
        val dest = tempFolder.newFolder("clean")
        assertTrue(FileOperations.unzipFile(zip, dest))
        assertTrue(File(dest, "nested/hello.txt").exists())
    }
}
