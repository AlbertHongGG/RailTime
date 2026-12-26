package com.railtime.app.core.designsystem.navigation

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import java.util.UUID

sealed interface AppRoute : Parcelable {
    val isSwipeBackEnabled: Boolean
        get() = true

    @Parcelize
    data object Search : AppRoute {
        override val isSwipeBackEnabled: Boolean get() = false
    }

    @Parcelize
    data class TimetableResult(
        val operatorCode: String,
        val originStationId: String,
        val destinationStationId: String,
        val serviceDateIso: String,
        val startTimeIso: String? = null,
        val highlightTrainNumber: String? = null
    ) : AppRoute

    @Parcelize
    data object Settings : AppRoute

    @Parcelize
    data object TdxConfig : AppRoute

    @Parcelize
    data object SystemLogs : AppRoute

    @Parcelize
    data object ApiLogs : AppRoute

    @Parcelize
    data class ApiLogDetail(val logId: String) : AppRoute
}

@Parcelize
data class NavEntry(
    val route: AppRoute,
    val id: String = UUID.randomUUID().toString()
) : Parcelable
