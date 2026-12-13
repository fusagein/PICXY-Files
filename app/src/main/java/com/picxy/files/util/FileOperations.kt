package com.picxy.files.util

import android.os.StatFs
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

enum class FileCategory(val label: String) {
    IMAGES("Images"),
    VIDEOS("Videos"),
    AUDIO("Audio"),
    DOCUMENTS("Documents"),
    ARCHIVES("Archives"),
    APKS("APKs")
}

data class StorageStats(
    val totalBytes: Long,
    val freeBytes: Long,
    val usedBytes: Long
) {
    val usedFraction: Float
        get() = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

object FileOperations {

    private val imageExts = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif")
    private val videoExts = setOf("mp4", "mkv", "mov", "avi", "webm", "3gp", "m4v")
    private val audioExts = setOf("mp3", "m4a", "wav", "flac", "ogg", "aac", "opus")
    private val docExts = setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv", "json", "xml", "log")
    private val archiveExts = setOf("zip", "rar", "7z", "tar", "gz", "bz2")
    private val textViewerExts = setOf("txt", "md", "json", "xml", "kt", "java", "py", "js", "ts", "html", "css", "yml", "yaml", "toml", "ini", "cfg", "conf", "log", "csv", "sh", "gradle", "properties")

    fun classifyExtension(ext: String): FileCategory? {
        val e = ext.lowercase(Locale.US)
        return when {
            e in imageExts -> FileCategory.IMAGES
            e in videoExts -> FileCategory.VIDEOS
            e in audioExts -> FileCategory.AUDIO
            e in docExts -> FileCategory.DOCUMENTS
            e in archiveExts -> FileCategory.ARCHIVES
            e == "apk" -> FileCategory.APKS
            else -> null
        }
    }

    fun isImage(file: File): Boolean = file.extension.lowercase(Locale.US) in imageExts
    fun isTextViewable(file: File): Boolean = file.extension.lowercase(Locale.US) in textViewerExts
    fun isZip(file: File): Boolean = file.extension.lowercase(Locale.US) == "zip"

    fun guessMimeType(file: File): String {
        return when (file.extension.lowercase(Locale.US)) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "wav" -> "audio/wav"
            "flac" -> "audio/flac"
            "pdf" -> "application/pdf"
            "zip" -> "application/zip"
            "apk" -> "application/vnd.android.package-archive"
            "txt", "md", "log", "csv", "kt", "java", "py", "json", "xml" -> "text/plain"
            else -> "*/*"
        }
    }

    fun formatSize(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        if (safe < 1024L) return "$safe B"
        val kb = safe / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.2f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun formatDate(ms: Long): String {
        return SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.US).format(Date(ms))
    }

    fun getStorageStats(root: File): StorageStats {
        return try {
            val stat = StatFs(root.absolutePath)
            val total = stat.totalBytes
            val free = stat.availableBytes
            StorageStats(totalBytes = total, freeBytes = free, usedBytes = (total - free).coerceAtLeast(0L))
        } catch (_: Exception) {
            StorageStats(0L, 0L, 0L)
        }
    }

    fun resolveNonConflictingFile(destDir: File, desiredName: String): File {
        var candidate = File(destDir, desiredName)
        if (!candidate.exists()) return candidate
        val dot = desiredName.lastIndexOf('.')
        val base = if (dot > 0) desiredName.substring(0, dot) else desiredName
        val ext = if (dot > 0) desiredName.substring(dot) else ""
        var counter = 1
        while (candidate.exists()) {
            candidate = File(destDir, "$base ($counter)$ext")
            counter++
        }
        return candidate
    }

    fun copyRecursive(src: File, destDir: File): Boolean {
        val target = resolveNonConflictingFile(destDir, src.name)
        return try {
            if (src.isDirectory) {
                if (target.canonicalPath.startsWith(src.canonicalPath + File.separator)) return false
                target.mkdirs()
                src.listFiles()?.forEach { child ->
                    copyRecursive(child, target)
                }
                true
            } else {
                src.copyTo(target, overwrite = false)
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    fun moveRecursive(src: File, destDir: File): Boolean {
        val target = resolveNonConflictingFile(destDir, src.name)
        if (src.renameTo(target)) return true
        return if (copyRecursive(src, destDir)) {
            src.deleteRecursively()
        } else {
            false
        }
    }

    fun zipFiles(sources: List<File>, destZip: File): Boolean {
        return try {
            ZipOutputStream(BufferedOutputStream(FileOutputStream(destZip))).use { zos ->
                sources.forEach { src ->
                    if (src.exists()) {
                        addToZip(src, src.name, zos)
                    }
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun addToZip(file: File, entryPath: String, zos: ZipOutputStream) {
        if (file.isDirectory) {
            val children = file.listFiles() ?: emptyArray()
            if (children.isEmpty()) {
                zos.putNextEntry(ZipEntry("$entryPath/"))
                zos.closeEntry()
            } else {
                children.forEach { child ->
                    addToZip(child, "$entryPath/${child.name}", zos)
                }
            }
        } else {
            zos.putNextEntry(ZipEntry(entryPath))
            BufferedInputStream(FileInputStream(file)).use { bis ->
                bis.copyTo(zos, 8192)
            }
            zos.closeEntry()
        }
    }

    /**
     * Safely extracts a ZIP archive into destDir with strict Zip-Slip path traversal protection.
     */
    fun unzipFile(zipFile: File, destDir: File): Boolean {
        return try {
            destDir.mkdirs()
            val canonicalDest = destDir.canonicalPath + File.separator
            ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val outFile = File(destDir, entry.name)
                    if (!outFile.canonicalPath.startsWith(canonicalDest)) {
                        throw SecurityException("Blocked unsafe ZIP entry: ${entry.name}")
                    }
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        BufferedOutputStream(FileOutputStream(outFile)).use { bos ->
                            zis.copyTo(bos, 8192)
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buf = ByteArray(8192)
            var read = fis.read(buf)
            while (read > 0) {
                digest.update(buf, 0, read)
                read = fis.read(buf)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun searchRecursive(root: File, query: String, showHidden: Boolean, maxResults: Int = 200): List<File> {
        val q = query.trim().lowercase(Locale.US)
        if (q.isEmpty()) return emptyList()
        val results = ArrayList<File>()
        val queue = ArrayDeque<File>()
        queue.add(root)

        while (queue.isNotEmpty() && results.size < maxResults) {
            val dir = queue.removeFirst()
            val children = dir.listFiles() ?: continue
            for (child in children) {
                if (!showHidden && child.name.startsWith(".")) continue
                if (child.name.lowercase(Locale.US).contains(q)) {
                    results.add(child)
                    if (results.size >= maxResults) break
                }
                if (child.isDirectory && child.canRead()) {
                    queue.add(child)
                }
            }
        }
        return results
    }

    fun scanCategory(root: File, category: FileCategory, showHidden: Boolean, maxResults: Int = 300): List<File> {
        val results = ArrayList<File>()
        val queue = ArrayDeque<File>()
        queue.add(root)

        while (queue.isNotEmpty() && results.size < maxResults) {
            val dir = queue.removeFirst()
            if (dir.name == "Android" && dir.parentFile == root) continue // skip restricted Android/data
            val children = dir.listFiles() ?: continue
            for (child in children) {
                if (!showHidden && child.name.startsWith(".")) continue
                if (child.isDirectory) {
                    if (child.canRead()) queue.add(child)
                } else if (classifyExtension(child.extension) == category) {
                    results.add(child)
                    if (results.size >= maxResults) break
                }
            }
        }
        return results.sortedByDescending { it.lastModified() }
    }
}
