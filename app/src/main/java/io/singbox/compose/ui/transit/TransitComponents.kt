package io.singbox.compose.ui.transit

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.singbox.compose.R
import io.singbox.compose.ui.AppSemanticColors

/** 「线路」风格的拉丁字母与数字字族：Overpass 可变字体，中文回退系统字体。 */
@OptIn(ExperimentalTextApi::class)
internal val TransitFontFamily = FontFamily(
    listOf(FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { weight ->
        Font(
            resId = R.font.overpass,
            weight = weight,
            variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
        )
    },
)

/** 「线路」风格的字号表：字号 / 行高 / 字重。正文不小于 13sp。 */
internal object TransitType {
    val StatusTitle = TextStyle(
        fontFamily = TransitFontFamily,
        fontSize = 30.sp,
        lineHeight = 38.sp,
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
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum",
    )
    val RateUnit = TextStyle(
        fontFamily = TransitFontFamily,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
    )
    val NodeName = TextStyle(
        fontFamily = TransitFontFamily,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Bold,
    )
    val Latency = TextStyle(
        fontFamily = TransitFontFamily,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum",
    )
    val ItemTitle = TextStyle(
        fontFamily = TransitFontFamily,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
    )
    val SectionTitle = TextStyle(
        fontFamily = TransitFontFamily,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Bold,
    )
    val Action = TextStyle(
        fontFamily = TransitFontFamily,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
    )
    val Tabs = TextStyle(
        fontFamily = TransitFontFamily,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
    )
    val Body = TextStyle(
        fontFamily = TransitFontFamily,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium,
    )
    val Tab = TextStyle(
        fontFamily = TransitFontFamily,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
    )
    val Button = TextStyle(
        fontFamily = TransitFontFamily,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Bold,
    )
    val Brand = TextStyle(
        fontFamily = TransitFontFamily,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.2.sp,
    )
}

internal data class TransitTabItem(
    val label: String,
    @DrawableRes val iconRes: Int,
)

/**
 * 「线路」风格的底部导航：贴底通栏、顶部 1dp 分隔线，图标下方是文字；
 * 选中项图标后有 56 × 30dp 的胶囊。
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
                    .height(80.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { index, item ->
                    val active = index == selectedIndex
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .selectable(
                                selected = active,
                                role = Role.Tab,
                                onClick = { onSelect(index) },
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 56.dp, height = 30.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(if (active) semantic.sageSoft else Color.Transparent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painterResource(item.iconRes),
                                contentDescription = null,
                                tint = if (active) semantic.sage else semantic.muted,
                                modifier = Modifier.size(22.dp),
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

/** 下划线标签栏：可横向滚动，选中项文字与底部 3dp 指示条为主色。 */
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
                Column(
                    modifier = Modifier
                        .selectable(
                            selected = active,
                            role = Role.Tab,
                            onClick = { onSelect(tab.id) },
                        )
                        .padding(start = if (index == 0) 8.dp else 4.dp, end = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = tab.label,
                        modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 10.dp),
                        style = TransitType.Tabs.copy(
                            fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                        ),
                        color = if (active) semantic.sky else semantic.ink2,
                        maxLines = 1,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                            .background(if (active) semantic.sky else Color.Transparent),
                    )
                }
            }
        }
        HorizontalDivider(color = semantic.line, thickness = 1.dp)
    }
}

/** 分段选择：圆角胶囊容器，选中项实底主色。 */
@Composable
internal fun <T> TransitSegmented(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val semantic = AppSemanticColors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (value, label) ->
            val active = value == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (active && enabled) semantic.sky else Color.Transparent)
                    .selectable(
                        selected = active,
                        enabled = enabled,
                        role = Role.RadioButton,
                        onClick = { onSelect(value) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = TransitType.Tabs.copy(
                        fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    color = when {
                        !enabled -> semantic.iconMuted
                        active -> semantic.onAccent
                        else -> semantic.ink2
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 通栏列表行的统一骨架：左侧可选图标、标题和副标题、右侧操作区。 */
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
    minHeight: Dp = 56.dp,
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
        modifier = interactive.padding(horizontal = 20.dp),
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

/** 48dp 触控的页面头部图标按钮。 */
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
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(iconRes),
            contentDescription = contentDescription,
            tint = tint ?: if (enabled) semantic.ink2 else semantic.iconMuted,
            modifier = Modifier.size(22.dp),
        )
    }
}

/** 文字按钮：主色 14sp 半粗体，最小 48dp 触控高度。 */
@Composable
internal fun TransitTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color? = null,
    @DrawableRes iconRes: Int? = null,
) {
    val semantic = AppSemanticColors
    val tint = when {
        !enabled -> semantic.iconMuted
        color != null -> color
        else -> semantic.sky
    }
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (iconRes != null) {
            Icon(
                painterResource(iconRes),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = TransitType.Action.copy(fontWeight = FontWeight.Bold),
            color = tint,
            maxLines = 1,
        )
    }
}
