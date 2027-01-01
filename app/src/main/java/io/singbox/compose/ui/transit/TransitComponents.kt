package io.singbox.compose.ui.transit

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.singbox.compose.ui.AppSemanticColors

/** 「线路」风格字族：使用系统默认字体，与中文字体统一观感。 */
internal val TransitFontFamily = FontFamily.Default

/** 「线路」风格的字号表：字号 / 行高 / 字重。正文不小于 13sp。 */
internal object TransitType {
    val StatusTitle = TextStyle(
        fontFamily = TransitFontFamily,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp,
    )
    val PageTitle = TextStyle(
        fontFamily = TransitFontFamily,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp,
    )
    val Rate = TextStyle(
        fontFamily = TransitFontFamily,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum",
    )
    val RateUnit = TextStyle(
        fontFamily = TransitFontFamily,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
    )
    val NodeName = TextStyle(
        fontFamily = TransitFontFamily,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Bold,
    )
    val Latency = TextStyle(
        fontFamily = TransitFontFamily,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum",
    )
    val ItemTitle = TextStyle(
        fontFamily = TransitFontFamily,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.SemiBold,
    )
    val SectionTitle = TextStyle(
        fontFamily = TransitFontFamily,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Bold,
    )
    val Action = TextStyle(
        fontFamily = TransitFontFamily,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
    )
    val Tabs = TextStyle(
        fontFamily = TransitFontFamily,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
    )
    val Body = TextStyle(
        fontFamily = TransitFontFamily,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
    )
    val Tab = TextStyle(
        fontFamily = TransitFontFamily,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.Medium,
    )
    val Button = TextStyle(
        fontFamily = TransitFontFamily,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Bold,
    )
    val Brand = TextStyle(
        fontFamily = TransitFontFamily,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.2.sp,
    )
}

/** 「线路」风格通用精细描边圆角卡片。 */
@Composable
internal fun TransitCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    backgroundColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = AppSemanticColors.line,
    borderWidth: Dp = 1.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        color = backgroundColor,
        border = BorderStroke(borderWidth, borderColor),
    ) {
        Column(content = content)
    }
}

internal data class TransitTabItem(
    val label: String,
    @DrawableRes val iconRes: Int,
)

/**
 * 「线路」风格的底部导航：贴底通栏、顶部 1dp 精细分隔线，高度 68dp；
 * 移除点击时的半透明水波纹遮罩，选中项图标后有 52 × 28dp 胶囊。
 */
@Composable
internal fun TransitBottomBar(
    items: List<TransitTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = AppSemanticColors
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(semantic.line),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { index, item ->
                    val active = index == selectedIndex
                    val interactionSource = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .selectable(
                                selected = active,
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Tab,
                                onClick = { onSelect(index) },
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 52.dp, height = 28.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) semantic.sageSoft else Color.Transparent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painterResource(item.iconRes),
                                contentDescription = null,
                                tint = if (active) semantic.sage else semantic.muted,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = item.label,
                            style = TransitType.Tab.copy(
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (active) semantic.ink else semantic.muted,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

internal data class TransitTabLabel(
    val id: String,
    val label: String,
)

/** 下划线标签栏：可横向滚动，选中项文字与底部 2.5dp 指示条为主色。 */
@Composable
internal fun TransitUnderlineTabs(
    tabs: List<TransitTabLabel>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = AppSemanticColors
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { index, tab ->
                val active = tab.id == selectedId
                val interactionSource = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .selectable(
                            selected = active,
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelect(tab.id) },
                        )
                        .padding(start = if (index == 0) 8.dp else 4.dp, end = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = tab.label,
                        modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 9.dp),
                        style = TransitType.Tabs.copy(
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (active) semantic.sky else semantic.ink2,
                        maxLines = 1,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                            .background(if (active) semantic.sky else Color.Transparent),
                    )
                }
            }
        }
        HorizontalDivider(color = semantic.line, thickness = 1.dp)
    }
}

/** 分段选择：内嵌浅底圆角胶囊容器，选中项为高对比度卡片滑块。 */
@Composable
internal fun <T> TransitSegmented(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val semantic = AppSemanticColors
    val containerShape = RoundedCornerShape(16.dp)
    val itemShape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(containerShape)
            .background(semantic.surface2)
            .border(1.dp, semantic.lineSoft, containerShape)
            .padding(4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (value, label) ->
            val active = value == selected
            val interactionSource = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(itemShape)
                    .background(if (active && enabled) MaterialTheme.colorScheme.surface else Color.Transparent)
                    .then(
                        if (active && enabled) {
                            Modifier.border(1.dp, semantic.line, itemShape)
                        } else {
                            Modifier
                        },
                    )
                    .selectable(
                        selected = active,
                        enabled = enabled,
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.RadioButton,
                        onClick = { onSelect(value) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = TransitType.Action.copy(
                        fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    color = when {
                        !enabled -> semantic.iconMuted
                        active -> semantic.sky
                        else -> semantic.ink2
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 列表行的统一骨架：左侧可选图标、标题和副标题、右侧操作区。 */
@Composable
internal fun TransitRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    titleColor: Color? = null,
    subtitleColor: Color? = null,
    titleMaxLines: Int = 2,
    leading: (@Composable () -> Unit)? = null,
    trailingSpacing: Dp = 12.dp,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    minHeight: Dp = 54.dp,
    horizontalPadding: Dp = 16.dp,
    enabled: Boolean = true,
    role: Role? = Role.Button,
    onClick: (() -> Unit)? = null,
) {
    val semantic = AppSemanticColors
    val base = modifier
        .fillMaxWidth()
        .heightIn(min = minHeight)
    val interactive = when {
        onClick == null -> base
        role != null -> base.clickable(enabled = enabled, role = role, onClick = onClick)
        else -> base.clickable(enabled = enabled, onClick = onClick)
    }
    Row(
        modifier = interactive.padding(horizontal = horizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = TransitType.ItemTitle,
                color = titleColor ?: semantic.ink,
                maxLines = titleMaxLines,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrEmpty()) {
                Text(
                    text = subtitle,
                    modifier = Modifier.padding(top = 2.dp),
                    style = TransitType.Body,
                    color = subtitleColor ?: semantic.ink2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(trailingSpacing))
            trailing()
        }
    }
}

/** 48dp 触控热区的精致轻描边圆形头部图标按钮。 */
@Composable
internal fun TransitHeaderIconButton(
    @DrawableRes iconRes: Int,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color? = null,
) {
    val semantic = AppSemanticColors
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, semantic.line, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(iconRes),
                contentDescription = contentDescription,
                tint = tint ?: if (enabled) semantic.ink2 else semantic.iconMuted,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** 精致轻描边胶囊文字按钮，最小 44dp 触控热区。 */
@Composable
internal fun TransitTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color? = null,
    backgroundColor: Color? = null,
    borderColor: Color? = null,
    @DrawableRes iconRes: Int? = null,
) {
    val semantic = AppSemanticColors
    val tint = when {
        !enabled -> semantic.iconMuted
        color != null -> color
        else -> semantic.sky
    }
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .clip(shape)
                .background(backgroundColor ?: MaterialTheme.colorScheme.surface)
                .border(1.dp, borderColor ?: semantic.line, shape)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (iconRes != null) {
                Icon(
                    painterResource(iconRes),
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = text,
                style = TransitType.Action.copy(fontWeight = FontWeight.Bold),
                color = tint,
                maxLines = 1,
            )
        }
    }
}
