package com.railtime.app.feature.log

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.railtime.app.core.designsystem.notification.LocalNotificationController
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.AppTypography
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import com.railtime.app.core.logging.ApiLogManager
import com.railtime.app.domain.model.log.ApiLogRecord
import com.railtime.app.feature.log.components.ApiLogDetailHeader
import com.railtime.app.feature.log.components.JsonTreeViewer
import kotlinx.serialization.json.Json

private val detailJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
}

/**
 * API 日誌詳情頁（1:1 對齊 Mekuru ApiLogDetailPage / LensWise ApiLogDetailScreen）：
 * - 按需依 [logId] 從本地 JSON 檔載入，杜絕路由傳遞巨量文字。
 * - 頂部 [ApiLogDetailHeader] 隨捲動自然移出，無背景之輕量複製按鈕一鍵複製完整 JSON。
 * - 具 `REQUEST` / `RESPONSE` 區塊標頭與結構化 [JsonTreeViewer]。
 */
@Composable
fun ApiLogDetailScreen(
    logId: String,
    apiLogManager: ApiLogManager,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val clipboard = LocalClipboardManager.current
    val notificationController = LocalNotificationController.current

    val rawJson = remember(logId) { apiLogManager.getRawJson(logId) ?: "{}" }
    val record = remember(rawJson) {
        runCatching { detailJson.decodeFromString<ApiLogRecord>(rawJson) }.getOrNull()
    }

    val formattedTimestamp = remember(record?.timestamp) {
        formatDisplayTimestamp(record?.timestamp.orEmpty())
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AppColors.background(isDark))
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            ApiLogDetailHeader(
                title = record?.title ?: logId,
                status = record?.status ?: 0,
                isSuccess = record?.isSuccess ?: false,
                durationMs = record?.durationMs ?: 0L,
                formattedTimestamp = formattedTimestamp,
                onCopyLog = {
                    clipboard.setText(AnnotatedString(rawJson))
                    notificationController.showSuccess("已複製完整 API 日誌")
                }
            )

            record?.request?.let { req ->
                DetailSectionLabel(
                    text = "REQUEST",
                    color = if (isDark) Color.White.copy(alpha = 0.72f) else AppColors.primary
                )
                JsonTreeViewer(element = req, rootName = "request")
                Spacer(modifier = Modifier.height(20.dp))
            }

            record?.response?.let { resp ->
                val isError = record.isSuccess.not()
                DetailSectionLabel(
                    text = "RESPONSE",
                    color = when {
                        isError -> AppColors.danger
                        isDark -> Color.White.copy(alpha = 0.72f)
                        else -> AppColors.primary
                    }
                )
                JsonTreeViewer(element = resp, rootName = "response")
                Spacer(modifier = Modifier.height(20.dp))
            }

            Spacer(modifier = Modifier.height(28.dp))
            Spacer(modifier = Modifier.navigationBarsPadding())
        }
    }
}

@Composable
private fun DetailSectionLabel(
    text: String,
    color: Color
) {
    Text(
        text = text,
        style = AppTypography.sectionHeader.copy(
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp,
            color = color
        ),
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
    )
}

private fun formatDisplayTimestamp(raw: String): String {
    if (raw.isBlank()) return ""
    // Convert "2026-12-25T18:42:12.123" -> "2026/12/25 18:42:12"
    val withoutFraction = raw.substringBefore('.').substringBefore('Z').substringBefore('+')
    val normalized = withoutFraction.replace('T', ' ').trim()
    val parts = normalized.split(' ')
    return if (parts.size >= 2) {
        "${parts[0].replace('-', '/')} ${parts[1]}"
    } else {
        normalized.replace('-', '/')
    }
}
