package com.gbz.os.core.designsystem

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gbz.os.R

/** Press-scale micro-interaction + haptics + visible focus ring. Minimum touch target is the caller's responsibility (48dp). */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.bounceClick(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    role: Role? = Role.Button,
    haptic: Boolean = true,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val motion = LocalMotion.current
    val haptics = LocalHaptics.current
    val palette = LocalGbz.current
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed && motion.enabled) 0.93f else 1f,
        animationSpec = tween(motion.duration(GbzMotion.FAST), easing = GbzMotion.Standard),
        label = "press",
    )
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .onFocusChanged { focused = it.isFocused }
        .border(
            width = if (focused) GbzBorder.focus else 0.dp,
            color = if (focused) palette.highlight else Color.Transparent,
            shape = RoundedCornerShape(GbzRadius.md),
        )
        .combinedClickable(
            interactionSource = source,
            indication = null,
            role = role,
            onClickLabel = onClickLabel,
            onClick = {
                if (haptic) haptics.tick()
                onClick()
            },
            onLongClick = onLongClick?.let { lc ->
                {
                    haptics.heavy()
                    lc()
                }
            },
        )
}

@Composable
fun GbzBackdrop(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val p = LocalGbz.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(p.background, p.backgroundAlt, p.background))),
        content = content,
    )
}

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(GbzRadius.lg),
    highlight: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    contentPadding: Dp = GbzSpacing.lg,
    content: @Composable BoxScope.() -> Unit,
) {
    val p = LocalGbz.current
    val fill = if (highlight) {
        Brush.linearGradient(listOf(p.accent.copy(alpha = 0.32f), p.accent2.copy(alpha = 0.16f)))
    } else {
        Brush.linearGradient(listOf(p.glass, p.glass.copy(alpha = p.glass.alpha * 0.6f)))
    }
    val base = modifier
        .clip(shape)
        .background(fill)
        .border(BorderStroke(GbzBorder.hairline, if (highlight) p.accent.copy(alpha = 0.6f) else p.border), shape)
    val clickable = if (onClick != null) base.bounceClick(onClick, onLongClick, onClickLabel) else base
    Box(modifier = clickable.padding(contentPadding), content = content)
}

@Composable
fun GbzScreen(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    val p = LocalGbz.current
    GbzBackdrop {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = GbzSpacing.sm, vertical = GbzSpacing.xs).heightIn(min = 56.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back), tint = p.textPrimary)
                    }
                } else {
                    Spacer(Modifier.width(GbzSpacing.lg))
                }
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    color = p.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                actions()
            }
            Box(modifier.weight(1f).fillMaxWidth().navigationBarsPadding().imePadding(), content = content)
        }
    }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = LocalGbz.current.highlight,
        modifier = modifier.padding(top = GbzSpacing.lg, bottom = GbzSpacing.sm).semantics { heading() },
    )
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    val p = LocalGbz.current
    val brush = Brush.horizontalGradient(listOf(p.accent, p.accent2))
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(GbzRadius.md))
            .background(if (enabled) brush else Brush.horizontalGradient(listOf(p.glass, p.glass)))
            .then(if (enabled) Modifier.bounceClick(onClick) else Modifier)
            .padding(horizontal = GbzSpacing.xl, vertical = GbzSpacing.md),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(GbzIconSize.sm))
            Spacer(Modifier.width(GbzSpacing.sm))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (enabled) Color.White else p.textSecondary, textAlign = TextAlign.Center)
    }
}

@Composable
fun GhostButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val p = LocalGbz.current
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(GbzRadius.md))
            .border(GbzBorder.hairline, p.border, RoundedCornerShape(GbzRadius.md))
            .bounceClick(onClick)
            .padding(horizontal = GbzSpacing.lg, vertical = GbzSpacing.md),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = p.textPrimary, modifier = Modifier.size(GbzIconSize.sm))
            Spacer(Modifier.width(GbzSpacing.sm))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = p.textPrimary, textAlign = TextAlign.Center)
    }
}

@Composable
fun GbzChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val p = LocalGbz.current
    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(shape)
            .background(if (selected) p.accent.copy(alpha = 0.28f) else p.glass)
            .border(GbzBorder.hairline, if (selected) p.accent else p.border, shape)
            .bounceClick(onClick, role = Role.Tab)
            .padding(horizontal = GbzSpacing.lg, vertical = GbzSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (selected) p.textPrimary else p.textSecondary, modifier = Modifier.size(GbzIconSize.sm))
            Spacer(Modifier.width(GbzSpacing.xs))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (selected) p.textPrimary else p.textSecondary, maxLines = 1)
    }
}

@Composable
fun ToggleRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalGbz.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(GbzRadius.md))
            .bounceClick({ onChange(!checked) }, role = Role.Switch)
            .padding(vertical = GbzSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
        }
        Spacer(Modifier.width(GbzSpacing.md))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(checkedTrackColor = p.accent, checkedThumbColor = Color.White),
        )
    }
}

@Composable
fun GbzSlider(label: String, value: Float, onChange: (Float) -> Unit, range: ClosedFloatingPointRange<Float> = 0f..1f, valueText: String? = null, onFinished: (() -> Unit)? = null) {
    val p = LocalGbz.current
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = p.textPrimary)
            if (valueText != null) Text(valueText, style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            onValueChangeFinished = onFinished,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = p.highlight, activeTrackColor = p.accent, inactiveTrackColor = p.glass),
            modifier = Modifier.semantics { contentDescription = label },
        )
    }
}

@Composable
fun GbzTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    singleLine: Boolean = true,
    imeAction: ImeAction = ImeAction.Search,
    onImeAction: (() -> Unit)? = null,
    minLines: Int = 1,
) {
    val p = LocalGbz.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, color = p.textSecondary) },
        leadingIcon = leadingIcon?.let { { Icon(it, null, tint = p.textSecondary) } },
        singleLine = singleLine,
        minLines = minLines,
        shape = RoundedCornerShape(GbzRadius.md),
        keyboardOptions = KeyboardOptions(imeAction = imeAction),
        keyboardActions = KeyboardActions(onAny = { onImeAction?.invoke() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = p.textPrimary, unfocusedTextColor = p.textPrimary,
            focusedBorderColor = p.accent, unfocusedBorderColor = p.border,
            focusedContainerColor = p.glass, unfocusedContainerColor = p.glass,
            cursorColor = p.highlight,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier, actionText: String? = null, onAction: (() -> Unit)? = null) {
    val p = LocalGbz.current
    Column(
        modifier.fillMaxWidth().padding(GbzSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = p.accent, modifier = Modifier.size(GbzIconSize.lg))
        Spacer(Modifier.height(GbzSpacing.md))
        Text(title, style = MaterialTheme.typography.titleMedium, color = p.textPrimary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(GbzSpacing.xs))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = p.textSecondary, textAlign = TextAlign.Center)
        if (actionText != null && onAction != null) {
            Spacer(Modifier.height(GbzSpacing.lg))
            GhostButton(actionText, onAction)
        }
    }
}

@Composable
fun LoadingState(text: String = "Loading…", modifier: Modifier = Modifier) {
    val p = LocalGbz.current
    Column(modifier.fillMaxWidth().padding(GbzSpacing.xl), horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(color = p.accent, strokeWidth = 3.dp, modifier = Modifier.size(32.dp))
        Spacer(Modifier.height(GbzSpacing.md))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
    }
}

@Composable
fun ErrorState(message: String, onRetry: (() -> Unit)?, modifier: Modifier = Modifier) {
    EmptyState(
        icon = Icons.Rounded.ErrorOutline,
        title = stringResource(R.string.error_generic),
        body = message,
        modifier = modifier,
        actionText = if (onRetry != null) stringResource(R.string.action_retry) else null,
        onAction = onRetry,
    )
}

@Composable
fun InfoRow(label: String, value: String, modifier: Modifier = Modifier) {
    val p = LocalGbz.current
    Row(modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = p.textSecondary, modifier = Modifier.weight(0.45f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = p.textPrimary, textAlign = TextAlign.End, modifier = Modifier.weight(0.55f))
    }
}

@Composable
fun ProgressBar(fraction: Float, modifier: Modifier = Modifier, warn: Boolean = false) {
    val p = LocalGbz.current
    val motion = LocalMotion.current
    val f by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(motion.duration(GbzMotion.SLOW)), label = "progress")
    Box(modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(p.glass)) {
        Box(
            Modifier.fillMaxHeight().fillMaxWidth(f).clip(CircleShape)
                .background(Brush.horizontalGradient(if (warn) listOf(p.danger, p.danger) else listOf(p.accent, p.highlight))),
        )
    }
}

@Composable
fun Card3(modifier: Modifier = Modifier, title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    GlassPanel(modifier.fillMaxWidth().animateContentSize()) {
        Column {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = LocalGbz.current.textPrimary)
                Spacer(Modifier.height(GbzSpacing.sm))
            }
            content()
        }
    }
}

/** Original GBZ monogram: gradient hexagon with a stylised "Z" – the same geometry as the launcher icon. */
@Composable
fun GbzLogo(size: Dp, modifier: Modifier = Modifier) {
    val p = LocalGbz.current
    Canvas(modifier.size(size).semantics { contentDescription = "GBZ OS logo" }) {
        val s = this.size.minDimension / 108f
        val hex = Path().apply {
            moveTo(54f * s, 26f * s); lineTo(78f * s, 40f * s); lineTo(78f * s, 68f * s)
            lineTo(54f * s, 82f * s); lineTo(30f * s, 68f * s); lineTo(30f * s, 40f * s); close()
        }
        val z = Path().apply {
            moveTo(44f * s, 45f * s); lineTo(64f * s, 45f * s); lineTo(44f * s, 63f * s); lineTo(64f * s, 63f * s)
        }
        drawPath(hex, Brush.linearGradient(listOf(p.highlight, p.accent), Offset(30f * s, 26f * s), Offset(78f * s, 82f * s)),
            style = Stroke(width = 3.4f * s, join = StrokeJoin.Round))
        drawPath(z, Brush.linearGradient(listOf(Color.White, p.highlight), Offset(44f * s, 45f * s), Offset(64f * s, 63f * s)),
            style = Stroke(width = 4.6f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawRect(Color.Transparent, size = Size(0f, 0f))
    }
}
