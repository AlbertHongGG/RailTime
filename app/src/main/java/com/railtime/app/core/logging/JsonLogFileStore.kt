package com.railtime.app.core.logging

import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.random.Random

/**
 * 共用 JSON 日誌檔案儲存引擎：
 * 統一管理寫入、檔頭 2KB 輕量預覽讀取、單筆刪除、批次刪除與上限自動輪替，
 * 避免 SystemLogManager 與 ApiLogManager 重複實作底層檔案 I/O。
 */
class JsonLogFileStore(
    val directory: File,
    private val maxFiles: Int,
    private val zoneId: ZoneId = ZoneId.of("Asia/Taipei")
) {
    private val fileTimestampFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS").withZone(zoneId)

    init {
        if (!directory.exists()) directory.mkdirs()
    }

    @Synchronized
    fun write(tag: String, content: String, instant: Instant): File {
        if (!directory.exists()) directory.mkdirs()
        val safeTag = tag.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "LOG" }
        val suffix = Random.nextInt(1000, 9999)
        val fileName = "${fileTimestampFormatter.format(instant)}_${safeTag}_$suffix.json"
        val file = File(directory, fileName)
        file.writeText(content, Charsets.UTF_8)
        trimIfNeeded()
        return file
    }

    fun listFilesNewestFirst(): List<File> {
        val files = directory.listFiles { f -> f.isFile && f.extension == "json" } ?: return emptyList()
        return files.sortedByDescending { it.name }
    }

    fun readHeaderSnippet(file: File, maxChars: Int = 2048): String = runCatching {
        file.bufferedReader(Charsets.UTF_8).use { reader ->
            val buffer = CharArray(maxChars)
            val count = reader.read(buffer)
            if (count > 0) String(buffer, 0, count) else ""
        }
    }.getOrDefault("")

    fun readFullText(fileName: String): String? {
        val file = resolveSafe(fileName) ?: return null
        return if (file.exists()) runCatching { file.readText(Charsets.UTF_8) }.getOrNull() else null
    }

    @Synchronized
    fun delete(fileName: String): Boolean {
        val file = resolveSafe(fileName) ?: return false
        return file.exists() && file.delete()
    }

    @Synchronized
    fun deleteAll(fileNames: Collection<String>) {
        fileNames.forEach { delete(it) }
    }

    @Synchronized
    fun clearAll() {
        directory.listFiles()?.forEach { file ->
            runCatching {
                if (file.isDirectory) file.deleteRecursively() else file.delete()
            }
        }
    }

    private fun trimIfNeeded() {
        val sorted = listFilesNewestFirst()
        if (sorted.size > maxFiles) {
            sorted.drop(maxFiles).forEach { runCatching { it.delete() } }
        }
    }

    /** 防止 path traversal（確保檔名只能位於 [directory] 之下） */
    private fun resolveSafe(fileName: String): File? {
        if (fileName.isBlank() || fileName.contains('/') || fileName.contains('\\') || fileName.contains("..")) {
            return null
        }
        return File(directory, fileName)
    }
}
