package com.longweekend.optimizer.ui.screens.profile

import androidx.annotation.StringRes
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.longweekend.optimizer.R
import com.longweekend.optimizer.repository.ThemeMode
import com.longweekend.optimizer.ui.components.arrivalProgress
import com.longweekend.optimizer.ui.theme.*

@Composable
internal fun GroupTitle(@StringRes title: Int) {
    Text(stringResource(title), style = MaterialTheme.typography.titleLarge,
        color = TealPrimary, fontWeight = FontWeight.Bold)
}

@Composable
internal fun Group(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = SurfaceLowest,
        contentColor = TextOnSurface, border = BorderStroke(1.dp, CardBorder)) {
        Column(content = content)
    }
}

@Composable
internal fun DividerLine() = HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = CardBorder)

@Composable
private fun RowScope.Label(icon: ImageVector, title: String, hint: String? = null) {
    Icon(icon, null, Modifier.size(21.dp), tint = TealPrimary)
    Spacer(Modifier.width(10.dp))
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = TextOnSurfaceVariant)
    }
}

@Composable
internal fun Preference(
    icon: ImageVector, @StringRes label: Int, value: String = "",
    checked: Boolean = false, external: Boolean = false, onClick: () -> Unit
) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
        .heightIn(min = 55.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Label(icon, stringResource(label))
        if (checked) Icon(Icons.Default.CheckCircle, null, Modifier.size(17.dp), tint = TealPrimary)
        if (value.isNotEmpty()) {
            Spacer(Modifier.width(6.dp))
            Text(value, Modifier.widthIn(max = 144.dp), style = MaterialTheme.typography.bodyMedium,
                color = TextOnSurfaceVariant, textAlign = TextAlign.End)
        }
        Spacer(Modifier.width(6.dp))
        Icon(if (external) Icons.AutoMirrored.Filled.OpenInNew else Icons.Default.ChevronRight,
            null, Modifier.size(19.dp), tint = TealPrimary)
    }
}

// The two steppers and theme chooser share the same group width. Resolve their
// responsive layouts once, accounting for each control's own horizontal padding.
@Composable
internal fun SettingsColumn(
    modifier: Modifier,
    content: @Composable ColumnScope.(stackNumbers: Boolean, themeColumns: Int) -> Unit
) {
    BoxWithConstraints(modifier) {
        val scale = LocalDensity.current.fontScale
        val stackNumbers = maxWidth - 21.dp < 280.dp || scale > 1.3f
        val themeColumns = if (maxWidth - 24.dp < 280.dp || scale > 1.2f) 2 else 4
        Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
            content(stackNumbers, themeColumns)
        }
    }
}

@Composable
internal fun NumberPreference(
    icon: ImageVector, @StringRes label: Int, value: Int, range: IntRange, onChange: (Int) -> Unit,
    stack: Boolean, hint: String? = null, onDetails: (() -> Unit)? = null
) {
    val title = stringResource(label)
    val motion = arrivalProgress(value, 140)
    val buttons: @Composable RowScope.() -> Unit = {
        StepButton(false, title, value > range.first) { onChange(value - 1) }
        Text(value.toString(), Modifier.widthIn(min = 32.dp).graphicsLayer {
            translationY = 3.dp.toPx() * (1f - motion.value)
        }, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center,
            color = TealPrimary, fontWeight = FontWeight.Bold)
        StepButton(true, title, value < range.last) { onChange(value + 1) }
    }
    val details = if (onDetails == null) Modifier else Modifier.clickable(
        role = Role.Button, onClickLabel = stringResource(R.string.settings_usage), onClick = onDetails)
    Column(Modifier.fillMaxWidth().then(details).padding(start = 14.dp, end = 7.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 55.dp).padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Label(icon, title, hint)
            if (onDetails != null) Icon(Icons.Default.Info, null, Modifier.size(15.dp), tint = TextOnSurfaceVariant)
            if (!stack) buttons()
        }
        if (stack) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically, content = buttons)
    }
}

@Composable
private fun StepButton(add: Boolean, label: String, enabled: Boolean, onClick: () -> Unit) {
    val action = stringResource(if (add) R.string.cd_increase else R.string.cd_decrease)
    IconButton(onClick, enabled = enabled, modifier = Modifier.size(48.dp)) {
        Box(Modifier.size(32.dp).background(if (enabled) SelectedFill else SurfaceContainer, CircleShape),
            contentAlignment = Alignment.Center) {
            Icon(if (add) Icons.Default.Add else Icons.Default.Remove, "$action · $label",
                Modifier.size(20.dp), tint = if (enabled) OnSelectedFill else OutlineVariant)
        }
    }
}

@Composable
internal fun ThemeChooser(selected: ThemeMode, columns: Int, onSelect: (ThemeMode) -> Unit) {
    Column(Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Label(Icons.Default.LightMode, stringResource(R.string.label_appearance))
        }
        Spacer(Modifier.height(8.dp))
        Column(Modifier.selectableGroup()) {
            ThemeMode.entries.chunked(columns).forEach { modes ->
                Row(Modifier.fillMaxWidth()) {
                    modes.forEach { mode ->
                        val active = mode == selected
                        val label = when (mode) {
                            ThemeMode.SYSTEM -> R.string.settings_system
                            ThemeMode.LIGHT -> R.string.theme_light
                            ThemeMode.DARK -> R.string.theme_dark
                            ThemeMode.OLED -> R.string.settings_oled
                        }
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                            .selectable(active, role = Role.RadioButton) { if (!active) onSelect(mode) },
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Box {
                                ThemeSample(mode, active)
                                if (active) Icon(Icons.Default.CheckCircle, null,
                                    Modifier.align(Alignment.TopEnd).size(21.dp)
                                        .background(SurfaceLowest, CircleShape), tint = TealPrimary)
                            }
                            Text(stringResource(label), style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) TealPrimary else TextOnSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeSample(mode: ThemeMode, active: Boolean) {
    val shape = RoundedCornerShape(10.dp)
    Box(Modifier.padding(6.dp).widthIn(max = 84.dp).fillMaxWidth().aspectRatio(.70f)
        .clip(shape).border(if (active) 2.dp else 1.dp, if (active) TealPrimary else CardBorder, shape)) {
        Spacer(Modifier.matchParentSize().drawWithCache {
            when (mode) {
                ThemeMode.OLED -> onDrawBehind { sample(OledAppColors) }
                ThemeMode.DARK -> onDrawBehind { sample(DarkAppColors) }
                ThemeMode.LIGHT -> onDrawBehind { sample(LightAppColors) }
                ThemeMode.SYSTEM -> {
                    val split = Path().apply {
                        moveTo(size.width, 0f)
                        lineTo(size.width, size.height)
                        lineTo(0f, size.height)
                        close()
                    }
                    onDrawBehind {
                        sample(LightAppColors, true)
                        clipPath(split) { sample(DarkAppColors, true) }
                    }
                }
            }
        })
        if (mode == ThemeMode.SYSTEM) {
            Icon(Icons.Default.LightMode, null, Modifier.padding(5.dp).size(14.dp), tint = LightAppColors.textOnSurface)
            Icon(Icons.Default.DarkMode, null, Modifier.align(Alignment.BottomEnd).padding(5.dp).size(14.dp),
                tint = DarkAppColors.textOnSurface)
        }
    }
}

private fun DrawScope.sample(palette: AppColors, split: Boolean = false) {
    val w = size.width
    val h = size.height
    val radius = CornerRadius(w * .07f)
    drawRect(palette.surfaceBg)
    val accent = if (palette.isDark) palette.tealPrimaryContainer else palette.tealPrimary
    if (!split) drawRoundRect(accent.copy(alpha = .45f), Offset(.12f*w, .11f*h), Size(.37f*w, .06f*h), radius)
    drawRoundRect(accent.copy(alpha = .72f), Offset(.12f*w, .26f*h), Size(.76f*w, .27f*h), radius)
    repeat(if (split) 2 else 3) { i ->
        val y = (.64f + i * .12f) * h
        drawCircle(accent.copy(alpha = .7f), .06f*w, Offset(.18f*w, y))
        drawRoundRect(accent.copy(alpha = .23f), Offset(.32f*w, y - .027f*h), Size(.56f*w, .054f*h), radius)
    }
}
