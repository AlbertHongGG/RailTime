package com.railtime.app.data.provider.thsr

import com.railtime.app.domain.model.TrainService
import com.railtime.app.domain.provider.FilterContext
import com.railtime.app.domain.provider.FilterOptionSpec
import com.railtime.app.domain.provider.TransitFilterCriteria
import com.railtime.app.domain.provider.TransitFilterPolicy

/**
 * 台灣高鐵專屬篩選策略：
 * - 當日且未指定起始時間時提供「隱藏已發車」
 * - 提供「僅看直達」（起訖站之間零中停站）
 */
class ThsrFilterPolicy : TransitFilterPolicy {

    companion object {
        const val KEY_HIDE_DEPARTED = "hide_departed"
        const val KEY_ONLY_DIRECT = "only_direct"
    }

    override fun buildSpecs(context: FilterContext): List<FilterOptionSpec> = buildList {
        if (context.isToday && context.startTime == null) {
            add(
                FilterOptionSpec.Toggle(
                    id = KEY_HIDE_DEPARTED,
                    label = "隱藏已發車",
                    defaultValue = false
                )
            )
        }
        add(
            FilterOptionSpec.Toggle(
                id = KEY_ONLY_DIRECT,
                label = "僅看直達",
                defaultValue = false
            )
        )
    }

    override fun defaultCriteria(context: FilterContext): TransitFilterCriteria {
        val toggles = buildSpecs(context)
            .filterIsInstance<FilterOptionSpec.Toggle>()
            .associate { it.id to it.defaultValue }
        return TransitFilterCriteria(toggles = toggles)
    }

    override fun apply(
        services: List<TrainService>,
        criteria: TransitFilterCriteria,
        context: FilterContext
    ): List<TrainService> {
        val hideDeparted = criteria.toggleValue(KEY_HIDE_DEPARTED, false)
        val onlyDirect = criteria.toggleValue(KEY_ONLY_DIRECT, false)

        return services.filter { train ->
            val passStartTime = if (context.startTime != null) {
                !train.departureDateTime.toLocalTime().isBefore(context.startTime)
            } else {
                true
            }
            val passDeparted = if (context.isToday && context.startTime == null && hideDeparted) {
                !train.departureDateTime.isBefore(context.referenceNow)
            } else {
                true
            }
            val passDirect = if (onlyDirect) train.isDirectBetweenJourney else true
            passStartTime && passDeparted && passDirect
        }
    }
}
