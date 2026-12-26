package com.railtime.app.core.designsystem.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.Train
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.railtime.app.domain.model.RailOperator

/**
 * 集中管理各交通運具在 Presentation 層的品牌配色、圖示與文案對照（對齊 Mekuru ProviderUiMeta）。
 * 保持 Domain 層 [com.railtime.app.domain.provider.TransitDescriptor] 純粹無 UI 相依，
 * 同時徹底消滅散落各畫面的 `AppColors.thsrAccent` 硬編碼。
 */
object TransitUiMeta {

    fun accentColorOf(operator: RailOperator): Color = when (operator) {
        RailOperator.THSR -> AppColors.thsrAccent
        RailOperator.TRA -> AppColors.traAccent
    }

    fun softAccentColorOf(operator: RailOperator): Color = when (operator) {
        RailOperator.THSR -> AppColors.thsrAccentSoft
        RailOperator.TRA -> Color(0xFF3B82F6)
    }

    fun iconOf(operator: RailOperator): ImageVector = when (operator) {
        RailOperator.THSR -> Icons.Rounded.DirectionsTransit
        RailOperator.TRA -> Icons.Rounded.Train
    }

    fun widgetSecondaryOptionLabel(operator: RailOperator): String = when (operator) {
        RailOperator.THSR -> "顯示自由座"
        RailOperator.TRA -> "顯示車種"
    }
}
