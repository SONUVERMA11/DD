package com.sonu.dd.core.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonu.dd.core.ui.theme.DDShapes
import com.sonu.dd.core.ui.theme.DDThemeColors

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// Interaction
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

/** Returns a function that plays a light "tick" haptic, like iOS selection feedback. */
@Composable
fun rememberHaptic(): () -> Unit {
    val view = LocalView.current
    return remember(view) { { view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK) } }
}

/**
 * Click with a gentle press-scale and a haptic tick instead of a ripple.
 * This is the one touch feedback used across the app, so everything feels the same.
 */
fun Modifier.pressable(
    enabled: Boolean = true,
    scaleDown: Float = 0.97f,
    haptic: Boolean = true,
    onClick: () -> Unit,
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed && enabled) scaleDown else 1f,
        spring(stiffness = 700f, dampingRatio = 0.75f), label = "press",
    )
    val view = LocalView.current
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = interaction, indication = null, enabled = enabled) {
            if (haptic) view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
            onClick()
        }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// Headers
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

/** iOS-style large title with an optional one-line subtitle and trailing actions. */
@Composable
fun LargeTitle(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    subtitleColor: Color? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val colors = DDThemeColors.current
    Row(
        modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.displaySmall, color = colors.onBackground)
            if (subtitle != null) {
                Text(
                    subtitle, style = MaterialTheme.typography.bodyMedium,
                    color = subtitleColor ?: colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing()
    }
}

/** Small uppercase label above a group, like iOS section headers. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    val colors = DDThemeColors.current
    Row(
        modifier.fillMaxWidth().padding(start = 32.dp, end = 20.dp, top = 22.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text.uppercase(), style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.8.sp),
            color = colors.textTertiary, modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// Surfaces
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

/** A card with a hairline border; the basic container for everything. */
@Composable
fun DDCard(
    modifier: Modifier = Modifier,
    shape: Shape = DDShapes.card,
    color: Color? = null,
    border: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = DDThemeColors.current
    Column(
        modifier
            .then(if (onClick != null) Modifier.pressable(onClick = onClick) else Modifier)
            .clip(shape)
            .background(color ?: colors.surface)
            .then(if (border) Modifier.border(1.dp, colors.cardBorder, shape) else Modifier),
        content = content,
    )
}

/** Hero card with a soft two-tone gradient wash of the accent colors. */
@Composable
fun GradientCard(
    modifier: Modifier = Modifier,
    shape: Shape = DDShapes.hero,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = DDThemeColors.current
    val wash = if (colors.isDark) 0.22f else 0.14f
    Box(
        modifier.clip(shape)
            .background(colors.surface)
            .background(
                Brush.linearGradient(
                    listOf(colors.accent.copy(alpha = wash), Color.Transparent, colors.accentSecondary.copy(alpha = wash * 0.7f)),
                    start = Offset(0f, 0f), end = Offset(900f, 700f),
                ),
            )
            .border(1.dp, colors.cardBorder, shape),
        content = content,
    )
}

/**
 * Grouped list container (iOS "inset grouped"). Rows inside draw their own
 * separators; the last row should pass `divider = false`.
 */
@Composable
fun InsetGroup(
    modifier: Modifier = Modifier,
    header: String? = null,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = DDThemeColors.current
    Column(modifier.fillMaxWidth()) {
        if (header != null) SectionLabel(header)
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(DDShapes.group)
                .background(colors.surface).border(1.dp, colors.cardBorder, DDShapes.group),
            content = content,
        )
        if (footer != null) {
            Text(
                footer, style = MaterialTheme.typography.bodySmall, color = colors.textTertiary,
                modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp),
            )
        }
    }
}

/** Colored rounded square with a white glyph, like the icons in iOS Settings. */
@Composable
fun IconTile(icon: ImageVector, tint: Color, modifier: Modifier = Modifier, size: Dp = 32.dp, corner: Dp = 9.dp) {
    Box(
        modifier.size(size).clip(RoundedCornerShape(corner))
            .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.95f), tint))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * 0.58f))
    }
}

/** Row inside an [InsetGroup]: leading tile, title/subtitle, trailing content or chevron. */
@Composable
fun InsetRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = DDThemeColors.current.accent,
    onClick: (() -> Unit)? = null,
    divider: Boolean = true,
    titleColor: Color? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = DDThemeColors.current
    val view = LocalView.current
    Column {
        Row(
            Modifier.fillMaxWidth()
                .then(
                    if (onClick != null) Modifier.clickable {
                        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); onClick()
                    } else Modifier,
                )
                .padding(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                IconTile(icon, iconTint)
                Spacer(Modifier.width(14.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = titleColor ?: colors.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textTertiary, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.width(10.dp))
            when {
                trailing != null -> trailing()
                onClick != null -> Icon(Icons.Rounded.ChevronRight, null, tint = colors.textTertiary, modifier = Modifier.size(22.dp))
            }
        }
        if (divider) GroupDivider(indent = if (icon != null) 62.dp else 16.dp)
    }
}

@Composable
fun GroupDivider(indent: Dp = 16.dp) {
    HorizontalDivider(Modifier.padding(start = indent), thickness = 0.8.dp, color = DDThemeColors.current.separator)
}

/** Toggle row inside an [InsetGroup] with an iOS-green switch. */
@Composable
fun ToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector? = null,
    iconTint: Color = DDThemeColors.current.accent,
    divider: Boolean = true,
) {
    val colors = DDThemeColors.current
    val haptic = rememberHaptic()
    InsetRow(
        title = title, subtitle = subtitle, icon = icon, iconTint = iconTint, divider = divider,
        onClick = { onCheckedChange(!checked) },
        trailing = {
            Switch(
                checked = checked, onCheckedChange = { haptic(); onCheckedChange(it) },
                colors = SwitchDefaults.colors(
                    checkedTrackColor = colors.success, checkedThumbColor = Color.White,
                    checkedBorderColor = Color.Transparent,
                    uncheckedTrackColor = colors.surfaceVariant, uncheckedThumbColor = colors.textSecondary,
                    uncheckedBorderColor = Color.Transparent,
                ),
            )
        },
    )
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// Controls
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

/** iOS segmented control with a sliding thumb. */
@Composable
fun SegmentedControl(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = DDThemeColors.current
    val haptic = rememberHaptic()
    BoxWithConstraints(
        modifier.fillMaxWidth().height(38.dp).clip(RoundedCornerShape(11.dp)).background(colors.surfaceVariant).padding(2.dp),
    ) {
        val segment = (maxWidth - 4.dp) / options.size
        val offset by animateDpAsState(segment * selected, spring(stiffness = 500f, dampingRatio = 0.85f), label = "seg")
        Box(
            Modifier.offset(x = offset).width(segment).fillMaxSize().clip(RoundedCornerShape(9.dp))
                .background(if (colors.isDark) colors.surfaceElevated.copy(alpha = 0.9f).compositeOverWhite(0.08f) else colors.surface)
                .border(0.5.dp, colors.cardBorder, RoundedCornerShape(9.dp)),
        )
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, label ->
                val color by animateColorAsState(if (i == selected) colors.onSurface else colors.textSecondary, label = "segc")
                Box(
                    Modifier.weight(1f).fillMaxSize().clickable(
                        interactionSource = remember { MutableInteractionSource() }, indication = null,
                    ) { if (i != selected) { haptic(); onSelect(i) } },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label, style = MaterialTheme.typography.labelLarge, color = color,
                        fontWeight = if (i == selected) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun Color.compositeOverWhite(amount: Float): Color =
    Color(
        red = red + (1f - red) * amount, green = green + (1f - green) * amount,
        blue = blue + (1f - blue) * amount, alpha = 1f,
    )

/** Filled accent button, 52dp tall, with optional icon and loading spinner. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
    color: Color? = null,
) {
    val colors = DDThemeColors.current
    val bg = color ?: colors.accent
    Box(
        modifier.height(52.dp).clip(DDShapes.button)
            .background(if (enabled) bg else bg.copy(alpha = 0.4f))
            .pressable(enabled = enabled && !loading, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = colors.onAccent)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 20.dp)) {
                if (icon != null) {
                    Icon(icon, null, tint = colors.onAccent, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
                }
                Text(text, style = MaterialTheme.typography.labelLarge, color = colors.onAccent, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Tinted (soft) button for secondary actions. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tint: Color? = null,
    enabled: Boolean = true,
) {
    val colors = DDThemeColors.current
    val c = tint ?: colors.accent
    Box(
        modifier.height(48.dp).clip(DDShapes.button).background(c.copy(alpha = if (colors.isDark) 0.16f else 0.12f))
            .pressable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp)) {
            if (icon != null) { Icon(icon, null, tint = c, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)) }
            Text(text, style = MaterialTheme.typography.labelLarge, color = c, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Round icon button on a soft tinted disc. */
@Composable
fun SoftIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = DDThemeColors.current.accent,
    size: Dp = 40.dp,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val colors = DDThemeColors.current
    Box(
        modifier.size(size).clip(DDShapes.pill).background(tint.copy(alpha = if (colors.isDark) 0.16f else 0.12f))
            .pressable(enabled = enabled && !loading, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) CircularProgressIndicator(Modifier.size(size * 0.45f), strokeWidth = 2.dp, color = tint)
        else Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(size * 0.5f))
    }
}

/** Small capsule label: "1080p", "177 seeds", a source name. */
@Composable
fun Pill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    filled: Boolean = false,
) {
    val colors = DDThemeColors.current
    Row(
        modifier.clip(DDShapes.pill)
            .background(if (filled) color else color.copy(alpha = if (colors.isDark) 0.16f else 0.12f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (filled) Color.White else color, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(3.dp))
        }
        Text(
            text, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold,
            color = if (filled) Color.White else color, maxLines = 1,
        )
    }
}

/** Selectable filter chip. */
@Composable
fun DDChip(text: String, selected: Boolean, onClick: () -> Unit, icon: ImageVector? = null) {
    val colors = DDThemeColors.current
    val bg by animateColorAsState(if (selected) colors.accent else colors.surface, label = "chipbg")
    val fg by animateColorAsState(if (selected) colors.onAccent else colors.onSurface, label = "chipfg")
    Row(
        Modifier.clip(DDShapes.pill).background(bg)
            .border(1.dp, if (selected) Color.Transparent else colors.cardBorder, DDShapes.pill)
            .pressable(onClick = onClick).padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = fg, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(5.dp)) }
        Text(text, style = MaterialTheme.typography.labelMedium, color = fg, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// Feedback
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

/** Circular progress with content (e.g. the percentage) in the middle. */
@Composable
fun ProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    stroke: Dp = 4.dp,
    color: Color = DDThemeColors.current.accent,
    track: Color = DDThemeColors.current.surfaceVariant,
    indeterminate: Boolean = false,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), tween(500), label = "ring")
    val spin = rememberInfiniteTransition(label = "spin")
    val angle by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(1100)), label = "spinA")
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = stroke.toPx()
            val inset = sw / 2
            val arcSize = Size(this.size.width - sw, this.size.height - sw)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(sw, cap = StrokeCap.Round))
            if (indeterminate) {
                drawArc(color, angle, 90f, false, Offset(inset, inset), arcSize, style = Stroke(sw, cap = StrokeCap.Round))
            } else if (animated > 0f) {
                drawArc(color, -90f, 360f * animated, false, Offset(inset, inset), arcSize, style = Stroke(sw, cap = StrokeCap.Round))
            }
        }
        content()
    }
}

/** Centered illustration-free empty state with a tinted icon disc. */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = DDThemeColors.current
    Box(modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 40.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(84.dp).clip(DDShapes.pill)
                    .background(Brush.linearGradient(listOf(colors.accent.copy(alpha = 0.22f), colors.accentSecondary.copy(alpha = 0.12f)))),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, null, tint = colors.accent, modifier = Modifier.size(38.dp)) }
            Spacer(Modifier.height(18.dp))
            Text(title, style = MaterialTheme.typography.headlineSmall, color = colors.onBackground)
            Spacer(Modifier.height(6.dp))
            Text(
                body, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            if (action != null && onAction != null) {
                Spacer(Modifier.height(22.dp))
                PrimaryButton(action, onAction, Modifier.width(200.dp))
            }
        }
    }
}

/** Shimmering placeholder block. */
@Composable
fun ShimmerBox(modifier: Modifier = Modifier, shape: Shape = DDShapes.card) {
    val colors = DDThemeColors.current
    val transition = rememberInfiniteTransition(label = "shimmer")
    val x by transition.animateFloat(-400f, 1400f, infiniteRepeatable(tween(1200), RepeatMode.Restart), label = "shimmerX")
    val brush = Brush.linearGradient(
        listOf(colors.surface, colors.surfaceVariant.copy(alpha = 0.7f), colors.surface),
        start = Offset(x, 0f), end = Offset(x + 400f, 0f),
    )
    Box(modifier.clip(shape).background(brush))
}
