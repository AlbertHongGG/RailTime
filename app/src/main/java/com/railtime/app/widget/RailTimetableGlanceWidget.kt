package com.railtime.app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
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
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.TrainExtras
import com.railtime.app.domain.model.TrainService
import com.railtime.app.domain.model.WidgetConfig
import com.railtime.app.domain.model.WidgetThemeStyle
import com.railtime.app.domain.model.WidgetTimetableSnapshot
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 支援無限多實例的客製化時刻表桌面小工具。
 * 每個加入桌面的小工具以獨立的 appWidgetId 對應 Room 設定，互不干擾。
 */
class RailTimetableGlanceWidget : GlanceAppWidget() {

    companion object {
        private val COMPACT_SIZE = DpSize(170.dp, 110.dp)
        private val MEDIUM_SIZE = DpSize(250.dp, 110.dp)
        private val LARGE_SIZE = DpSize(250.dp, 200.dp)
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(COMPACT_SIZE, MEDIUM_SIZE, LARGE_SIZE)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java
        )
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val configRepo = entryPoint.widgetConfigRepository()
        val registry = entryPoint.timetableProviderRegistry()
        val getUpcomingUseCase = entryPoint.getUpcomingWidgetTrainsUseCase()

        val config = configRepo.getByWidgetId(appWidgetId) ?: run {
            val defaultProvider = registry.getProvider(RailOperator.THSR)
            WidgetConfig(
                appWidgetId = appWidgetId,
                operator = RailOperator.THSR,
                originStationId = defaultProvider.defaultOrigin().id,
                destinationStationId = defaultProvider.defaultDestination().id
            )
        }

        val snapshot = getUpcomingUseCase(config = config, forceRefresh = false)
        val isSystemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

        provideContent {
            WidgetCardContent(
                context = context,
                snapshot = snapshot,
                isSystemDark = isSystemDark
            )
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

private fun resolvePalette(style: WidgetThemeStyle, isSystemDark: Boolean): WidgetPalette {
    val useDark = when (style) {
        WidgetThemeStyle.SYSTEM -> isSystemDark
        WidgetThemeStyle.DARK, WidgetThemeStyle.FROSTED_DARK -> true
        WidgetThemeStyle.LIGHT, WidgetThemeStyle.FROSTED_LIGHT -> false
    }
    return when (style) {
        WidgetThemeStyle.FROSTED_DARK -> WidgetPalette(
            background = Color(0xCC0F111A),
            rowBg = Color(0x33FFFFFF),
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = Color(0xFFAAB2C8),
            accent = Color(0xFFF97316),
            pillBg = Color(0x33F97316)
        )
        WidgetThemeStyle.FROSTED_LIGHT -> WidgetPalette(
            background = Color(0xDDF5F7FA),
            rowBg = Color(0xCCFFFFFF),
            textPrimary = Color(0xFF1A1D2B),
            textSecondary = Color(0xFF64748B),
            accent = Color(0xFFEA580C),
            pillBg = Color(0x22EA580C)
        )
        else -> if (useDark) {
            WidgetPalette(
                background = Color(0xFF141724),
                rowBg = Color(0xFF1E2233),
                textPrimary = Color(0xFFFFFFFF),
                textSecondary = Color(0xFFAAB2C8),
                accent = Color(0xFFF97316),
                pillBg = Color(0x2EF97316)
            )
        } else {
            WidgetPalette(
                background = Color(0xFFF5F7FA),
                rowBg = Color(0xFFFFFFFF),
                textPrimary = Color(0xFF1A1D2B),
                textSecondary = Color(0xFF64748B),
                accent = Color(0xFFEA580C),
                pillBg = Color(0x1FEA580C)
            )
        }
    }
}

@Composable
private fun WidgetCardContent(
    context: Context,
    snapshot: WidgetTimetableSnapshot,
    isSystemDark: Boolean
) {
    val size = LocalSize.current
    val isCompactWidth = size.width < 230.dp
    val maxRowsByHeight = when {
        size.height < 140.dp -> 2
        size.height < 210.dp -> 3
        else -> 5
    }
    val visibleTrains = snapshot.upcomingTrains.take(
        minOf(snapshot.config.displayCount, maxRowsByHeight)
    )
    val palette = resolvePalette(snapshot.config.themeStyle, isSystemDark)
    val updatedFormatter = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.of("Asia/Taipei"))

    val titleText = snapshot.config.customTitle?.takeIf { it.isNotBlank() }
        ?: "${snapshot.originStation.nameZh} → ${snapshot.destinationStation.nameZh}"

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(22.dp)
            .background(ColorProvider(palette.background))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        // Header Row: Operator Dot + Route Title + Swap Button + Refresh Button
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Operator pill
            Box(
                modifier = GlanceModifier
                    .cornerRadius(7.dp)
                    .background(ColorProvider(palette.pillBg))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = snapshot.config.operator.shortNameZh,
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
                                operatorCode = snapshot.config.operator.code,
                                originId = snapshot.originStation.id.raw,
                                destinationId = snapshot.destinationStation.id.raw,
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

            // One-tap Swap Direction
            Box(
                modifier = GlanceModifier
                    .size(28.dp)
                    .cornerRadius(14.dp)
                    .background(ColorProvider(palette.rowBg))
                    .clickable(actionRunCallback<SwapDirectionWidgetAction>()),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "⇄",
                    style = TextStyle(
                        color = ColorProvider(palette.accent),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            Spacer(modifier = GlanceModifier.width(6.dp))

            // One-tap Refresh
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
                        color = ColorProvider(palette.textSecondary),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        // Body: Upcoming Train Rows
        if (snapshot.errorMessage != null && visibleTrains.isEmpty()) {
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
                    text = "暫時無法載入，點擊重試",
                    style = TextStyle(
                        color = ColorProvider(palette.textSecondary),
                        fontSize = 12.sp
                    )
                )
            }
        } else if (visibleTrains.isEmpty()) {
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
            Column(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
            ) {
                visibleTrains.forEachIndexed { idx, train ->
                    WidgetTrainRow(
                        context = context,
                        train = train,
                        config = snapshot.config,
                        palette = palette,
                        isCompactWidth = isCompactWidth
                    )
                    if (idx < visibleTrains.lastIndex) {
                        Spacer(modifier = GlanceModifier.height(5.dp))
                    }
                }
            }
        }

        Spacer(modifier = GlanceModifier.height(5.dp))

        // Footer timestamp
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "更新於 ${updatedFormatter.format(snapshot.updatedAt)}${if (snapshot.isFromCache) " · 快取" else ""}",
                modifier = GlanceModifier.defaultWeight(),
                style = TextStyle(
                    color = ColorProvider(palette.textSecondary),
                    fontSize = 10.sp
                )
            )
            Text(
                text = "RailTime",
                style = TextStyle(
                    color = ColorProvider(palette.textSecondary),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                )
            )
        }
    }
}

@Composable
private fun WidgetTrainRow(
    context: Context,
    train: TrainService,
    config: WidgetConfig,
    palette: WidgetPalette,
    isCompactWidth: Boolean
) {
    val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    val dep = train.departureDateTime.format(timeFormatter)
    val arr = train.arrivalDateTime.format(timeFormatter)
    val h = train.duration.toHours()
    val m = train.duration.toMinutes() % 60
    val durationText = if (h > 0) "${h}h${"%02d".format(m)}m" else "${m}m"
    val nonReserved = (train.extras as? TrainExtras.Thsr)?.nonReservedCar.orEmpty()

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .cornerRadius(12.dp)
            .background(ColorProvider(palette.rowBg))
            .clickable(
                actionStartActivity(
                    buildDeepLinkIntent(
                        context = context,
                        operatorCode = train.operator.code,
                        originId = train.originStation.id.raw,
                        destinationId = train.destinationStation.id.raw,
                        trainNumber = train.trainNumber
                    )
                )
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Departure -> Arrival
        Text(
            text = "$dep → $arr",
            style = TextStyle(
                color = ColorProvider(palette.textPrimary),
                fontSize = if (isCompactWidth) 13.sp else 14.sp,
                fontWeight = FontWeight.Bold
            )
        )

        Spacer(modifier = GlanceModifier.width(8.dp))

        // Train No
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

        if (!isCompactWidth && config.showNonReservedCar && nonReserved.isNotBlank()) {
            Text(
                text = "自由 $nonReserved",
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

/**
 * 桌面小工具：手動強制重新整理班次。
 */
class RefreshWidgetAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java
        )
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        val config = entryPoint.widgetConfigRepository().getByWidgetId(appWidgetId)
        if (config != null) {
            entryPoint.getUpcomingWidgetTrainsUseCase()(config = config, forceRefresh = true)
        }
        RailTimetableGlanceWidget().update(context, glanceId)
    }
}

/**
 * 桌面小工具：一鍵反轉該小工具之起訖方向（例如 台北 → 台南 ⇄ 台南 → 台北），不影響其他桌面小工具。
 */
class SwapDirectionWidgetAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java
        )
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        val swapped = entryPoint.swapWidgetDirectionUseCase()(appWidgetId)
        if (swapped != null) {
            entryPoint.getUpcomingWidgetTrainsUseCase()(config = swapped, forceRefresh = false)
        }
        RailTimetableGlanceWidget().update(context, glanceId)
    }
}

/**
 * Glance AppWidgetReceiver：負責生命週期管理與清理已刪除之小工具設定。
 */
class RailTimetableWidgetReceiver : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = RailTimetableGlanceWidget()

    private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java
        )
        receiverScope.launch {
            val interval = entryPoint.userPreferencesRepository().getCurrentPreferences().widgetSyncIntervalMinutes
            entryPoint.widgetScheduler().schedulePeriodicSync(interval)
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java
        )
        receiverScope.launch {
            val repo = entryPoint.widgetConfigRepository()
            appWidgetIds.forEach { repo.deleteByWidgetId(it) }
        }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java
        )
        entryPoint.widgetScheduler().cancelPeriodicSync()
    }

    companion object {
        fun getActiveAppWidgetIds(context: Context): IntArray {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, RailTimetableWidgetReceiver::class.java)
            return manager.getAppWidgetIds(component)
        }
    }
}
