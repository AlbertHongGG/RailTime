package com.railtime.app.feature.log

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.railtime.app.core.designsystem.component.LocalToastController
import com.railtime.app.core.designsystem.theme.AppColors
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
 * API 日誌詳情頁（按需依 [logId] 從本地 JSON 檔載入，杜絕路由傳遞巨量文字）。
 */
@Composable
fun ApiLogDetailScreen(
    logId: String,
    apiLogManager: ApiLogManager,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val clipboard = LocalClipboardManager.current
    val toast = LocalToastController.current

    val rawJson = remember(logId) { apiLogManager.getRawJson(logId) ?: "{}" }
    val record = remember(rawJson) {
        runCatching { detailJson.decodeFromString<ApiLogRecord>(rawJson) }.getOrNull()
    }

    val formattedTimestamp = remember(record?.timestamp) {
        val raw = record?.timestamp.orEmpty()
        raw.replace('T', ' ').trim()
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
        ) {
            ApiLogDetailHeader(
                title = record?.title ?: logId,
                status = record?.status ?: 0,
                isSuccess = record?.isSuccess ?: false,
                durationMs = record?.durationMs ?: 0L,
                formattedTimestamp = formattedTimestamp,
                onCopyLog = {
                    clipboard.setText(AnnotatedString(rawJson))
                    toast.showSuccess("已複製日誌 JSON")
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                record?.request?.let { req ->
                    JsonTreeViewer(element = req, rootName = "request")
                }
                record?.response?.let { resp ->
                    JsonTreeViewer(element = resp, rootName = "response")
                }
            }

            Spacer(modifier = Modifier.height(28.dp))
            Spacer(modifier = Modifier.navigationBarsPadding())
        }
    }
}
