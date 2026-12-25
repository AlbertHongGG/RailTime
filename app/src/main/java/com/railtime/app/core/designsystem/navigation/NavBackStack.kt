package com.railtime.app.core.designsystem.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

interface CupertinoNavigator {
    fun push(route: AppRoute)
    fun pop()
    fun replace(route: AppRoute)
}

val LocalCupertinoNavigator = staticCompositionLocalOf<CupertinoNavigator> {
    error("No CupertinoNavigator provided in composition tree")
}

@Stable
class NavBackStack(initialEntries: List<NavEntry>) {
    init {
        require(initialEntries.isNotEmpty()) { "NavBackStack must contain at least one root entry." }
    }

    var entries: List<NavEntry> by mutableStateOf(initialEntries)
        private set

    val topEntry: NavEntry
        get() = entries.last()

    val canPop: Boolean
        get() = entries.size > 1

    fun visibleEntries(windowSize: Int = 2): List<NavEntry> {
        require(windowSize > 0) { "windowSize must be positive." }
        return entries.takeLast(windowSize)
    }

    fun push(route: AppRoute): NavEntry {
        // Prevent duplicate consecutive pushes of identical route
        if (topEntry.route == route) return topEntry
        val newEntry = NavEntry(route = route)
        entries = entries + newEntry
        return newEntry
    }

    fun pop(): NavEntry? {
        if (entries.size <= 1) return null
        val popped = entries.last()
        entries = entries.dropLast(1)
        return popped
    }

    fun replace(route: AppRoute): NavEntry? {
        val replaced = entries.lastOrNull()
        val newEntry = NavEntry(route = route)
        entries = if (entries.size > 1) {
            entries.dropLast(1) + newEntry
        } else {
            listOf(newEntry)
        }
        return replaced
    }

    companion object {
        fun saver(): Saver<NavBackStack, ArrayList<NavEntry>> = Saver(
            save = { stack -> ArrayList(stack.entries) },
            restore = { saved ->
                NavBackStack(saved.ifEmpty { listOf(NavEntry(route = AppRoute.Timetable)) })
            }
        )
    }
}

@Composable
fun rememberNavBackStack(initialRoute: AppRoute = AppRoute.Timetable): NavBackStack {
    val stackSaver = remember { NavBackStack.saver() }
    return rememberSaveable(saver = stackSaver) {
        NavBackStack(listOf(NavEntry(route = initialRoute)))
    }
}
