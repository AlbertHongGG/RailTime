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
import androidx.compose.foundation.layout.height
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
private const val LONG_STRING_THRESHOLD = 50

/**
 * 純 kotlinx.serialization [JsonElement] 驅動的互動式樹狀檢視器（對齊 Mekuru / LensWise 規範）：
 * - 自動過濾 `null`、空字串、空物件與空陣列，減少無效噪音。
 * - 長字串（> 50 字元或含換行，如 URL）以獨立圓角 Code Box 呈現，易讀且支援反白複製。
 * - 大陣列（如高鐵 80+ 班車）自動分批展開（每次 +20 筆），滑動流暢不卡頓。
 */
@Composable
fun JsonTreeViewer(
    element: JsonElement,
    rootName: String,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    SelectionContainer {
        Column(modifier = modifier.fillMaxWidth()) {
            JsonNodeRenderer(
                keyName = rootName,
                element = element,
                isDark = isDark,
                isRoot = true
            )
        }
    }
}

private fun isValidDisplayNode(element: JsonElement): Boolean = when (element) {
    is JsonNull -> false
    is JsonPrimitive -> !element.isString || element.content.trim().isNotEmpty()
    is JsonObject -> element.isNotEmpty()
    is JsonArray -> element.isNotEmpty()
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
            val validEntries = remember(element) {
                element.entries.filter { isValidDisplayNode(it.value) }
            }
            ContainerCard(
                keyName = keyName,
                countBadge = "{${element.size}}",
                expanded = expanded,
                onToggle = { expanded = !expanded },
                isDark = isDark
            ) {
                validEntries.forEach { (k, v) ->
                    JsonNodeRenderer(keyName = k, element = v, isDark = isDark)
                }
            }
        }

        is JsonArray -> {
            val validItems = remember(element) {
                element.mapIndexedNotNull { idx, item ->
                    if (isValidDisplayNode(item)) idx to item else null
                }
            }
            var visibleLimit by remember(validItems.size) { mutableIntStateOf(ARRAY_PAGE_SIZE) }
            ContainerCard(
                keyName = keyName,
                countBadge = "[${element.size}]",
                expanded = expanded,
                onToggle = { expanded = !expanded },
                isDark = isDark
            ) {
                validItems.take(visibleLimit).forEach { (idx, child) ->
                    JsonNodeRenderer(keyName = "[$idx]", element = child, isDark = isDark)
                }
                if (validItems.size > visibleLimit) {
                    val remaining = validItems.size - visibleLimit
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
            .background(if (isDark) Color.White.copy(alpha = 0.04f) else Color.Black.copy(alpha = 0.02f))
            .border(
                width = 1.dp,
                color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f),
                shape = RoundedCornerShape(10.dp)
            )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Default.KeyboardArrowDown
                    else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = if (expanded) "折疊" else "展開",
                    tint = if (isDark) Color.White.copy(alpha = 0.70f) else Color.Black.copy(alpha = 0.75f),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = keyName,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = if (isDark) Color(0xFF93C5FD) else Color(0xFF1D4ED8)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = countBadge,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = if (isDark) Color.White.copy(alpha = 0.54f) else Color.Black.copy(alpha = 0.54f)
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
    val keyColor = if (isDark) Color(0xFFFDBA74) else Color(0xFFD97706)
    val stringColor = if (isDark) Color(0xFFA7F3D0) else Color(0xFF3730A3)
    val valueColor = when {
        primitive is JsonNull -> AppColors.textMuted(isDark)
        primitive.isString -> stringColor
        primitive.booleanOrNull != null -> if (isDark) Color(0xFFC4B5FD) else Color(0xFF6D28D9)
        primitive.longOrNull != null || primitive.doubleOrNull != null ->
            if (isDark) Color(0xFF86EFAC) else Color(0xFF15803D)
        else -> AppColors.textPrimary(isDark)
    }

    val isLongString = primitive.isString &&
        (primitive.content.contains('\n') || primitive.content.length > LONG_STRING_THRESHOLD)

    if (isLongString) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Text(
                text = "$keyName:",
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = keyColor
            )
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isDark) Color(0xFF1E1E1E) else Color(0xFFF8FAFC))
                    .border(
                        width = 1.dp,
                        color = if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(8.dp)
                    )
                    .padding(12.dp)
            ) {
                Text(
                    text = primitive.content,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp,
                    color = stringColor
                )
            }
        }
    } else {
        val displayValue = if (primitive.isString) "\"${primitive.content}\"" else primitive.content
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
            Text(
                text = "$keyName: ",
                fontFamily = FontFamily.Monospace,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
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
