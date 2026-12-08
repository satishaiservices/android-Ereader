package `in`.satishyadav.epustak.presentation.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import `in`.satishyadav.epustak.BuildConfig
import `in`.satishyadav.epustak.domain.model.EPustakThemeId
import `in`.satishyadav.epustak.domain.model.ThemeMode
import `in`.satishyadav.epustak.presentation.theme.EPustakPalettes
import `in`.satishyadav.epustak.presentation.theme.EPustakTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = EPustakTheme.palette

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 280.dp),
        modifier = modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Section: Day / Night Auto-Scheduler
        item(span = { GridItemSpan(maxLineSpan) }) {
            SectionCard(title = "Day / Night Auto-Scheduler") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = palette.primary
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Day: 06:00–17:59 • Night: 18:00–05:59",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.text
                        )
                        Text(
                            text = "Next scheduled switch: ${uiState.nextTransitionLabel}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.secondaryText
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEachIndexed { index, mode ->
                        val shortLabel = when (mode) {
                            ThemeMode.AUTO -> "Auto"
                            ThemeMode.DAY -> "Day"
                            ThemeMode.NIGHT -> "Night"
                        }
                        SegmentedButton(
                            selected = uiState.settings.themeMode == mode,
                            onClick = { viewModel.selectThemeMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = ThemeMode.entries.size
                            )
                        ) {
                            Text(shortLabel)
                        }
                    }
                }
            }
        }

        // Section: 7-Theme Engine Header
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
                text = "7 Reading Themes",
                style = MaterialTheme.typography.titleLarge,
                color = palette.text,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        // 7 Theme Cards
        items(EPustakThemeId.entries, key = { it.storageKey }) { themeId ->
            ThemeSwatchCard(
                themeId = themeId,
                selected = uiState.settings.themeId == themeId,
                effectiveIsNight = uiState.effectiveIsNight,
                onClick = { viewModel.selectTheme(themeId) }
            )
        }

        // Section: Typography Defaults
        item(span = { GridItemSpan(maxLineSpan) }) {
            SectionCard(title = "Reading Typography") {
                Text(
                    text = "Default Font Size: ${uiState.settings.fontSizeSp.toInt()} sp",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.secondaryText
                )
                Slider(
                    value = uiState.settings.fontSizeSp,
                    onValueChange = viewModel::setFontSize,
                    valueRange = 13f..30f
                )

                Text(
                    text = "Line Spacing: ${"%.2f".format(uiState.settings.lineHeightMultiplier)}x",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.secondaryText
                )
                Slider(
                    value = uiState.settings.lineHeightMultiplier,
                    onValueChange = viewModel::setLineHeight,
                    valueRange = 1.2f..2.2f
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = uiState.settings.useSerifFont,
                        onClick = { viewModel.setUseSerif(true) },
                        label = { Text("Serif") }
                    )
                    FilterChip(
                        selected = !uiState.settings.useSerifFont,
                        onClick = { viewModel.setUseSerif(false) },
                        label = { Text("Sans-Serif") }
                    )
                }
            }
        }

        // Section: Offline Privacy & Security Hardening
        item(span = { GridItemSpan(maxLineSpan) }) {
            SectionCard(title = "Offline Privacy & Security") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = palette.primary
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Screen-Capture Privacy (FLAG_SECURE)",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.text
                        )
                        Text(
                            text = "Blocks screenshots, screen recording, and recents previews.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.secondaryText
                        )
                    }
                    Switch(
                        checked = uiState.settings.screenPrivacyEnabled,
                        onCheckedChange = viewModel::setScreenPrivacy
                    )
                }

                HorizontalDivider(
                    color = palette.border,
                    modifier = Modifier.padding(vertical = 12.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Keep Screen On While Reading",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.text
                        )
                        Text(
                            text = "Prevents display sleep inside the reader view.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.secondaryText
                        )
                    }
                    Switch(
                        checked = uiState.settings.keepScreenOn,
                        onCheckedChange = viewModel::setKeepScreenOn
                    )
                }

                HorizontalDivider(
                    color = palette.border,
                    modifier = Modifier.padding(vertical = 12.dp)
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "ePustak v${BuildConfig.VERSION_NAME} • Zero Internet Permissions • Cleartext & Backup Disabled • SAF Traversal Hardened",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.secondaryText
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    val palette = EPustakTheme.palette
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface),
        border = BorderStroke(1.dp, palette.border),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (palette.isFlatMatte) 0.dp else 1.dp
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = palette.text
            )
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun ThemeSwatchCard(
    themeId: EPustakThemeId,
    selected: Boolean,
    effectiveIsNight: Boolean,
    onClick: () -> Unit
) {
    val activePalette = EPustakTheme.palette
    val daySwatch = EPustakPalettes.resolve(themeId, isNight = false)
    val nightSwatch = EPustakPalettes.resolve(themeId, isNight = true)
    val preview = if (effectiveIsNight) nightSwatch else daySwatch

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = preview.surface),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) activePalette.primary else preview.border
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (activePalette.isFlatMatte || preview.isFlatMatte) 0.dp else 1.dp
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = themeId.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = preview.text
                    )
                    Text(
                        text = if (themeId.supportsNightVariant) {
                            "${themeId.dayTitle} / ${themeId.nightTitle}"
                        } else {
                            themeId.dayTitle
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = preview.secondaryText
                    )
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected theme",
                        tint = preview.primary
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ColorDot(color = daySwatch.background, border = daySwatch.border)
                ColorDot(color = daySwatch.primary, border = daySwatch.border)
                if (themeId.supportsNightVariant) {
                    ColorDot(color = nightSwatch.background, border = nightSwatch.border)
                    ColorDot(color = nightSwatch.primary, border = nightSwatch.border)
                }
            }
        }
    }
}

@Composable
private fun ColorDot(
    color: androidx.compose.ui.graphics.Color,
    border: androidx.compose.ui.graphics.Color
) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, border, CircleShape)
    )
}
