package com.railtime.app.domain.model.log

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * 所有支援長按拖曳垃圾桶刪除之日誌項目統一契約。
 */
interface DeletableLog {
    val id: String
}

@Serializable
enum class SystemLogLevel {
    INFO,
    SUCCESS,
    WARNING,
    ERROR;

    companion object {
        fun fromName(raw: String): SystemLogLevel =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: INFO
    }
}

@Serializable
enum class SystemLogSource(val label: String) {
    TOAST("通知"),
    TIMETABLE("時刻表"),
    WIDGET("小工具"),
    NETWORK("網路"),
    SYSTEM("系統");

    companion object {
        fun fromName(raw: String): SystemLogSource =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SYSTEM
    }
}

@Serializable
data class SystemLogRecord(
    val timestamp: String,
    val level: String,
    val source: String,
    val message: String
)

data class SystemLogEntry(
    override val id: String,
    val level: SystemLogLevel,
    val source: SystemLogSource,
    val message: String,
    val displayTime: String,
    val timestampMillis: Long
) : DeletableLog

/**
 * 決定論固定 API 日誌分類（涵蓋高鐵、台鐵與 TDX 認證）。
 */
@Serializable
enum class ApiLogCategory(
    val tabName: String,
    val emptyTitle: String,
    val emptyDescription: String
) {
    ALL("全部", "尚無 API 日誌", "發起查詢後將自動紀錄請求與回應"),
    THSR("高鐵", "尚無高鐵日誌", "查詢高鐵時刻表後將顯示於此"),
    TRA("台鐵", "尚無台鐵日誌", "查詢台鐵時刻表後將顯示於此"),
    TDX_AUTH("認證", "尚無認證日誌", "TDX 憑證驗證紀錄將顯示於此"),
    OTHER("其他", "尚無其他日誌", "其他網路請求紀錄將顯示於此");

    companion object {
        fun fromName(raw: String?): ApiLogCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OTHER
    }
}

/**
 * 結構化 API 網路互動紀錄。
 * 輕量摘要欄位刻意置於頂部，讓列表掃描僅需讀取開頭 2KB 檔頭。
 */
@Serializable
data class ApiLogRecord(
    val category: String,
    val title: String,
    val timestamp: String,
    val method: String,
    val url: String,
    val status: Int,
    val durationMs: Long,
    val isSuccess: Boolean,
    val error: String? = null,
    val request: JsonElement? = null,
    val response: JsonElement? = null
)

data class ApiLogSummary(
    override val id: String,
    val category: ApiLogCategory,
    val title: String,
    val method: String,
    val url: String,
    val status: Int,
    val durationMs: Long,
    val isSuccess: Boolean,
    val displayTime: String,
    val timestampMillis: Long
) : DeletableLog

interface RailLogger {
    fun log(level: SystemLogLevel, source: SystemLogSource, message: String)
    fun info(source: SystemLogSource, message: String) = log(SystemLogLevel.INFO, source, message)
    fun success(source: SystemLogSource, message: String) = log(SystemLogLevel.SUCCESS, source, message)
    fun warning(source: SystemLogSource, message: String) = log(SystemLogLevel.WARNING, source, message)
    fun error(source: SystemLogSource, message: String) = log(SystemLogLevel.ERROR, source, message)
}

interface ApiLogger {
    fun logInteraction(record: ApiLogRecord)
}
