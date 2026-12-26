package com.railtime.app.data.provider.tra

import com.railtime.app.domain.model.TraTrainCategory
import com.railtime.app.domain.model.TrainExtras
import com.railtime.app.domain.model.TrainService
import com.railtime.app.domain.provider.FilterChoice
import com.railtime.app.domain.provider.FilterContext
import com.railtime.app.domain.provider.FilterOptionSpec
import com.railtime.app.domain.provider.TransitFilterCriteria
import com.railtime.app.domain.provider.TransitFilterPolicy

/**
 * 台灣鐵路專屬篩選策略：
 * - 當日且未指定起始時間時提供「隱藏已發車」
 * - 預設隱藏一般旅客無法購票的觀光／商務專開列車（可手動開啟）
 * - 提供車種群組多選晶片（自強／普悠瑪・太魯閣、莒光、區間／區間快）
 */
class TraFilterPolicy : TransitFilterPolicy {

    companion object {
        const val KEY_HIDE_DEPARTED = "hide_departed"
        const val KEY_HIDE_SPECIAL = "hide_special"
        const val KEY_TRAIN_GROUPS = "train_groups"

        const val GROUP_TZE_CHIANG = "tze_chiang"
        const val GROUP_CHU_KUANG = "chu_kuang"
        const val GROUP_LOCAL = "local"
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
                id = KEY_HIDE_SPECIAL,
                label = "隱藏觀光專開列車",
                defaultValue = true
            )
        )
        add(
            FilterOptionSpec.MultiChoice(
                id = KEY_TRAIN_GROUPS,
                label = "車種篩選",
                choices = listOf(
                    FilterChoice(GROUP_TZE_CHIANG, "自強／普悠瑪・太魯閣"),
                    FilterChoice(GROUP_CHU_KUANG, "莒光"),
                    FilterChoice(GROUP_LOCAL, "區間／區間快")
                )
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
        val hideSpecial = criteria.toggleValue(KEY_HIDE_SPECIAL, true)
        val selectedGroups = criteria.selectedChoices(KEY_TRAIN_GROUPS)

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
            val traExtras = train.extras as? TrainExtras.Tra
            val passSpecial = if (hideSpecial && traExtras != null) {
                traExtras.category != TraTrainCategory.SPECIAL
            } else {
                true
            }
            val passGroup = if (selectedGroups.isNotEmpty() && traExtras != null) {
                traExtras.category.filterGroupId in selectedGroups
            } else {
                true
            }
            passStartTime && passDeparted && passSpecial && passGroup
        }
    }
}
