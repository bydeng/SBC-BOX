package io.singbox.compose.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.singbox.compose.R
import io.singbox.compose.data.ThemeStyle
import java.util.Locale

enum class AppTone {
    OK,
    SKY,
    SAND,
    ROSE,
    ORANGE,
    ACCENT,
    GRAY,
}

@Composable
fun AppTone.background(): Color {
    val c = AppSemanticColors
    return when (this) {
        AppTone.OK -> c.okSoft
        AppTone.SKY -> c.skySoft
        AppTone.SAND -> c.sandSoft
        AppTone.ROSE -> c.roseSoft
        AppTone.ORANGE -> c.orangeSoft
        AppTone.ACCENT -> c.sageSoft
        AppTone.GRAY -> c.surface2
    }
}

@Composable
fun AppTone.foreground(): Color {
    val c = AppSemanticColors
    return when (this) {
        AppTone.OK -> c.ok
        AppTone.SKY -> c.skyInk
        AppTone.SAND -> c.sandInk
        AppTone.ROSE -> c.roseInk
        AppTone.ORANGE -> c.orangeInk
        AppTone.ACCENT -> c.onAccentSoft
        AppTone.GRAY -> c.muted
    }
}

@Composable
fun appGradientBrush(): Brush = Brush.linearGradient(
    colors = listOf(AppSemanticColors.accentStart, AppSemanticColors.accentEnd),
)

@Composable
fun BrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    corner: Dp = 12.dp,
    fontSize: TextUnit = 21.sp,
) {
    val semantic = AppSemanticColors
    val handmade = LocalThemeStyle.current == ThemeStyle.HANDMADE
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(appGradientBrush()),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "S",
            color = semantic.onAccent,
            style = TextStyle(
                fontSize = fontSize,
                lineHeight = fontSize,
                fontWeight = if (handmade) FontWeight.SemiBold else FontWeight.ExtraBold,
                letterSpacing = (-0.5).sp,
                fontFamily = if (handmade) FontFamily.Serif else FontFamily.Default,
            ),
        )
    }
}

@Composable
fun BrandHeader(
    title: String,
    eyebrow: String,
    modifier: Modifier = Modifier,
    onMore: (() -> Unit)? = null,
    @DrawableRes actionIconRes: Int = R.drawable.ic_sync,
    actionDescription: String = "更多",
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrandMark()
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 10.dp),
        ) {
            Text(
                text = title,
                style = handmadeTitle(
                    MaterialTheme.typography.titleLarge.copy(
                        fontSize = 19.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.3.sp,
                    ),
                ),
                color = AppSemanticColors.ink,
            )
            Text(
                text = eyebrow,
                modifier = Modifier.padding(top = 3.dp),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    lineHeight = 12.sp,
                    letterSpacing = 0.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = AppSemanticColors.muted,
            )
        }
        if (onMore != null) {
            HeaderIconButton(
                onClick = onMore,
                iconRes = actionIconRes,
                contentDescription = actionDescription,
            )
        }
    }
}

@Composable
fun ScreenHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    leading: @Composable (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.size(10.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = handmadeTitle(
                    MaterialTheme.typography.titleLarge.copy(
                        fontSize = 27.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.6).sp,
                    ),
                ),
                color = AppSemanticColors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                modifier = Modifier.padding(top = 3.dp),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                    letterSpacing = 0.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = AppSemanticColors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = actions,
        )
    }
}

@Composable
fun HeaderIconButton(
    onClick: () -> Unit,
    @DrawableRes iconRes: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true,
) {
    val semantic = AppSemanticColors
    val shape = if (LocalThemeStyle.current == ThemeStyle.HANDMADE) {
        RoundedCornerShape(13.dp)
    } else {
        CircleShape
    }
    val background = when {
        !enabled -> semantic.surface2
        destructive -> semantic.roseSoft
        primary -> null
        else -> MaterialTheme.colorScheme.surface
    }
    val content = when {
        !enabled -> semantic.iconMuted.copy(alpha = 0.6f)
        destructive -> semantic.roseInk
        primary -> semantic.onAccent
        else -> semantic.ink
    }
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(shape)
            .then(
                if (primary && enabled) {
                    Modifier.background(appGradientBrush())
                } else {
                    Modifier.background(background ?: Color.Transparent)
                },
            )
            .then(
                if (primary || !enabled) {
                    Modifier
                } else {
                    Modifier.border(
                        1.dp,
                        if (destructive) semantic.roseLine else semantic.cardBorderStrong,
                        shape,
                    )
                },
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(iconRes),
            contentDescription = contentDescription,
            tint = content,
            modifier = Modifier.size(17.dp),
        )
    }
}

@Composable
fun HeaderCapsuleButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    primary: Boolean = false,
    destructive: Boolean = false,
    @DrawableRes iconRes: Int? = null,
) {
    val semantic = AppSemanticColors
    val shape = if (LocalThemeStyle.current == ThemeStyle.HANDMADE) {
        RoundedCornerShape(14.dp)
    } else {
        RoundedCornerShape(50)
    }
    val background: Brush? = when {
        !enabled -> null
        primary -> appGradientBrush()
        else -> null
    }
    val container = when {
        !enabled -> semantic.surface2
        destructive -> semantic.roseSoft
        primary -> Color.Transparent
        else -> MaterialTheme.colorScheme.surface
    }
    val content = when {
        !enabled -> semantic.iconMuted.copy(alpha = 0.65f)
        destructive -> semantic.roseInk
        primary -> semantic.onAccent
        else -> semantic.ink
    }
    Row(
        modifier = Modifier
            .height(34.dp)
            .clip(shape)
            .then(
                if (background != null) Modifier.background(background) else Modifier.background(container),
            )
            .then(
                if (primary || !enabled) {
                    Modifier
                } else {
                    Modifier.border(
                        1.dp,
                        if (destructive) semantic.roseLine else semantic.lineSoft,
                        shape,
                    )
                },
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (iconRes != null) {
            Icon(
                painterResource(iconRes),
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.size(5.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = content,
            maxLines = 1,
        )
    }
}

@Composable
fun MorandiSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val semantic = AppSemanticColors
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = semantic.toggleKnob,
            checkedTrackColor = semantic.toggleOn,
            checkedBorderColor = semantic.toggleOn,
            uncheckedThumbColor = if (enabled) MaterialTheme.colorScheme.surface else semantic.iconMuted,
            uncheckedTrackColor = semantic.surface3,
            uncheckedBorderColor = semantic.line,
            disabledCheckedTrackColor = semantic.toggleOn.copy(alpha = 0.4f),
            disabledUncheckedTrackColor = semantic.surface3.copy(alpha = 0.6f),
        ),
    )
}

@Composable
fun SectionHeading(
    text: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(width = 4.dp, height = 12.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(accent),
        )
        Spacer(Modifier.size(6.dp))
        Text(
            text = text,
            style = handmadeTitle(
                MaterialTheme.typography.labelLarge.copy(
                    fontSize = 12.5.sp,
                    lineHeight = 16.sp,
                    letterSpacing = 0.sp,
                    fontWeight = FontWeight.ExtraBold,
                ),
            ),
            color = AppSemanticColors.ink2,
        )
    }
}

@Composable
fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SectionHeading(
            text = text,
            accent = AppSemanticColors.accentStrong,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

@Composable
fun SectionChip(
    text: String,
    modifier: Modifier = Modifier,
    tone: AppTone = AppTone.SKY,
) {
    val background = when (tone) {
        AppTone.OK -> AppSemanticColors.okSoft
        AppTone.SKY -> AppSemanticColors.skySoft
        else -> tone.background()
    }
    val content = when (tone) {
        AppTone.OK -> AppSemanticColors.ok
        AppTone.SKY -> AppSemanticColors.onAccentSoft
        else -> tone.foreground()
    }
    Row(
        modifier = modifier
            .height(22.dp)
            .clip(RoundedCornerShape(50))
            .background(background)
            .then(
                if (tone == AppTone.SKY) {
                    Modifier.border(1.dp, AppSemanticColors.skyLine, RoundedCornerShape(50))
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.sp,
            ),
            color = content,
            maxLines = 1,
        )
    }
}

@Composable
fun ToneTile(
    tone: AppTone,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
    corner: Dp = 10.dp,
    @DrawableRes iconRes: Int? = null,
    label: String? = null,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(tone.background()),
        contentAlignment = Alignment.Center,
    ) {
        when {
            iconRes != null -> Icon(
                painterResource(iconRes),
                contentDescription = null,
                tint = tone.foreground(),
                modifier = Modifier.size(size * 0.5f),
            )
            label != null -> Text(
                label,
                color = tone.foreground(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    letterSpacing = 0.2.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
fun MiniBadge(
    tint: Color,
    background: Color,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    label: String? = null,
    size: Dp = 30.dp,
    corner: Dp = AppDimens.BadgeCorner,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        if (iconRes != null) {
            Icon(
                painterResource(iconRes),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(size * 0.55f),
            )
        } else if (!label.isNullOrBlank()) {
            Text(
                label,
                color = tint,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun SoftIconButton(
    onClick: () -> Unit,
    @DrawableRes iconRes: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
) {
    val semantic = AppSemanticColors
    val shape = RoundedCornerShape(
        if (LocalThemeStyle.current == ThemeStyle.HANDMADE) 14.dp else AppDimens.ChipCorner,
    )
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(shape)
            .then(
                if (primary && enabled) {
                    Modifier.background(appGradientBrush())
                } else {
                    Modifier.background(
                        if (enabled) MaterialTheme.colorScheme.surface else semantic.surface2,
                    )
                },
            )
            .then(
                if (primary || !enabled) {
                    Modifier
                } else {
                    Modifier.border(1.dp, semantic.lineSoft, shape)
                },
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(iconRes),
            contentDescription = contentDescription,
            tint = when {
                !enabled -> semantic.iconMuted.copy(alpha = 0.6f)
                primary -> semantic.onAccent
                else -> semantic.ink
            },
            modifier = Modifier.size(19.dp),
        )
    }
}

@Composable
fun GroupedCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val semantic = AppSemanticColors
    val dark = LocalIsDarkTheme.current
    val handmade = LocalThemeStyle.current == ThemeStyle.HANDMADE
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (handmade && !dark) 16.dp else 20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = when {
            dark -> 0.dp
            handmade -> 2.dp
            else -> 1.dp
        },
        border = BorderStroke(1.dp, semantic.cardBorder(dark)),
    ) {
        Column(content = content)
    }
}

@Composable
fun CompactSettingRow(
    @DrawableRes iconRes: Int? = null,
    iconTint: Color,
    title: String,
    value: String? = null,
    modifier: Modifier = Modifier,
    iconBackground: Color? = null,
    trailing: @Composable (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val semantic = AppSemanticColors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(45.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiniBadge(
            tint = iconTint,
            background = iconBackground ?: iconTint.copy(alpha = 0.13f),
            iconRes = iconRes,
            size = 30.dp,
            corner = 10.dp,
        )
        Text(
            title,
            modifier = Modifier
                .weight(1f)
                .padding(start = 10.dp),
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 13.sp,
                lineHeight = 17.sp,
                letterSpacing = (-0.1).sp,
            ),
            color = semantic.ink,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!value.isNullOrBlank()) {
            Text(
                value,
                modifier = Modifier.padding(start = 8.dp),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                ),
                color = semantic.muted,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        when {
            trailing != null -> {
                Spacer(Modifier.size(8.dp))
                trailing()
            }
            onClick != null -> {
                Spacer(Modifier.size(4.dp))
                Icon(
                    painterResource(R.drawable.ic_arrow_forward),
                    contentDescription = null,
                    tint = semantic.iconMuted,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

data class SegmentOption<T>(
    val value: T,
    val label: String,
    @DrawableRes val iconRes: Int? = null,
)

@Composable
fun <T> SegmentedTabs(
    options: List<SegmentOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 38.dp,
    corner: Dp = 13.dp,
) {
    val semantic = AppSemanticColors
    val containerShape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(containerShape)
            .background(semantic.surface2)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEach { option ->
            val active = option.value == selected
            val itemShape = RoundedCornerShape(corner)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(height)
                    .clip(itemShape)
                    .then(
                        if (active) {
                            Modifier.background(appGradientBrush())
                        } else {
                            Modifier
                        },
                    )
                    .clickable { onSelect(option.value) },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (option.iconRes != null) {
                    Icon(
                        painterResource(option.iconRes),
                        contentDescription = null,
                        tint = if (active) semantic.onAccent else semantic.muted,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.size(5.dp))
                }
                Text(
                    option.label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        letterSpacing = 0.sp,
                    ),
                    color = if (active) semantic.onAccent else semantic.muted,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun UnifiedDialog(
    title: String,
    onDismissRequest: () -> Unit,
    confirmText: String = "完成",
    confirmEnabled: Boolean = true,
    contentScrollable: Boolean = false,
    onConfirm: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val semantic = AppSemanticColors
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, semantic.cardBorder(LocalIsDarkTheme.current)),
            shadowElevation = 10.dp,
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SoftIconButton(
                        onClick = onDismissRequest,
                        iconRes = R.drawable.ic_close,
                        contentDescription = "关闭",
                    )
                    Text(
                        title,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 10.dp),
                        style = handmadeTitle(
                            MaterialTheme.typography.titleLarge.copy(
                                fontSize = 20.sp,
                                lineHeight = 24.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        ),
                        color = semantic.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    HeaderCapsuleButton(
                        text = confirmText,
                        onClick = onConfirm,
                        enabled = confirmEnabled,
                        primary = true,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (contentScrollable) {
                                Modifier
                                    .weight(1f, fill = false)
                                    .verticalScroll(rememberScrollState())
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
fun SecondaryDialog(
    title: String,
    onDismissRequest: () -> Unit,
    infoText: String? = null,
    confirmText: String? = "完成",
    confirmEnabled: Boolean = true,
    backEnabled: Boolean = true,
    contentScrollable: Boolean = false,
    onConfirm: (() -> Unit)? = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    var showInfo by remember { mutableStateOf(false) }
    val semantic = AppSemanticColors
    Dialog(
        onDismissRequest = {
            if (backEnabled) onDismissRequest()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .imePadding()
                    .padding(horizontal = AppDimens.ScreenHorizontal)
                    .padding(bottom = 18.dp),
            ) {
                Spacer(Modifier.height(9.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SoftIconButton(
                        onClick = { if (backEnabled) onDismissRequest() },
                        iconRes = R.drawable.ic_arrow_back,
                        contentDescription = "返回",
                    )
                    Text(
                        title,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 10.dp),
                        style = handmadeTitle(
                            MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 24.sp,
                                lineHeight = 30.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.4).sp,
                            ),
                        ),
                        color = semantic.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (infoText != null) {
                        HeaderCapsuleButton(
                            text = "说明",
                            onClick = { showInfo = true },
                        )
                    }
                    if (confirmText != null && onConfirm != null) {
                        Spacer(Modifier.size(6.dp))
                        HeaderCapsuleButton(
                            text = confirmText,
                            onClick = onConfirm,
                            enabled = confirmEnabled,
                            primary = true,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .then(
                            if (contentScrollable) {
                                Modifier.verticalScroll(rememberScrollState())
                            } else {
                                Modifier
                            },
                        ),
                    content = content,
                )
            }
        }
    }
    if (showInfo && infoText != null) {
        UnifiedDialog(
            title = "说明",
            onDismissRequest = { showInfo = false },
            confirmText = "知道了",
            onConfirm = { showInfo = false },
        ) {
            Text(
                infoText,
                style = MaterialTheme.typography.bodyMedium,
                color = semantic.muted,
            )
        }
    }
}

fun formatRate(value: Long): String {
    if (value < 1024) return "$value B/s"
    val kb = value / 1024.0
    if (kb < 1024) return String.format(Locale.getDefault(), "%.1f KB/s", kb)
    return String.format(Locale.getDefault(), "%.1f MB/s", kb / 1024.0)
}

fun formatRateParts(value: Long): Pair<String, String> {
    if (value < 1024) return value.toString() to "B/s"
    val kb = value / 1024.0
    if (kb < 1024) return String.format(Locale.getDefault(), "%.1f", kb) to "KB/s"
    return String.format(Locale.getDefault(), "%.1f", kb / 1024.0) to "MB/s"
}

fun formatTraffic(value: Long): String {
    if (value < 1024) return "$value B"
    val kb = value / 1024.0
    if (kb < 1024) return String.format(Locale.getDefault(), "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format(Locale.getDefault(), "%.1f MB", mb)
    return String.format(Locale.getDefault(), "%.2f GB", mb / 1024.0)
}
