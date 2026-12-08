package `in`.satishyadav.epustak.presentation.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.satishyadav.epustak.BuildConfig
import `in`.satishyadav.epustak.domain.model.AnnotationMode
import `in`.satishyadav.epustak.domain.model.EPustakThemeId
import `in`.satishyadav.epustak.domain.model.ReaderSettings
import `in`.satishyadav.epustak.domain.model.ThemeMode
import `in`.satishyadav.epustak.presentation.theme.AnnotationPalettes
import `in`.satishyadav.epustak.presentation.theme.EPustakPalettes
import `in`.satishyadav.epustak.presentation.theme.EPustakTheme

/**
 * Clean minimalist Kindle-style Top Bar containing ONLY 7 items from left to right:
 * 1. Small ePustak App Icon (24.dp)
 * 2. Current Filename / Document Title (single line with ellipsis truncation)
 * 3. Day / Night Mode Toggle button
 * 4. Pen / Pencil Icon (with active color indicator dot)
 * 5. Highlighter Icon (with active color indicator dot)
 * 6. About "i" Button
 * 7. Three-Dot Settings Menu button
 */
@Composable
fun KindleMinimalTopBar(
    title: String,
    themeMode: ThemeMode,
    activePenColorId: Int?,
    activePenMode: AnnotationMode,
    activeHighlightColorId: Int?,
    isBookOpen: Boolean,
    isBookFavorite: Boolean,
    onCycleThemeMode: () -> Unit,
    onSelectPenColor: (Int?) -> Unit,
    onSelectPenMode: (AnnotationMode) -> Unit,
    onSelectHighlightColor: (Int) -> Unit,
    onOpenAbout: () -> Unit,
    onMenuHome: () -> Unit,
    onMenuOpenFileOrFolder: () -> Unit,
    onMenuGoTo: () -> Unit,
    onMenuToggleFavorite: () -> Unit,
    onMenuExportAnnotatedPdf: () -> Unit,
    onMenuUndoHighlighting: () -> Unit,
    onMenuUndoComments: () -> Unit,
    onMenuSelectTheme: () -> Unit,
    onMenuTextAndDisplaySettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EPustakTheme.palette
    var showPenPopover by remember { mutableStateOf(false) }
    var showHighlighterPopover by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }

    Surface(
        color = palette.surface.copy(alpha = 0.97f),
        tonalElevation = 0.dp,
        shadowElevation = if (palette.isFlatMatte) 0.dp else 2.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(52.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 1. Small ePustak App Icon (24.dp)
                EPustakLogo(size = 24.dp)

                Spacer(Modifier.width(8.dp))

                // 2. Current Filename / Document Title (single line, ellipsis)
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                // 3. Day / Night Mode Toggle button
                val modeIcon = when (themeMode) {
                    ThemeMode.AUTO -> Icons.Rounded.BrightnessAuto
                    ThemeMode.DAY -> Icons.Rounded.LightMode
                    ThemeMode.NIGHT -> Icons.Rounded.DarkMode
                }
                IconButton(
                    onClick = onCycleThemeMode,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = modeIcon,
                        contentDescription = "Day / Night mode (${themeMode.label})",
                        tint = palette.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // 4. Pen / Pencil Icon with active indicator dot
                Box {
                    IconButton(
                        onClick = { showPenPopover = true },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Pen / Pencil tool",
                                tint = if (activePenColorId != null) palette.primary else palette.text,
                                modifier = Modifier.size(20.dp)
                            )
                            if (activePenColorId != null) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(AnnotationPalettes.penColor(activePenColorId, palette.isDark))
                                        .border(1.dp, palette.surface, CircleShape)
                                )
                            }
                        }
                    }

                    DropdownMenu(
                        expanded = showPenPopover,
                        onDismissRequest = { showPenPopover = false }
                    ) {
                        Column(
                            modifier = Modifier
                                .width(250.dp)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Pen / Pencil Mode",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.primary
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = activePenMode == AnnotationMode.INK_STROKE,
                                    onClick = { onSelectPenMode(AnnotationMode.INK_STROKE) },
                                    label = { Text("Freehand Drawing", style = MaterialTheme.typography.labelMedium) }
                                )
                                FilterChip(
                                    selected = activePenMode == AnnotationMode.MARGIN_NOTE,
                                    onClick = { onSelectPenMode(AnnotationMode.MARGIN_NOTE) },
                                    label = { Text("Typed Note", style = MaterialTheme.typography.labelMedium) }
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Pen Color",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.secondaryText
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AnnotationPalettes.penColors.forEach { swatch ->
                                    val c = swatch.resolve(palette.isDark)
                                    val isSelected = activePenColorId == swatch.id
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                            .border(
                                                width = if (isSelected) 2.5.dp else 1.dp,
                                                color = if (isSelected) palette.primary else palette.border,
                                                shape = CircleShape
                                            )
                                            .semantics { contentDescription = swatch.label }
                                            .clickable {
                                                onSelectPenColor(swatch.id)
                                                showPenPopover = false
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = swatch.label,
                                                tint = if (swatch.id == 5 && !palette.isDark) Color.White else Color.Black,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    onSelectPenColor(null)
                                    showPenPopover = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Off")
                            }
                        }
                    }
                }

                // 5. Highlighter Icon with active indicator dot
                Box {
                    IconButton(
                        onClick = { showHighlighterPopover = true },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.BorderColor,
                                contentDescription = "Highlighter tool",
                                tint = if (activeHighlightColorId != null) palette.primary else palette.text,
                                modifier = Modifier.size(20.dp)
                            )
                            if (activeHighlightColorId != null) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(AnnotationPalettes.highlightColor(activeHighlightColorId, palette.isDark))
                                        .border(1.dp, palette.surface, CircleShape)
                                )
                            }
                        }
                    }

                    DropdownMenu(
                        expanded = showHighlighterPopover,
                        onDismissRequest = { showHighlighterPopover = false }
                    ) {
                        Column(
                            modifier = Modifier
                                .width(232.dp)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Highlighter Color",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.primary
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AnnotationPalettes.highlightColors.forEach { swatch ->
                                    val c = swatch.resolve(palette.isDark)
                                    val isSelected = activeHighlightColorId == swatch.id
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                            .border(
                                                width = if (isSelected) 2.5.dp else 1.dp,
                                                color = if (isSelected) palette.primary else palette.border,
                                                shape = CircleShape
                                            )
                                            .semantics { contentDescription = swatch.label }
                                            .clickable {
                                                onSelectHighlightColor(swatch.id)
                                                showHighlighterPopover = false
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = swatch.label,
                                                tint = if (palette.isDark) Color.White else Color.Black,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Select text, then tap Highlight",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondaryText
                            )
                        }
                    }
                }

                // 6. About "i" Button
                IconButton(
                    onClick = onOpenAbout,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = "About ePustak",
                        tint = palette.text,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // 7. Three-Dot Settings Menu button
                Box {
                    IconButton(
                        onClick = { showOverflowMenu = true },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Settings Menu",
                            tint = palette.text,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Home") },
                            leadingIcon = { Icon(Icons.Rounded.Home, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                onMenuHome()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Open File / Folder") },
                            leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                onMenuOpenFileOrFolder()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Go To") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null) },
                            enabled = isBookOpen,
                            onClick = {
                                showOverflowMenu = false
                                onMenuGoTo()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (isBookFavorite) "Unmark Favourite" else "Mark Favourite") },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isBookFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = null
                                )
                            },
                            enabled = isBookOpen,
                            onClick = {
                                showOverflowMenu = false
                                onMenuToggleFavorite()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Export Annotated PDF") },
                            leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, contentDescription = null) },
                            enabled = isBookOpen,
                            onClick = {
                                showOverflowMenu = false
                                onMenuExportAnnotatedPdf()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Undo Highlighting") },
                            leadingIcon = { Icon(Icons.Rounded.Undo, contentDescription = null) },
                            enabled = isBookOpen,
                            onClick = {
                                showOverflowMenu = false
                                onMenuUndoHighlighting()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Undo Comments") },
                            leadingIcon = { Icon(Icons.Rounded.LayersClear, contentDescription = null) },
                            enabled = isBookOpen,
                            onClick = {
                                showOverflowMenu = false
                                onMenuUndoComments()
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Select Theme") },
                            leadingIcon = { Icon(Icons.Rounded.Palette, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                onMenuSelectTheme()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Text & Display Settings") },
                            leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                onMenuTextAndDisplaySettings()
                            }
                        )
                    }
                }
            }
            HorizontalDivider(color = palette.border)
        }
    }
}

@Composable
fun AboutDeveloperDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val palette = EPustakTheme.palette

    val developerBio =
        "This Free Application is Created by Satish Yadav, A Computer Science Engineer with Engineering and Master’s Degrees in Computer Science Engineering and Information Technology and various Global Tech Certifications like A+, N+, Linux+, CCNA, JS, CSS, C++, Python, SEO, AI/ML, AI Development, AI Tools, etc. Professionally, a Software Development Engineer and A Creative Freelancer with around 14+ years of experience in Tech Fields like Hardware Administration, Advanced Network Engineering, Web Development, Software Development, Cloud Infrastructure and AI/ML, and have worked with different startups and various global brand names like Taboola and MSN"

    fun launchExternal(intent: Intent) {
        runCatching { context.startActivity(intent) }
            .onFailure { Toast.makeText(context, "No compatible app found.", Toast.LENGTH_SHORT).show() }
    }

    fun copyValue(label: String, value: String) {
        clipboard.setText(AnnotatedString(value))
        Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.text,
        textContentColor = palette.text,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                EPustakLogo(size = 32.dp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "ePustak v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Offline E-Reader & Study Sanctuary",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.secondaryText
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = developerBio,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.text
                )

                HorizontalDivider(color = palette.border)

                ContactIntentRow(
                    icon = Icons.Rounded.Email,
                    label = "Email",
                    value = "hello@satishyadav.in",
                    onOpen = {
                        launchExternal(
                            Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:hello@satishyadav.in"))
                        )
                    },
                    onCopy = { copyValue("Email", "hello@satishyadav.in") }
                )

                ContactIntentRow(
                    icon = Icons.Rounded.Language,
                    label = "Website",
                    value = "www.satishyadav.in",
                    onOpen = {
                        launchExternal(
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.satishyadav.in"))
                        )
                    },
                    onCopy = { copyValue("Website", "https://www.satishyadav.in") }
                )

                ContactIntentRow(
                    icon = Icons.Rounded.Phone,
                    label = "Phone / WhatsApp",
                    value = "+91-973-833-0729 (India)",
                    onOpen = {
                        launchExternal(
                            Intent(Intent.ACTION_DIAL, Uri.parse("tel:+919738330729"))
                        )
                    },
                    onCopy = { copyValue("Phone", "+91-973-833-0729") }
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(
                        onClick = {
                            launchExternal(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/919738330729"))
                            )
                        }
                    ) {
                        Text("Open WhatsApp Chat")
                    }
                }

                ContactIntentRow(
                    icon = Icons.Rounded.Person,
                    label = "LinkedIn",
                    value = "linkedin.com/in/satish-yadav-69133317a",
                    onOpen = {
                        launchExternal(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://www.linkedin.com/in/satish-yadav-69133317a/")
                            )
                        )
                    },
                    onCopy = {
                        copyValue("LinkedIn", "https://www.linkedin.com/in/satish-yadav-69133317a/")
                    }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun ContactIntentRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    onOpen: () -> Unit,
    onCopy: () -> Unit
) {
    val palette = EPustakTheme.palette
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.background,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpen)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = palette.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = palette.secondaryText)
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onCopy, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Copy $label",
                    tint = palette.secondaryText,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeSelectorModalSheet(
    selectedThemeId: EPustakThemeId,
    themeMode: ThemeMode,
    effectiveIsNight: Boolean,
    nextTransitionLabel: String,
    onSelectTheme: (EPustakThemeId) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = EPustakTheme.palette
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        contentColor = palette.text
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text("Select Theme & Auto-Schedule", style = MaterialTheme.typography.titleLarge, color = palette.text)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = palette.primary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Day 06:00–17:59 / Night 18:00–05:59 • Next: $nextTransitionLabel",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.secondaryText
                )
            }
            Spacer(Modifier.height(10.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { index, mode ->
                    val label = when (mode) {
                        ThemeMode.AUTO -> "Auto"
                        ThemeMode.DAY -> "Day"
                        ThemeMode.NIGHT -> "Night"
                    }
                    SegmentedButton(
                        selected = themeMode == mode,
                        onClick = { onSelectThemeMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size)
                    ) {
                        Text(label)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 180.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(EPustakThemeId.entries, key = { it.storageKey }) { themeId ->
                    val preview = EPustakPalettes.resolve(themeId, isNight = effectiveIsNight)
                    val isSelected = selectedThemeId == themeId
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectTheme(themeId) },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = preview.surface),
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) palette.primary else preview.border
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(preview.background)
                                    .border(1.dp, preview.primary, CircleShape)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = themeId.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = preview.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = preview.variantName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = preview.secondaryText,
                                    maxLines = 1
                                )
                            }
                            if (isSelected) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = preview.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextAndDisplaySettingsSheet(
    settings: ReaderSettings,
    onFontSizeChange: (Float) -> Unit,
    onLineHeightChange: (Float) -> Unit,
    onHorizontalMarginChange: (Float) -> Unit,
    onUseSerifChange: (Boolean) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onScreenPrivacyChange: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = EPustakTheme.palette
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        contentColor = palette.text
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Text("Text & Display Settings", style = MaterialTheme.typography.titleLarge, color = palette.text)
            Spacer(Modifier.height(14.dp))

            Text("Font Size: ${settings.fontSizeSp.toInt()} sp", color = palette.secondaryText)
            Slider(
                value = settings.fontSizeSp,
                onValueChange = onFontSizeChange,
                valueRange = 13f..30f
            )

            Text("Line Spacing: ${"%.2f".format(settings.lineHeightMultiplier)}x", color = palette.secondaryText)
            Slider(
                value = settings.lineHeightMultiplier,
                onValueChange = onLineHeightChange,
                valueRange = 1.2f..2.2f
            )

            Text("Page Margins: ${settings.horizontalMarginDp.toInt()} dp", color = palette.secondaryText)
            Slider(
                value = settings.horizontalMarginDp,
                onValueChange = onHorizontalMarginChange,
                valueRange = 8f..48f
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = settings.useSerifFont,
                    onClick = { onUseSerifChange(true) },
                    label = { Text("Serif") }
                )
                FilterChip(
                    selected = !settings.useSerifFont,
                    onClick = { onUseSerifChange(false) },
                    label = { Text("Sans-Serif") }
                )
            }

            HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Keep Screen Awake", style = MaterialTheme.typography.titleMedium, color = palette.text)
                    Text("Prevents screen sleep while reading.", style = MaterialTheme.typography.bodyMedium, color = palette.secondaryText)
                }
                Switch(checked = settings.keepScreenOn, onCheckedChange = onKeepScreenOnChange)
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Privacy Screen Lock (FLAG_SECURE)", style = MaterialTheme.typography.titleMedium, color = palette.text)
                    Text("Blocks screenshots and screen recording.", style = MaterialTheme.typography.bodyMedium, color = palette.secondaryText)
                }
                Switch(checked = settings.screenPrivacyEnabled, onCheckedChange = onScreenPrivacyChange)
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun OpenFileOrFolderDialog(
    onPickSingleFile: () -> Unit,
    onPickMultipleFiles: () -> Unit,
    onPickFolderTree: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = EPustakTheme.palette
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.text,
        textContentColor = palette.text,
        title = { Text("Open File / Folder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onPickSingleFile()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.FileOpen, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Open Single Document")
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onPickMultipleFiles()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.FileOpen, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Open Multiple Documents")
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onPickFolderTree()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Browse Local Folder (SAF Tree)")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
