package com.railtime.app.core.di

import android.content.Context

/**
 * 明確的依賴圖擁有者契約，取代全域靜態單例 (Application.instance) 反模式。
 */
interface AppGraphOwner {
    val appGraph: RailTimeAppGraph
}

fun Context.requireAppGraph(): RailTimeAppGraph {
    val owner = applicationContext as? AppGraphOwner
        ?: error("Application context must implement AppGraphOwner")
    return owner.appGraph
}
