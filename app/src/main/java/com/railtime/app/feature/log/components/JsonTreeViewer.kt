package com.railtime.app.feature.log.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.railtime.app.core.designsystem.theme.AppColors
import com.railtime.app.core.designsystem.theme.LocalIsDarkTheme
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

private const val ARRAY_PAGE_SIZE = 20

/**
 * 純 kotlinx.serialization [JsonElement] 驅動的互動式樹狀檢視器（對齊 LensWise JsonTreeViewer）：
 * - 零 org.json 依賴、零二次字串重解析。
 * - 大陣列（如高鐵 87 班車）自動分批展開（每次 +20 筆），滑動流暢不卡頓。
 * - 內建 [SelectionContainer] 支援長按複製數值。
 */
@Composable
fun JsonTreeViewer(
    element: JsonElement,
    rootName: String,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Column(modifier = modifier.fillMaxWidth()) {
        JsonNodeRenderer(
            keyName = rootName,
            element = element,
            isDark = isDark,
            isRoot = true
        )
    }
}

@Composable
private fun JsonNodeRenderer(
    keyName: String,
    element: JsonElement,
    isDark: Boolean,
    isRoot: Boolean = false
) {
    var expanded by remember(keyName, isRoot) { mutableStateOf(isRoot) }

    when (element) {
        is JsonObject -> {
            val entries = element.entries.toList()
            ContainerCard(
                keyName = keyName,
                countBadge = "{${entries.size}}",
                expanded = expanded,
                onToggle = { expanded = !expanded },
                isDark = isDark
            ) {
                entries.forEach { (k, v) ->
                    JsonNodeRenderer(keyName = k, element = v, isDark = isDark)
                }
            }
        }

        is JsonArray -> {
            var visibleLimit by remember(element.size) { mutableIntStateOf(ARRAY_PAGE_SIZE) }
            ContainerCard(
                keyName = keyName,
                countBadge = "[${element.size}]",
                expanded = expanded,
                onToggle = { expanded = !expanded },
                isDark = isDark
            ) {
                val slice = element.take(visibleLimit)
                slice.forEachIndexed { idx, child ->
                    JsonNodeRenderer(keyName = "[$idx]", element = child, isDark = isDark)
                }
                if (element.size > visibleLimit) {
                    val remaining = element.size - visibleLimit
                    Text(
                        text = "載入更多（剩餘 $remaining 筆）",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = AppColors.thsrAccent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { visibleLimit += ARRAY_PAGE_SIZE }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
        }

        is JsonPrimitive -> {
            PrimitiveRow(keyName = keyName, primitive = element, isDark = isDark)
        }
    }
}

@Composable
private fun ContainerCard(
    keyName: String,
    countBadge: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    isDark: Boolean,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (isDark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.025f))
            .border(
                width = 1.dp,
                color = AppColors.border(isDark),
                shape = RoundedCornerShape(10.dp)
            )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Default.KeyboardArrowDown
                    else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = if (expanded) "折疊" else "展開",
                    tint = AppColors.textSecondary(isDark),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = keyName,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = if (isDark) Color(0xFF93C5FD) else Color(0xFF1D4ED8)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = countBadge,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = AppColors.textMuted(isDark)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 8.dp, bottom = 8.dp)
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun PrimitiveRow(
    keyName: String,
    primitive: JsonPrimitive,
    isDark: Boolean
) {
    val keyColor = if (isDark) Color(0xFFFDBA74) else Color(0xFFC2410C)
    val valueColor = when {
        primitive is JsonNull -> AppColors.textMuted(isDark)
        primitive.isString -> if (isDark) Color(0xFF86EFAC) else Color(0xFF15803D)
        primitive.booleanOrNull != null -> if (isDark) Color(0xFFC4B5FD) else Color(0xFF6D28D9)
        primitive.longOrNull != null || primitive.doubleOrNull != null ->
            if (isDark) Color(0xFF7DD3FC) else Color(0xFF0369A1)
        else -> AppColors.textPrimary(isDark)
    }

    val displayValue = if (primitive.isString) "\"${primitive.content}\"" else primitive.content

    SelectionContainer {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(
                text = "$keyName: ",
                fontFamily = FontFamily.Monospace,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = keyColor
            )
            Text(
                text = displayValue,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.5.sp,
                color = valueColor,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
