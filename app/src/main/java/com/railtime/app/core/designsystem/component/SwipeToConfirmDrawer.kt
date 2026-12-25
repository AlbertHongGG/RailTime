package com.railtime.app.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.railtime.app.core.designsystem.sheet.RailFixedSheet
import com.railtime.app.core.designsystem.sheet.RailSheetHandle
import com.railtime.app.core.designsystem.sheet.RailSheetHeader
import com.railtime.app.core.designsystem.theme.AppColors

/**
 * 統一滑動抹除確認下拉面板（基於 [RailFixedSheet]，絕不使用置中 Dialog 或原生 ModalBottomSheet 破格樣式）。
 */
@Composable
fun SwipeToConfirmDrawer(
    title: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    sliderTitle: String = "SLIDE TO WIPE",
    confirmedTitle: String = "RELEASE TO CLEAR",
    activeColor: Color = AppColors.danger
) {
    RailFixedSheet(
        onDismissRequest = onDismiss,
        headerContent = { dragModifier ->
            Column(modifier = Modifier.fillMaxWidth().then(dragModifier)) {
                RailSheetHandle()
                RailSheetHeader(title = title)
            }
        }
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            SwipeToObliterateButton(
                title = sliderTitle,
                confirmedTitle = confirmedTitle,
                activeColor = activeColor,
                onConfirmed = onConfirm
            )
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
