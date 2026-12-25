package com.railtime.app.feature.result

import com.railtime.app.domain.model.TrainService
import java.time.LocalDateTime
import java.time.LocalTime

data class TimetableFocusResult(
    val initialScrollIndex: Int?,
    val nextUpcomingIndex: Int?
)

/**
 * 純函式時刻表定位策略（零 Compose / Android 依賴，便於單元測試）：
 * - 優先對焦 Deep Link 指定車次。
 * - 今日「不限時間」且顯示完整列表時，自動定位至當前時間的下一班未發車車次（深夜全已發車則定位至末班車）。
 * - 指定出發時間、未來日期或手動開啟「隱藏已發車」時，停留在列表頂端。
 */
object TimetableFocusPolicy {

    fun resolveFocus(
        services: List<TrainService>,
        isToday: Boolean,
        startTime: LocalTime?,
        hideDeparted: Boolean,
        referenceNow: LocalDateTime,
        highlightTrainNumber: String? = null
    ): TimetableFocusResult {
        if (services.isEmpty()) {
            return TimetableFocusResult(initialScrollIndex = null, nextUpcomingIndex = null)
        }

        val nextUpcomingIndex = if (isToday) {
            services.indexOfFirst { !it.departureDateTime.isBefore(referenceNow) }
                .takeIf { it >= 0 }
        } else {
            null
        }

        if (!highlightTrainNumber.isNullOrBlank()) {
            val highlightedIndex = services.indexOfFirst { it.trainNumber == highlightTrainNumber }
            if (highlightedIndex >= 0) {
                return TimetableFocusResult(
                    initialScrollIndex = highlightedIndex,
                    nextUpcomingIndex = nextUpcomingIndex
                )
            }
        }

        val initialScrollIndex = if (isToday && startTime == null && !hideDeparted) {
            nextUpcomingIndex ?: services.lastIndex
        } else {
            null
        }

        return TimetableFocusResult(
            initialScrollIndex = initialScrollIndex,
            nextUpcomingIndex = nextUpcomingIndex
        )
    }
}
