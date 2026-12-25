package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.AppThemeMode
import com.example.data.local.PageColorFilterMode
import com.example.data.local.ReaderMode
import com.example.data.local.ReflowFontChoice
import com.example.data.local.ReflowMarginWidth
import com.example.ui.components.FolioCard
import com.example.ui.components.FolioEyebrow
import com.example.ui.components.StepperRow
import com.example.ui.theme.EspressoBackground
import com.example.ui.theme.FolioTheme
import com.example.ui.theme.MonoDarkBackground
import com.example.ui.theme.MonoLightCard
import com.example.ui.theme.ParchmentBackground
import com.example.ui.viewmodel.FolioMainUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: FolioMainUiState,
    onThemeModeChanged: (AppThemeMode) -> Unit,
    onDefaultReaderModeChanged: (ReaderMode) -> Unit,
    onColorFilterChanged: (PageColorFilterMode) -> Unit,
    onVerticalScrollChanged: (Boolean) -> Unit,
    onDailyGoalChanged: (Int) -> Unit,
    onReflowFontChanged: (ReflowFontChoice) -> Unit,
    onReflowFontSizeChanged: (Float) -> Unit,
    onReflowLineHeightChanged: (Float) -> Unit,
    onReflowMarginChanged: (ReflowMarginWidth) -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = state.preferences

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column {
                    FolioEyebrow(text = "Preferences")
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            // Theme Visual Preview Swatches
            item {
                FolioCard(modifier = Modifier.fillMaxWidth()) {
                    FolioEyebrow(text = "Theme & dark mode")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Crisp black & white studio mode is the default. Pick any palette below to match your study mood.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AppThemeMode.entries.forEach { mode ->
                            val selected = prefs.themeMode == mode
                            val bgPreview = when (mode) {
                                AppThemeMode.SYSTEM -> MaterialTheme.colorScheme.surface
                                AppThemeMode.LIGHT -> ParchmentBackground
                                AppThemeMode.DARK -> EspressoBackground
                                AppThemeMode.MONO_LIGHT -> com.example.ui.theme.MonoLightBackground
                                AppThemeMode.MONO_DARK -> MonoDarkBackground
                            }
                            val cardPreview = when (mode) {
                                AppThemeMode.SYSTEM -> MaterialTheme.colorScheme.background
                                AppThemeMode.LIGHT -> com.example.ui.theme.ParchmentCard
                                AppThemeMode.DARK -> com.example.ui.theme.EspressoCard
                                AppThemeMode.MONO_LIGHT -> MonoLightCard
                                AppThemeMode.MONO_DARK -> com.example.ui.theme.MonoDarkCard
                            }
                            val inkPreview = when (mode) {
                                AppThemeMode.SYSTEM -> MaterialTheme.colorScheme.primary
                                AppThemeMode.LIGHT -> com.example.ui.theme.TerracottaAccent
                                AppThemeMode.DARK -> com.example.ui.theme.SoftClayAccent
                                AppThemeMode.MONO_LIGHT -> com.example.ui.theme.MonoLightAccent
                                AppThemeMode.MONO_DARK -> com.example.ui.theme.MonoDarkAccent
                            }
                            androidx.compose.material3.Surface(
                                onClick = { onThemeModeChanged(mode) },
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                                color = bgPreview,
                                border = androidx.compose.foundation.BorderStroke(
                                    width = if (selected) 2.2.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else FolioTheme.extendedColors.hairline
                                ),
                                modifier = Modifier
                                    .size(width = 104.dp, height = 84.dp)
                                    .testTag("settings_theme_${mode.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(9.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    // Mini UI mockup bar
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(34.dp)
                                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                                            .background(cardPreview)
                                            .padding(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(width = 28.dp, height = 5.dp)
                                                .clip(CircleShape)
                                                .background(inkPreview)
                                                .align(Alignment.TopStart)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(width = 48.dp, height = 4.dp)
                                                .clip(CircleShape)
                                                .background(inkPreview.copy(alpha = 0.25f))
                                                .align(Alignment.BottomStart)
                                        )
                                    }
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Medium
                                        ),
                                        color = if (mode == AppThemeMode.DARK || mode == AppThemeMode.MONO_DARK) {
                                            com.example.ui.theme.MonoDarkInkPrimary
                                        } else if (mode == AppThemeMode.SYSTEM) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            com.example.ui.theme.MonoLightInkPrimary
                                        },
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Daily Goal
            item {
                FolioCard(modifier = Modifier.fillMaxWidth()) {
                    FolioEyebrow(text = "Daily goal")
                    Spacer(modifier = Modifier.height(10.dp))
                    StepperRow(
                        label = "Pages per day",
                        valueText = "${prefs.dailyPageGoal} pages",
                        onDecrement = { onDailyGoalChanged((prefs.dailyPageGoal - 2).coerceAtLeast(1)) },
                        onIncrement = { onDailyGoalChanged((prefs.dailyPageGoal + 2).coerceAtMost(300)) },
                        decrementTag = "goal_decrement",
                        incrementTag = "goal_increment"
                    )
                }
            }

            // Reader Defaults
            item {
                FolioCard(modifier = Modifier.fillMaxWidth()) {
                    FolioEyebrow(text = "Default reader mode")
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Used for new PDFs. Each document automatically remembers its last-used mode.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReaderMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.defaultReaderMode == mode,
                                onClick = { onDefaultReaderModeChanged(mode) },
                                label = { Text(mode.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("settings_reader_mode_${mode.name.lowercase()}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    FolioEyebrow(text = "Default PDF page tone")
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PageColorFilterMode.entries.forEach { filter ->
                            FilterChip(
                                selected = prefs.pageColorFilter == filter,
                                onClick = { onColorFilterChanged(filter) },
                                label = { Text(filter.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Continuous vertical scroll",
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = "Scroll vertically instead of swiping pages horizontally",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = prefs.continuousVerticalScroll,
                            onCheckedChange = onVerticalScrollChanged
                        )
                    }
                }
            }

            // Reflow Typography Defaults
            item {
                FolioCard(modifier = Modifier.fillMaxWidth()) {
                    FolioEyebrow(text = "Reflow typography defaults")
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReflowFontChoice.entries.forEach { font ->
                            FilterChip(
                                selected = prefs.reflowFont == font,
                                onClick = { onReflowFontChanged(font) },
                                label = { Text(font.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Font size", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "${prefs.reflowFontSizeSp.roundToInt()} sp",
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum")
                        )
                    }
                    Slider(
                        value = prefs.reflowFontSizeSp,
                        onValueChange = onReflowFontSizeChanged,
                        valueRange = 14f..26f
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Line spacing", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            String.format("%.1f×", prefs.reflowLineHeightMultiplier),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum")
                        )
                    }
                    Slider(
                        value = prefs.reflowLineHeightMultiplier,
                        onValueChange = onReflowLineHeightChanged,
                        valueRange = 1.3f..2.0f
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReflowMarginWidth.entries.forEach { margin ->
                            FilterChip(
                                selected = prefs.reflowMarginWidth == margin,
                                onClick = { onReflowMarginChanged(margin) },
                                label = { Text(margin.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            )
                        }
                    }
                }
            }

            // On-device Privacy Note
            item {
                FolioCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "Private & on-device",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Your imported PDFs, study schedules, bookmarks, highlights, and reading streaks are stored solely on this device with no sign-in required.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }
}
