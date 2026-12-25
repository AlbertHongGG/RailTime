package com.railtime.app.widget

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class WidgetTrainItem(
    val trainNumber: String,
    val departureIso: String,
    val arrivalIso: String,
    val durationMinutes: Long,
    val nonReservedCar: String = "",
    val arrivesNextDay: Boolean = false
)

@Serializable
data class WidgetScheduleCache(
    val appWidgetId: Int,
    val operatorCode: String,
    val originStationId: String,
    val destinationStationId: String,
    val serviceDateIso: String,
    val trains: List<WidgetTrainItem>
) {
    fun matchesRoute(
        operatorCode: String,
        originStationId: String,
        destinationStationId: String
    ): Boolean =
        this.operatorCode == operatorCode &&
            this.originStationId == originStationId &&
            this.destinationStationId == destinationStationId
}

/**
 * 桌面小工具專用輕量單日班表儲存層（每組小工具一份 ~3–5KB JSON 檔）：
 * - 免動 Room DB、無需 Migration。
 * - 採暫存檔原子取代（temp -> rename），防止半寫損壞。
 * - 刪除小工具即同步刪除對應檔案，零殘留。
 */
class WidgetScheduleStore(
    private val directory: File
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    init {
        if (!directory.exists()) directory.mkdirs()
    }

    @Synchronized
    fun write(cache: WidgetScheduleCache) {
        if (!directory.exists()) directory.mkdirs()
        val target = fileFor(cache.appWidgetId)
        val tmp = File(directory, "${target.name}.tmp")
        tmp.writeText(json.encodeToString(cache), Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(tmp.readText(Charsets.UTF_8), Charsets.UTF_8)
            tmp.delete()
        }
    }

    fun read(appWidgetId: Int): WidgetScheduleCache? {
        val file = fileFor(appWidgetId)
        if (!file.exists()) return null
        return runCatching {
            json.decodeFromString<WidgetScheduleCache>(file.readText(Charsets.UTF_8))
        }.getOrNull()
    }

    @Synchronized
    fun delete(appWidgetId: Int) {
        val file = fileFor(appWidgetId)
        if (file.exists()) file.delete()
    }

    @Synchronized
    fun deleteNotIn(activeIds: Set<Int>) {
        val keepNames = activeIds.map { "widget_$it.json" }.toSet()
        directory.listFiles()?.forEach { file ->
            if (file.isFile && file.name !in keepNames) {
                runCatching { file.delete() }
            }
        }
    }

    private fun fileFor(appWidgetId: Int): File = File(directory, "widget_$appWidgetId.json")
}
