package `in`.satishyadav.epustak

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.os.Looper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import `in`.satishyadav.epustak.data.local.dictionary.OfflineDictionaryRepositoryImpl
import `in`.satishyadav.epustak.presentation.components.KindleInteractableText
import `in`.satishyadav.epustak.presentation.components.stationaryHoldObserver
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class DictionaryAndTouchGestureTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `dictionary db loads approx 120k entries and resolves inflections under 20 ms`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = (context as? EPustakApplication)?.container?.dictionaryRepository
            ?: OfflineDictionaryRepositoryImpl(context)
        repo.ensureReady().getOrThrow()

        val dbFile = File(context.noBackupFilesDir, "dictionary.db")
        assertTrue("dictionary.db should be copied to noBackupFilesDir", dbFile.exists())

        val totalRows = SQLiteDatabase.openDatabase(
            dbFile.absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY
        ).use { db ->
            db.rawQuery("SELECT COUNT(*) FROM dictionary;", null).use { c ->
                if (c.moveToFirst()) c.getInt(0) else 0
            }
        }
        assertTrue("Expected ~120,000 dictionary entries, got $totalRows", totalRows >= 100_000)

        // Warm-up SQLite page cache before latency check
        val queries = listOf("books", "running", "children", "happily", "reading")
        queries.forEach { repo.lookup(it).getOrThrow() }

        for (q in queries) {
            val results = repo.lookup(q).getOrThrow()
            assertTrue("Expected definition for '$q'", results.isNotEmpty())
            val first = results.first()
            assertTrue("Expected non-blank definition for '$q'", first.definition.isNotBlank())
            assertTrue(
                "Lookup for '$q' took ${first.lookupDurationMs}ms (>= 20ms)",
                first.lookupDurationMs < 20L
            )
        }
    }

    @Test
    fun `stationary_1 quick tap under 1500ms fires tap and not dictionary popup`() {
        var tapCount = 0
        val heldWords = mutableListOf<String>()
        val sampleText = "Reading books offline is remarkably fast"

        composeTestRule.setContent {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                SelectionContainer {
                    KindleInteractableText(
                        text = AnnotatedString(sampleText),
                        style = TextStyle(fontSize = 20.sp),
                        onQuickTap = { tapCount++ },
                        onWordHeld = { heldWords += it }
                    )
                }
            }
        }

        composeTestRule.onNodeWithText(sampleText).performTouchInput {
            down(center)
            advanceEventTime(100)
            up()
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()
        assertTrue("Quick tap must not trigger dictionary popup", heldWords.isEmpty())
        assertEquals(1, tapCount)
    }

    @Test
    fun `stationary_2 dragging past slop cancels 1500ms hold`() {
        var tapCount = 0
        val heldWords = mutableListOf<String>()
        val sampleText = "Reading books offline is remarkably fast"

        composeTestRule.setContent {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                SelectionContainer {
                    KindleInteractableText(
                        text = AnnotatedString(sampleText),
                        style = TextStyle(fontSize = 20.sp),
                        onQuickTap = { tapCount++ },
                        onWordHeld = { heldWords += it }
                    )
                }
            }
        }

        composeTestRule.onNodeWithText(sampleText).performTouchInput {
            down(centerLeft)
            advanceEventTime(450)
            moveBy(Offset(140f, 0f))
            advanceEventTime(1300)
            up()
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()
        assertTrue("Dragging must not trigger dictionary popup", heldWords.isEmpty())
        assertEquals(0, tapCount)
    }

    @Test
    fun `stationary_3a observer fires stationary hold callback at 1500ms`() {
        var tapCount = 0
        val heldPositions = mutableListOf<Offset>()

        composeTestRule.setContent {
            Box(
                modifier = Modifier
                    .size(160.dp)
                    .testTag("holdTarget")
                    .stationaryHoldObserver(
                        key = "target",
                        onQuickTap = { tapCount++ },
                        onStationaryHold = { heldPositions += it }
                    )
            )
        }

        composeTestRule.onNodeWithTag("holdTarget").performTouchInput {
            down(center)
            advanceEventTime(1600)
            up()
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()
        assertTrue("1500ms stationary hold must invoke onStationaryHold", heldPositions.isNotEmpty())
        assertEquals(0, tapCount)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `stationary_3b 1500ms stationary hold triggers dictionary word lookup`() {
        var tapCount = 0
        val heldWords = mutableListOf<String>()
        val sampleText = "Reading books offline"

        composeTestRule.setContent {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                SelectionContainer {
                    KindleInteractableText(
                        text = AnnotatedString(sampleText),
                        style = TextStyle(fontSize = 14.sp),
                        onQuickTap = { tapCount++ },
                        onWordHeld = { heldWords += it }
                    )
                }
            }
        }

        composeTestRule.onNodeWithText(sampleText).performTouchInput {
            down(center)
            advanceEventTime(1600)
            up()
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()
        assertTrue("1500ms stationary hold must trigger word lookup", heldWords.isNotEmpty())
        assertEquals(0, tapCount)
    }

    @Test
    fun `stationary_3c text hold without SelectionContainer triggers word lookup`() {
        var tapCount = 0
        val heldWords = mutableListOf<String>()
        val sampleText = "Reading books offline"

        composeTestRule.setContent {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                KindleInteractableText(
                    text = AnnotatedString(sampleText),
                    style = TextStyle(fontSize = 14.sp),
                    onQuickTap = { tapCount++ },
                    onWordHeld = { heldWords += it }
                )
            }
        }

        composeTestRule.onNodeWithText(sampleText).performTouchInput {
            down(center)
            advanceEventTime(1600)
            up()
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()
        assertTrue("1500ms stationary hold must trigger word lookup", heldWords.isNotEmpty())
        assertEquals(0, tapCount)
    }

    @Test
    fun `stationary_3g1 SelectionContainer 500ms press at center`() {
        val sampleText = "Reading books offline"
        composeTestRule.setContent {
            Box(modifier = Modifier.fillMaxWidth().padding(24.dp)) {
                SelectionContainer {
                    androidx.compose.material3.Text(
                        text = AnnotatedString(sampleText),
                        style = TextStyle(fontSize = 14.sp)
                    )
                }
            }
        }
        composeTestRule.onNodeWithText(sampleText).performTouchInput {
            down(center)
            advanceEventTime(500)
            up()
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()
    }

    @Test
    fun `stationary_3g2 SelectionContainer 1600ms press at centerLeft`() {
        val sampleText = "Reading books offline"
        composeTestRule.setContent {
            Box(modifier = Modifier.fillMaxWidth().padding(24.dp)) {
                SelectionContainer {
                    androidx.compose.material3.Text(
                        text = AnnotatedString(sampleText),
                        style = TextStyle(fontSize = 14.sp)
                    )
                }
            }
        }
        composeTestRule.onNodeWithText(sampleText).performTouchInput {
            down(centerLeft)
            advanceEventTime(1600)
            up()
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()
    }

    @Suppress("DEPRECATION")
    @Test
    fun `stationary_3g3 SelectionContainer 1600ms press with noop toolbar`() {
        val sampleText = "Reading books offline"
        val noopToolbar = object : TextToolbar {
            override val status: TextToolbarStatus = TextToolbarStatus.Hidden
            override fun hide() {}
            override fun showMenu(
                rect: Rect,
                onCopyRequested: (() -> Unit)?,
                onPasteRequested: (() -> Unit)?,
                onCutRequested: (() -> Unit)?,
                onSelectAllRequested: (() -> Unit)?
            ) {}
        }
        composeTestRule.setContent {
            CompositionLocalProvider(LocalTextToolbar provides noopToolbar) {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp)) {
                    SelectionContainer {
                        androidx.compose.material3.Text(
                            text = AnnotatedString(sampleText),
                            style = TextStyle(fontSize = 14.sp)
                        )
                    }
                }
            }
        }
        composeTestRule.onNodeWithText(sampleText).performTouchInput {
            down(center)
            advanceEventTime(1600)
            up()
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `stationary_3g bare SelectionContainer handles 1600ms press without crash`() {
        val sampleText = "Reading books offline"

        composeTestRule.setContent {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                SelectionContainer {
                    androidx.compose.material3.Text(
                        text = AnnotatedString(sampleText),
                        style = TextStyle(fontSize = 14.sp)
                    )
                }
            }
        }

        composeTestRule.onNodeWithText(sampleText).performTouchInput {
            down(center)
            advanceEventTime(1600)
            up()
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `stationary_3e box inside SelectionContainer fires hold at 1500ms`() {
        val heldPositions = mutableListOf<Offset>()

        composeTestRule.setContent {
            SelectionContainer {
                Box(
                    modifier = Modifier
                        .size(160.dp)
                        .testTag("selBox")
                        .stationaryHoldObserver(
                            key = "selBox",
                            onStationaryHold = { heldPositions += it }
                        )
                )
            }
        }

        composeTestRule.onNodeWithTag("selBox").performTouchInput {
            down(center)
            advanceEventTime(1600)
            up()
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()
        assertTrue("Box inside SelectionContainer must fire stationary hold", heldPositions.isNotEmpty())
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `stationary_3f observer outside SelectionContainer triggers hold at 1500ms`() {
        val heldPositions = mutableListOf<Offset>()
        val sampleText = "Reading books offline"

        composeTestRule.setContent {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .stationaryHoldObserver(
                        key = sampleText,
                        onStationaryHold = { heldPositions += it }
                    )
            ) {
                SelectionContainer {
                    androidx.compose.material3.Text(
                        text = AnnotatedString(sampleText),
                        style = TextStyle(fontSize = 14.sp)
                    )
                }
            }
        }

        composeTestRule.onNodeWithText(sampleText).performTouchInput {
            down(center)
            advanceEventTime(1600)
            up()
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()
        assertTrue("Observer outside SelectionContainer must fire stationary hold", heldPositions.isNotEmpty())
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `stationary_3d selection container fires hold at 1500ms before up`() {
        var tapCount = 0
        val heldWords = mutableListOf<String>()
        val sampleText = "Reading books offline"

        composeTestRule.setContent {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                SelectionContainer {
                    KindleInteractableText(
                        text = AnnotatedString(sampleText),
                        style = TextStyle(fontSize = 14.sp),
                        onQuickTap = { tapCount++ },
                        onWordHeld = { heldWords += it }
                    )
                }
            }
        }

        composeTestRule.onNodeWithText(sampleText).performTouchInput {
            down(center)
        }
        composeTestRule.mainClock.advanceTimeBy(1600)
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(1600, TimeUnit.MILLISECONDS)
        composeTestRule.waitForIdle()
        assertTrue("1500ms hold inside SelectionContainer must fire before finger lifts", heldWords.isNotEmpty())
        assertEquals(0, tapCount)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `stationary_4 combined tap drag and 1500ms hold flow`() {
        var tapCount = 0
        val heldWords = mutableListOf<String>()
        val sampleText = "Reading books offline"

        composeTestRule.setContent {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                SelectionContainer {
                    KindleInteractableText(
                        text = AnnotatedString(sampleText),
                        style = TextStyle(fontSize = 14.sp),
                        onQuickTap = { tapCount++ },
                        onWordHeld = { heldWords += it }
                    )
                }
            }
        }

        // 1. Quick tap (< 1500ms) should NOT trigger dictionary popup, and should pass quick tap
        composeTestRule.onNodeWithText(sampleText).performTouchInput {
            down(center)
            advanceEventTime(100)
            up()
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()
        assertTrue("Quick tap must not trigger dictionary popup", heldWords.isEmpty())
        assertEquals(1, tapCount)

        // 2. Dragging (> touchSlop) should cancel 1500ms hold and allow normal drag selection
        composeTestRule.onNodeWithText(sampleText).performTouchInput {
            down(centerLeft)
            advanceEventTime(450)
            moveBy(Offset(100f, 0f))
            advanceEventTime(1300)
            up()
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()
        assertTrue("Dragging must not trigger dictionary popup", heldWords.isEmpty())
        assertEquals(1, tapCount)

        // 3. Stationary hold for 1500ms must trigger the Kindle dictionary popup
        composeTestRule.onNodeWithText(sampleText).performTouchInput {
            down(center)
            advanceEventTime(1600)
            up()
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()
        assertTrue("1500ms stationary hold must trigger word lookup", heldWords.isNotEmpty())
    }
}
