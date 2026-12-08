package `in`.satishyadav.epustak.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.satishyadav.epustak.presentation.reader.KindleDictionaryPopupState
import `in`.satishyadav.epustak.presentation.theme.EPustakTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val KINDLE_HOLD_DURATION_MS = 1500L

/**
 * Pure word-boundary extractor given a character index inside [text].
 */
fun extractWordAtOffset(text: String, offset: Int): String? {
    if (text.isEmpty() || offset < 0 || offset >= text.length) return null

    fun isWordChar(ch: Char): Boolean = ch.isLetterOrDigit() || ch == '-' || ch == '\''

    var idx = offset
    if (!isWordChar(text[idx])) {
        if (idx > 0 && isWordChar(text[idx - 1])) {
            idx -= 1
        } else {
            return null
        }
    }

    var start = idx
    while (start > 0 && isWordChar(text[start - 1])) start--

    var end = idx
    while (end < text.length - 1 && isWordChar(text[end + 1])) end++

    return text.substring(start, end + 1)
        .trim { !it.isLetterOrDigit() }
        .takeIf { it.isNotBlank() }
}

/**
 * Passive stationary touch-and-hold detector (1500 ms).
 * Does NOT consume taps (< 1500 ms) or drag-to-select/scroll gestures (> touchSlop).
 */
fun Modifier.stationaryHoldObserver(
    key: Any?,
    holdDurationMs: Long = KINDLE_HOLD_DURATION_MS,
    onQuickTap: (() -> Unit)? = null,
    onStationaryHold: (Offset) -> Unit
): Modifier = pointerInput(key) {
    val touchSlop = viewConfiguration.touchSlop
    val pointerScope = this
    kotlinx.coroutines.coroutineScope {
        val coroutineScope = this
        pointerScope.awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val downPos = down.position
            val downUptimeMs = down.uptimeMillis
            var cancelled = false
            var movedPastSlop = false
            var holdTriggered = false

            val holdJob = coroutineScope.launch {
                delay(holdDurationMs)
                if (!cancelled && !holdTriggered) {
                    holdTriggered = true
                    onStationaryHold(downPos)
                }
            }

            try {
                while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change == null || !change.pressed) {
                        cancelled = true
                        holdJob.cancel()
                        val heldMs = (change?.uptimeMillis ?: downUptimeMs) - downUptimeMs
                        if (!movedPastSlop && !holdTriggered) {
                            if (heldMs >= holdDurationMs) {
                                holdTriggered = true
                                onStationaryHold(downPos)
                            } else {
                                onQuickTap?.invoke()
                            }
                        }
                        break
                    }
                    if ((change.position - downPos).getDistance() > touchSlop) {
                        movedPastSlop = true
                        cancelled = true
                        holdJob.cancel()
                        break
                    }
                }
            } finally {
                cancelled = true
                holdJob.cancel()
            }
        }
    }
}

@Composable
fun KindleInteractableText(
    text: AnnotatedString,
    style: TextStyle,
    modifier: Modifier = Modifier,
    onQuickTap: (() -> Unit)? = null,
    onWordHeld: (String) -> Unit
) {
    var layoutResult by remember(text) { mutableStateOf<TextLayoutResult?>(null) }
    val haptic = LocalHapticFeedback.current

    Text(
        text = text,
        style = style,
        onTextLayout = { layoutResult = it },
        modifier = modifier.stationaryHoldObserver(
            key = text,
            onQuickTap = onQuickTap
        ) { pos ->
            val layout = layoutResult ?: return@stationaryHoldObserver
            val rawOffset = layout.getOffsetForPosition(pos)
            val line = layout.getLineForVerticalPosition(pos.y).coerceIn(0, (layout.lineCount - 1).coerceAtLeast(0))
            val safeOffset = if (
                rawOffset >= text.text.length &&
                text.text.isNotEmpty() &&
                pos.x <= layout.getLineRight(line) + 24f
            ) {
                text.text.length - 1
            } else {
                rawOffset
            }
            val word = extractWordAtOffset(text.text, safeOffset)
            if (!word.isNullOrBlank()) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onWordHeld(word)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KindleDictionaryBottomCard(
    state: KindleDictionaryPopupState,
    onDismiss: () -> Unit,
    onSynonymClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EPustakTheme.palette
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var copiedNotice by remember(state.queryWord) { mutableStateOf(false) }

    AnimatedVisibility(
        visible = state.visible,
        enter = slideInVertically { it },
        exit = slideOutVertically { it },
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            shape = RoundedCornerShape(20.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.border),
            shadowElevation = if (palette.isFlatMatte) 0.dp else 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                val primaryEntry = state.entries.firstOrNull()

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = primaryEntry?.word ?: state.queryWord,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.text
                            )
                            if (primaryEntry != null) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = primaryEntry.phonetic,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.primary
                                )
                            }
                        }
                        if (primaryEntry != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .background(
                                            palette.primary.copy(alpha = 0.14f),
                                            RoundedCornerShape(6.dp)
                                        )
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = primaryEntry.partOfSpeech,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.primary
                                    )
                                }
                                if (!primaryEntry.lemma.equals(primaryEntry.word, ignoreCase = true)) {
                                    Text(
                                        text = "root: ${primaryEntry.lemma}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.secondaryText
                                    )
                                }
                                Text(
                                    text = "${primaryEntry.lookupDurationMs} ms",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.secondaryText
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val summary = buildString {
                                append(primaryEntry?.word ?: state.queryWord)
                                primaryEntry?.let {
                                    append(" ")
                                    append(it.phonetic)
                                    append(" (")
                                    append(it.partOfSpeech)
                                    append("): ")
                                    append(it.definition)
                                }
                            }
                            clipboard.setText(AnnotatedString(summary))
                            copiedNotice = true
                            scope.launch {
                                delay(1400)
                                copiedNotice = false
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy definition")
                        Spacer(Modifier.width(6.dp))
                        Text(if (copiedNotice) "Copied" else "Copy")
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close dictionary card")
                    }
                }

                if (state.isLoading) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = palette.primary)
                } else if (state.entries.isEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "No offline dictionary entry found for \"${state.queryWord}\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.secondaryText
                    )
                } else {
                    Spacer(Modifier.height(10.dp))
                    state.entries.take(4).forEachIndexed { idx, entry ->
                        if (idx > 0) Spacer(Modifier.height(10.dp))
                        Text(
                            text = "${idx + 1}. (${entry.partOfSpeech}) ${entry.definition}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.text
                        )
                        if (entry.usageExample.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "“${entry.usageExample}”",
                                style = MaterialTheme.typography.bodyMedium,
                                fontStyle = FontStyle.Italic,
                                color = palette.secondaryText
                            )
                        }
                    }

                    val allSynonyms = state.entries.flatMap { it.synonyms }.distinct().take(10)
                    if (allSynonyms.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Synonyms",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            allSynonyms.forEach { syn ->
                                AssistChip(
                                    onClick = { onSynonymClick(syn) },
                                    label = { Text(syn) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
