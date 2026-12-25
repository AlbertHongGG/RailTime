package com.railtime.app.core.designsystem.navigation

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import java.util.UUID

sealed interface AppRoute : Parcelable {
    val isSwipeBackEnabled: Boolean
        get() = true

    @Parcelize
    data object Timetable : AppRoute {
        override val isSwipeBackEnabled: Boolean get() = false
    }

    @Parcelize
    data object WidgetManager : AppRoute

    @Parcelize
    data object Settings : AppRoute

    @Parcelize
    data object ApiLogs : AppRoute
}

@Parcelize
data class NavEntry(
    val route: AppRoute,
    val id: String = UUID.randomUUID().toString()
) : Parcelable
