package com.railtime.app.widget

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.itemsIndexed
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.railtime.app.MainActivity
import com.railtime.app.core.di.requireAppGraph
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.WidgetConfig
import com.railtime.app.domain.model.WidgetThemeStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * 多實例桌面小工具（響應式 StateFlow + 本地無網路自動推進 + 忠實呈現設定班次數）：
 * - 在 `provideContent` 內透過 `collectAsState()` 觀察該 `appWidgetId` 的專屬狀態流，
 *   徹底消除 Glance 活體會話期間凍結舊快照的 Bug。
 * - 尚未設定時呈現 [WidgetUnconfiguredCard]，絕不搶跑偽造預設路線。
 */
class RailTimetableGlanceWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val orchestrator = context.requireAppGraph().widgetOrchestrator
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        orchestrator.syncRenderState(appWidgetId)
        val isSystemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

        provideContent {
            val state by orchestrator.observeRenderState(appWidgetId).collectAsState()
            when (val current = state) {
                is WidgetRenderState.Unconfigured -> {
                    WidgetUnconfiguredCard(
                        context = context,
                        appWidgetId = current.appWidgetId,
                        isSystemDark = isSystemDark
                    )
                }
                is WidgetRenderState.Loading -> {
                    WidgetLoadingCard(
                        context = context,
                        state = current,
                        isSystemDark = isSystemDark
                    )
                }
                is WidgetRenderState.Ready -> {
                    WidgetCardContent(
                        context = context,
                        state = current,
                        isSystemDark = isSystemDark
                    )
                }
            }
        }
    }
}

private data class WidgetPalette(
    val background: Color,
    val rowBg: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val pillBg: Color
)

private fun resolvePalette(
    style: WidgetThemeStyle,
    operator: com.railtime.app.domain.model.RailOperator,
    isSystemDark: Boolean
): WidgetPalette {
    val useDark = when (style) {
        WidgetThemeStyle.SYSTEM -> isSystemDark
        WidgetThemeStyle.DARK, WidgetThemeStyle.FROSTED_DARK -> true
        WidgetThemeStyle.LIGHT, WidgetThemeStyle.FROSTED_LIGHT -> false
    }
    val lightAccent = when (operator) {
        com.railtime.app.domain.model.RailOperator.THSR -> Color(0xFFEA580C)
        com.railtime.app.domain.model.RailOperator.TRA -> Color(0xFF2563EB)
    }
    val darkAccent = when (operator) {
        com.railtime.app.domain.model.RailOperator.THSR -> Color(0xFFF97316)
        com.railtime.app.domain.model.RailOperator.TRA -> Color(0xFF3B82F6)
    }
    return when (style) {
        WidgetThemeStyle.FROSTED_DARK -> WidgetPalette(
            background = Color(0xCC0F111A),
            rowBg = Color(0x33FFFFFF),
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = Color(0xFFAAB2C8),
            accent = darkAccent,
            pillBg = darkAccent.copy(alpha = 0.20f)
        )
        WidgetThemeStyle.FROSTED_LIGHT -> WidgetPalette(
            background = Color(0xDDF5F7FA),
            rowBg = Color(0xCCFFFFFF),
            textPrimary = Color(0xFF1A1D2B),
            textSecondary = Color(0xFF64748B),
            accent = lightAccent,
            pillBg = lightAccent.copy(alpha = 0.13f)
        )
        else -> if (useDark) {
            WidgetPalette(
                background = Color(0xFF141724),
                rowBg = Color(0xFF1E2233),
                textPrimary = Color(0xFFFFFFFF),
                textSecondary = Color(0xFFAAB2C8),
                accent = darkAccent,
                pillBg = darkAccent.copy(alpha = 0.18f)
            )
        } else {
            WidgetPalette(
                background = Color(0xFFF5F7FA),
                rowBg = Color(0xFFFFFFFF),
                textPrimary = Color(0xFF1A1D2B),
                textSecondary = Color(0xFF64748B),
                accent = lightAccent,
                pillBg = lightAccent.copy(alpha = 0.12f)
            )
        }
    }
}

@Composable
private fun WidgetUnconfiguredCard(
    context: Context,
    appWidgetId: Int,
    isSystemDark: Boolean
) {
    val palette = resolvePalette(WidgetThemeStyle.SYSTEM, com.railtime.app.domain.model.RailOperator.THSR, isSystemDark)
    val configIntent = Intent(context, WidgetConfigActivity::class.java).apply {
        action = AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(22.dp)
            .background(ColorProvider(palette.background))
            .clickable(actionStartActivity(configIntent))
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "點擊設定小工具路線",
            style = TextStyle(
                color = ColorProvider(palette.textSecondary),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        )
    }
}

@Composable
private fun WidgetHeaderRow(
    context: Context,
    config: WidgetConfig,
    originStation: Station,
    destinationStation: Station,
    palette: WidgetPalette,
    isCompactWidth: Boolean
) {
    val titleText = config.customTitle?.takeIf { it.isNotBlank() }
        ?: "${originStation.nameZh} → ${destinationStation.nameZh}"

    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = GlanceModifier
                .cornerRadius(7.dp)
                .background(ColorProvider(palette.pillBg))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                text = config.operator.shortNameZh,
                style = TextStyle(
                    color = ColorProvider(palette.accent),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }

        Spacer(modifier = GlanceModifier.width(7.dp))

        Text(
            text = titleText,
            modifier = GlanceModifier
                .defaultWeight()
                .clickable(
                    actionStartActivity(
                        buildDeepLinkIntent(
                            context = context,
                            operatorCode = config.operator.code,
                            originId = originStation.id.raw,
                            destinationId = destinationStation.id.raw,
                            trainNumber = null
                        )
                    )
                ),
            maxLines = 1,
            style = TextStyle(
                color = ColorProvider(palette.textPrimary),
                fontSize = if (isCompactWidth) 14.sp else 15.sp,
                fontWeight = FontWeight.Bold
            )
        )

        Box(
            modifier = GlanceModifier
                .size(28.dp)
                .cornerRadius(14.dp)
                .background(ColorProvider(palette.rowBg))
                .clickable(actionRunCallback<RefreshWidgetAction>()),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "↻",
                style = TextStyle(
                    color = ColorProvider(palette.accent),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }
}

@Composable
private fun WidgetLoadingCard(
    context: Context,
    state: WidgetRenderState.Loading,
    isSystemDark: Boolean
) {
    val size = LocalSize.current
    val isCompactWidth = size.width < 230.dp
    val palette = resolvePalette(state.config.themeStyle, state.config.operator, isSystemDark)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(22.dp)
            .background(ColorProvider(palette.background))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        WidgetHeaderRow(
            context = context,
            config = state.config,
            originStation = state.originStation,
            destinationStation = state.destinationStation,
            palette = palette,
            isCompactWidth = isCompactWidth
        )

        Spacer(modifier = GlanceModifier.height(8.dp))

        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight()
                .cornerRadius(12.dp)
                .background(ColorProvider(palette.rowBg)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "載入班次中…",
                style = TextStyle(
                    color = ColorProvider(palette.textSecondary),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            )
        }
    }
}

@Composable
private fun WidgetCardContent(
    context: Context,
    state: WidgetRenderState.Ready,
    isSystemDark: Boolean
) {
    val size = LocalSize.current
    val isCompactWidth = size.width < 230.dp
    val palette = resolvePalette(state.config.themeStyle, state.config.operator, isSystemDark)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(22.dp)
            .background(ColorProvider(palette.background))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        WidgetHeaderRow(
            context = context,
            config = state.config,
            originStation = state.originStation,
            destinationStation = state.destinationStation,
            palette = palette,
            isCompactWidth = isCompactWidth
        )

        Spacer(modifier = GlanceModifier.height(8.dp))

        if (state.errorMessage != null && state.upcomingTrains.isEmpty()) {
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
                    .cornerRadius(12.dp)
                    .background(ColorProvider(palette.rowBg))
                    .clickable(actionRunCallback<RefreshWidgetAction>()),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${state.errorMessage}（點擊重試）",
                    style = TextStyle(
                        color = ColorProvider(palette.textSecondary),
                        fontSize = 12.sp
                    )
                )
            }
        } else if (state.upcomingTrains.isEmpty()) {
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
                    .cornerRadius(12.dp)
                    .background(ColorProvider(palette.rowBg)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "今日已無未發車班次",
                    style = TextStyle(
                        color = ColorProvider(palette.textSecondary),
                        fontSize = 12.sp
                    )
                )
            }
        } else {
            LazyColumn(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
            ) {
                itemsIndexed(state.upcomingTrains) { idx, train ->
                    Column(modifier = GlanceModifier.fillMaxWidth()) {
                        WidgetTrainRow(
                            context = context,
                            train = train,
                            config = state.config,
                            originId = state.originStation.id.raw,
                            destinationId = state.destinationStation.id.raw,
                            palette = palette,
                            isCompactWidth = isCompactWidth
                        )
                        if (idx < state.upcomingTrains.lastIndex) {
                            Spacer(modifier = GlanceModifier.height(5.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetTrainRow(
    context: Context,
    train: WidgetTrainItem,
    config: WidgetConfig,
    originId: String,
    destinationId: String,
    palette: WidgetPalette,
    isCompactWidth: Boolean
) {
    val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    val dep = runCatching { LocalDateTime.parse(train.departureIso).format(timeFormatter) }.getOrDefault("--:--")
    val arr = runCatching { LocalDateTime.parse(train.arrivalIso).format(timeFormatter) }.getOrDefault("--:--")
    val h = train.durationMinutes / 60
    val m = train.durationMinutes % 60
    val durationText = if (h > 0) "${h}h${"%02d".format(m)}m" else "${m}m"

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .cornerRadius(12.dp)
            .background(ColorProvider(palette.rowBg))
            .clickable(
                actionStartActivity(
                    buildDeepLinkIntent(
                        context = context,
                        operatorCode = config.operator.code,
                        originId = originId,
                        destinationId = destinationId,
                        trainNumber = train.trainNumber
                    )
                )
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$dep → $arr",
            style = TextStyle(
                color = ColorProvider(palette.textPrimary),
                fontSize = if (isCompactWidth) 13.sp else 14.sp,
                fontWeight = FontWeight.Bold
            )
        )

        Spacer(modifier = GlanceModifier.width(8.dp))

        Box(
            modifier = GlanceModifier
                .cornerRadius(6.dp)
                .background(ColorProvider(palette.pillBg))
                .padding(horizontal = 5.dp, vertical = 1.dp)
        ) {
            Text(
                text = train.trainNumber,
                style = TextStyle(
                    color = ColorProvider(palette.accent),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }

        Spacer(modifier = GlanceModifier.defaultWeight())

        if (!isCompactWidth && config.showSecondaryBadge && train.secondaryBadge.isNotBlank()) {
            Text(
                text = train.secondaryBadge,
                style = TextStyle(
                    color = ColorProvider(palette.textSecondary),
                    fontSize = 10.5.sp
                )
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
        }

        Text(
            text = durationText,
            style = TextStyle(
                color = ColorProvider(palette.textSecondary),
                fontSize = 11.sp
            )
        )
    }
}

internal fun buildDeepLinkIntent(
    context: Context,
    operatorCode: String,
    originId: String,
    destinationId: String,
    trainNumber: String?
): Intent {
    val uriBuilder = Uri.Builder()
        .scheme("railtime")
        .authority("route")
        .appendQueryParameter("op", operatorCode)
        .appendQueryParameter("origin", originId)
        .appendQueryParameter("dest", destinationId)
    if (!trainNumber.isNullOrBlank()) {
        uriBuilder.appendQueryParameter("train", trainNumber)
    }
    return Intent(Intent.ACTION_VIEW, uriBuilder.build(), context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
}

class RefreshWidgetAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        context.requireAppGraph().widgetOrchestrator.refreshSingleWidget(appWidgetId)
    }
}

class RailTimetableWidgetReceiver : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = RailTimetableGlanceWidget()

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        runAsyncSafely {
            context.requireAppGraph().widgetOrchestrator.onWidgetsDeleted(appWidgetIds)
        }
    }

    private fun BroadcastReceiver.runAsyncSafely(block: suspend () -> Unit) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                runCatching { block() }
            } finally {
                pendingResult?.finish()
            }
        }
    }
}
