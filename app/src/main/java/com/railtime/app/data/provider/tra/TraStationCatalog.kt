package com.railtime.app.data.provider.tra

import android.content.Context
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.StationId
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class TraStationAssetDto(
    val id: String,
    val nameZh: String,
    val nameEn: String,
    val city: String,
    val stationClass: String,
    val sortOrder: Int
)

/**
 * 台灣鐵路 244 座車站離線字典：
 * 從 `assets/tra_stations.json` 懶載入並快取於記憶體（零網路請求、零啟動延遲），
 * 內建「臺」↔「台」正規化搜尋與縣市分組索引。
 */
class TraStationCatalog private constructor(
    val stations: List<Station>
) {
    private val byCode: Map<String, Station> = stations.associateBy { it.code }
    private val byNormalizedName: Map<String, Station> =
        stations.associateBy { normalizeQuery(it.nameZh) }

    val regions: List<String> = stations.map { it.region }.distinct()

    val defaultOrigin: Station = byCode["1000"] ?: stations.first()
    val defaultDestination: Station = byCode["4400"] ?: stations.last()

    fun findByCode(code: String): Station? = byCode[code.trim()]

    fun findById(id: StationId): Station? = byCode[id.stationCode]

    fun findByNameZh(nameZh: String): Station? = byNormalizedName[normalizeQuery(nameZh)]

    fun search(query: String): List<Station> {
        val q = normalizeQuery(query)
        if (q.isEmpty()) return stations
        return stations.filter { station ->
            normalizeQuery(station.nameZh).contains(q) ||
                station.nameEn.lowercase().contains(q) ||
                normalizeQuery(station.region).contains(q) ||
                station.code.contains(q)
        }
    }

    companion object {
        private const val ASSET_FILE = "tra_stations.json"

        fun normalizeQuery(raw: String): String =
            raw.trim().replace('臺', '台').lowercase()

        fun fromAssets(context: Context, json: Json): TraStationCatalog {
            val raw = context.assets.open(ASSET_FILE).bufferedReader(Charsets.UTF_8).use { it.readText() }
            return fromJson(raw, json)
        }

        fun fromJson(rawJson: String, json: Json): TraStationCatalog {
            val dtos = json.decodeFromString<List<TraStationAssetDto>>(rawJson)
            val stations = dtos.map { dto ->
                Station(
                    id = StationId.of(RailOperator.TRA, dto.id),
                    operator = RailOperator.TRA,
                    code = dto.id,
                    stationNo = dto.id,
                    nameZh = dto.nameZh,
                    nameEn = dto.nameEn,
                    sortOrder = dto.sortOrder,
                    region = dto.city,
                    stationClass = dto.stationClass
                )
            }
            return TraStationCatalog(stations)
        }
    }
}
