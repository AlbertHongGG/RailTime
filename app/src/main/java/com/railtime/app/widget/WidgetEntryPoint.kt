package com.railtime.app.widget

import com.railtime.app.core.time.ClockProvider
import com.railtime.app.domain.provider.TimetableProviderRegistry
import com.railtime.app.domain.repository.UserPreferencesRepository
import com.railtime.app.domain.repository.WidgetConfigRepository
import com.railtime.app.domain.usecase.GetUpcomingWidgetTrainsUseCase
import com.railtime.app.domain.usecase.SwapWidgetDirectionUseCase
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun widgetConfigRepository(): WidgetConfigRepository
    fun timetableProviderRegistry(): TimetableProviderRegistry
    fun getUpcomingWidgetTrainsUseCase(): GetUpcomingWidgetTrainsUseCase
    fun swapWidgetDirectionUseCase(): SwapWidgetDirectionUseCase
    fun clockProvider(): ClockProvider
    fun userPreferencesRepository(): UserPreferencesRepository
    fun widgetScheduler(): WidgetScheduler
}
