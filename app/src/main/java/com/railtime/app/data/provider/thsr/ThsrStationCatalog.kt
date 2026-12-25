package com.railtime.app.data.provider.thsr

import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.StationId

/**
 * 台灣高鐵全線 12 座車站靜態規格表（北至南排序 01 ~ 12）。
 * 官方 API 站點代碼已透過 highrailed.json 與官方網頁表單驗證。
 */
object ThsrStationCatalog {
    val stations: List<Station> = listOf(
        station("NanGang", "01", "南港", "Nangang", 1, transferHubId = "HUB_NANGANG"),
        station("TaiPei", "02", "台北", "Taipei", 2, transferHubId = "HUB_TAIPEI"),
        station("BanQiao", "03", "板橋", "Banqiao", 3, transferHubId = "HUB_BANQIAO"),
        station("TaoYuan", "04", "桃園", "Taoyuan", 4),
        station("XinZhu", "05", "新竹", "Hsinchu", 5, transferHubId = "HUB_HSINCHU_LIUJIA"),
        station("MiaoLi", "06", "苗栗", "Miaoli", 6, transferHubId = "HUB_MIAOLI_FENGFU"),
        station("TaiZhong", "07", "台中", "Taichung", 7, transferHubId = "HUB_TAICHUNG_XINWURI"),
        station("ZhangHua", "08", "彰化", "Changhua", 8),
        station("YunLin", "09", "雲林", "Yunlin", 9),
        station("JiaYi", "10", "嘉義", "Chiayi", 10),
        station("TaiNan", "11", "台南", "Tainan", 11, transferHubId = "HUB_TAINAN_SHALUN"),
        station("ZuoYing", "12", "左營", "Zuoying", 12, transferHubId = "HUB_ZUOYING")
    )

    private val byStationNo: Map<String, Station> = stations.associateBy { it.stationNo }
    private val byCode: Map<String, Station> = stations.associateBy { it.code }
    private val byNameZh: Map<String, Station> = stations.associateBy { it.nameZh }

    val defaultOrigin: Station = byCode.getValue("TaiPei")
    val defaultDestination: Station = byCode.getValue("TaiNan")

    fun findByNo(stationNo: String): Station? = byStationNo[stationNo.padStart(2, '0')]
    fun findByCode(code: String): Station? = byCode[code]
    fun findByNameZh(nameZh: String): Station? = byNameZh[nameZh]

    private fun station(
        code: String,
        stationNo: String,
        nameZh: String,
        nameEn: String,
        sortOrder: Int,
        transferHubId: String? = null
    ) = Station(
        id = StationId.of(RailOperator.THSR, code),
        operator = RailOperator.THSR,
        code = code,
        stationNo = stationNo,
        nameZh = nameZh,
        nameEn = nameEn,
        sortOrder = sortOrder,
        transferHubId = transferHubId
    )
}
