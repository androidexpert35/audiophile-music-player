package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import android.content.res.Configuration
import java.util.Locale
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs

/** Checks Editorial frame dimensions against the measured 390 dp design artboard. */
class EditorialMenuGeometryTest {
    @get:Rule val compose = createComposeRule()
    private val geometry = JSONObject(
        InstrumentationRegistry.getInstrumentation().context.assets
            .open("menus-editorial/geometry.json").bufferedReader().use { it.readText() }
    )
    private val widths = listOf(360, 384, 390, 411, 432)

    /** Runs a frame at five simulated display widths without changing the emulator resolution. */
    internal fun checkGeometry(
        state: String,
        names: Set<String>? = null,
        fontScale: Float = 1f,
        content: @Composable () -> Unit,
    ) {
        var width by mutableIntStateOf(widths.first())
        compose.setContent {
            val context = LocalContext.current
            val localized = remember(context) {
                val configuration = Configuration(context.resources.configuration).apply { setLocale(Locale.ITALIAN) }
                context.createConfigurationContext(configuration)
            }
            CompositionLocalProvider(
                LocalContext provides localized,
                LocalConfiguration provides localized.resources.configuration,
                LocalResources provides localized.resources,
            ) {
            AudiophileMusicPlayerTheme {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val physicalWidth = constraints.maxWidth
                    val system = Density(physicalWidth / width.toFloat(), fontScale)
                    CompositionLocalProvider(LocalDensity provides system) {
                        CompositionLocalProvider(LocalDensity provides Density(system.density * width / 390f, fontScale)) { content() }
                    }
                }
            }
        }
        }
        val errors = mutableListOf<String>()
        for (w in widths) {
            compose.runOnIdle { width = w }
            compose.waitForIdle()
            errors += compare(state, w, names)
        }
        assertTrue(errors.joinToString("\n"), errors.isEmpty())
    }

    private fun compare(state: String, width: Int, names: Set<String>?): List<String> {
        val records = geometry.getJSONArray(state)
        val frame = compose.onNodeWithTag(state, useUnmergedTree = true).fetchSemanticsNode()
        val base = frame.boundsInRoot
        val root = compose.onRoot(useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val pxPerArtboardDp = root.width / 390f
        val errors = mutableListOf<String>()
        val indices = mutableMapOf<Pair<String, String>, Int>()
        for (i in 0 until records.length()) {
            val item = records.getJSONObject(i)
            val name = item.getString("n")
            val kind = item.getString("k")
            if (name.isBlank() || (names != null && name !in names)) continue
            val expected = item.optJSONArray("b") ?: item.optJSONArray("screen") ?: continue
            val result = if (kind == "surface") {
                listOf(frame)
            } else {
                val matcher = if (kind == "text") hasText(name, substring = false)
                else hasContentDescription(name) or hasText(name)
                val matching = compose.onAllNodes(matcher, useUnmergedTree = kind != "control").fetchSemanticsNodes()
                if (kind == "control") matching.filter { it.config.contains(SemanticsProperties.Role) }
                    .ifEmpty { matching } else matching
            }
            val key = kind to name
            val index = indices.getOrDefault(key, 0)
            indices[key] = index + 1
            val node = result.getOrNull(index)
            if (node == null) {
                errors += "$state $width $name expected $expected actual missing"
                continue
            }
            val nodeRect = node.boundsInRoot
            val layouts = mutableListOf<TextLayoutResult>()
            val rect = if (kind == "text" && node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts) == true && layouts.isNotEmpty()) {
                val layout = layouts.first()
                val left = (0 until layout.lineCount).minOf { layout.getLineLeft(it) }
                val right = (0 until layout.lineCount).maxOf { layout.getLineRight(it) }
                androidx.compose.ui.geometry.Rect(nodeRect.left + left, nodeRect.top, nodeRect.left + right, nodeRect.bottom)
            } else nodeRect
            val actual = listOf((rect.left-base.left)/pxPerArtboardDp, (rect.top-base.top)/pxPerArtboardDp,
                rect.width/pxPerArtboardDp, rect.height/pxPerArtboardDp)
            val target = (0..3).map { expected.getDouble(it).toFloat() }
            val mismatch = when (kind) {
                "surface" -> (2..3).any { abs(actual[it]-target[it]) > 1f }
                "text" -> abs(actual[0]+actual[2]/2-target[0]-target[2]/2)>1.5f ||
                    abs(actual[1]+actual[3]/2-target[1]-target[3]/2)>1.5f
                else -> (0..3).any { abs(actual[it]-target[it])>1f }
            }
            if (mismatch) errors += "$state $width $name expected $target actual $actual"
        }
        return errors
    }

    @Test
    fun confirmationButtonsMatchArtboard() {
        checkGeometry("queue-clear", setOf("Annulla", "Svuota")) {
            EditorialPanelFrame("queue-clear", Modifier.width(370.dp)) {
                Column(Modifier.padding(horizontal = 8.dp)) {
                    Spacer(Modifier.height(112.dp))
                    EditorialDialogButtons("Annulla", "Svuota", {}, {}, danger = true)
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }

    @Test
    fun wrongPaddingIsDetected() {
        val failure = runCatching {
            checkGeometry("queue-clear", setOf("Annulla", "Svuota")) {
                EditorialPanelFrame("queue-clear", Modifier.width(370.dp)) {
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        Spacer(Modifier.height(112.dp))
                        EditorialDialogButtons("Annulla", "Svuota", {}, {}, danger = true)
                    }
                }
            }
        }.exceptionOrNull()
        assertTrue(failure is AssertionError)
    }

    @Test
    fun albumOptionsFrameMatchesArtboard() {
        checkGeometry("album-options", setOf("Opzioni album")) {
            EditorialPanelFrame("album-options", Modifier.width(370.dp)) {
                TrackOptionsContent(null,
                    com.androidexpert35.audiophilemusicplayer.domain.model.track.Album(1L, "Night Sessions", "Aria Lenz", null, trackCount = 9, year = 2024),
                    3_480_000L, "", false, null, {}, {}, {}, null, null)
            }
        }
    }

    @Test
    fun trackOptionsFrameMatchesArtboard() {
        checkGeometry("track-options", setOf("Opzioni brano")) {
            EditorialPanelFrame("track-options", Modifier.width(370.dp)) {
                val track = com.androidexpert35.audiophilemusicplayer.domain.model.track.Track(
                    1L, "Blue Hour", "Aria Lenz", "Night Sessions", 1L, 180_000L, "", 1, 1,
                    com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat.UNKNOWN, 0L, 0L)
                TrackOptionsContent(track, null, 0L, "", true, {}, {}, {}, {}, {}, {})
            }
        }
    }

    @Test
    fun createPlaylistFrameMatchesArtboard() {
        checkGeometry("create-playlist", setOf("Crea playlist")) {
            EditorialPanelFrame("create-playlist", Modifier.width(370.dp)) {
                CreatePlaylistContent("Notte in cuffia", {}, {}, {})
            }
        }
    }

    @Test
    fun deletePlaylistFrameMatchesArtboard() {
        checkGeometry("delete-playlist", setOf("Elimina playlist")) {
            EditorialPanelFrame("delete-playlist", Modifier.width(370.dp)) {
                com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.DeletePlaylistContent(
                    "Notte in cuffia", emptyList(), 24, 6_720_000L, {}, {})
            }
        }
    }

    @Test
    fun pickerFrameMatchesArtboard() {
        checkGeometry("playlist-picker", setOf("Aggiungi alla playlist")) {
            EditorialContentFrame("playlist-picker", modifier = Modifier.fillMaxWidth()) {
                PlaylistPickerContent(
                    listOf("Notte in cuffia", "Test impianto", "Domenica lenta", "DSD da ascoltare", "In viaggio").map {
                        com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.PlaylistUiModel(it, it, 24, emptyList())
                    }, null, null, null, {}, {}, {})
            }
        }
    }

    @Test
    fun sortClosedMatchesArtboard() {
        checkGeometry("sort-closed", setOf("Ordina e vista: Titolo A–Z")) {
            Box(Modifier.width(93.5.dp).testTag("sort-closed")) {
                com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.SortPill(false,false,"Ordina e vista: Titolo A–Z",{})
            }
        }
    }

    @Test
    fun sortOpenMatchesArtboard() {
        checkGeometry("sort-open", setOf("Ordina e vista", "Ordina per", "Titolo A–Z")) {
            EditorialPopoverFrame("sort-open",Modifier.width(256.dp)) {
                com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.SortMenuContent(com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibrarySortOrder.ALPHABETICAL,false,{},{})
            }
        }
    }

    @Test
    fun playerGoToMatchesArtboard() {
        checkGeometry("player-go-to",setOf("Vai a","Night Sessions","Aria Lenz","Tomas Rehn")) {
            EditorialPopoverFrame("player-go-to",Modifier.width(276.dp)) {
                com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerGoToContent("Night Sessions",true,listOf("Aria Lenz","Tomas Rehn"),null,{},{})
            }
        }
    }

    @Test
    fun queueMatchesArtboard() {
        queueGeometry(false)
    }

    @Test
    fun queueEditMatchesArtboard() {
        queueGeometry(true)
    }

    private fun queueGeometry(edit: Boolean) {
        val state = if(edit) "queue-edit" else "queue"
        checkGeometry(state,setOf("Coda","9 brani","Nocturne in Blue")) {
            EditorialContentFrame(state,modifier=Modifier.fillMaxWidth().height(780.dp)) {
                val tracks = List(9) { i ->
                    com.androidexpert35.audiophilemusicplayer.domain.model.track.Track(
                        i.toLong(), if(i==0) "Nocturne in Blue" else "Blue Hour", "Aria Lenz", "Night Sessions", 1L,
                        565_000L, "", i+1, 1, com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat.UNKNOWN,0L,0L)
                }
                com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.QueueContent(tracks,0,edit,{},{},{_,_->},{})
            }
        }
    }

    @Test
    fun queueClearMatchesArtboard() {
        checkGeometry("queue-clear",setOf("Svuotare la coda?","Annulla","Svuota")) {
            EditorialPanelFrame("queue-clear",Modifier.width(370.dp)) {
                com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.QueueClearContent({},{})
            }
        }
    }

    @Test
    fun dspInfoMatchesArtboard() {
        checkGeometry("dsp-info",setOf("Come funziona","Lossy Restorer")) {
            EditorialContentFrame("dsp-info",modifier=Modifier.fillMaxWidth().height(780.dp)) {
                val body = androidx.compose.ui.res.stringResource(com.androidexpert35.audiophilemusicplayer.R.string.dialog_lossy_restorer_body)
                com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.DspInfoContent("Lossy Restorer",
                    com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.DspInfoBodyParser.parse(body),{})
            }
        }
    }

    @Test
    fun largeFontItalian() = checkLargeFont(Locale.ITALIAN)

    @Test
    fun largeFontEnglish() = checkLargeFont(Locale.ENGLISH)

    private fun checkLargeFont(locale: Locale) {
        var page by mutableIntStateOf(0)
        compose.setContent {
            val context = LocalContext.current
            val localized = remember(context) {
                val configuration = Configuration(context.resources.configuration).apply {
                    setLocale(locale)
                    fontScale = 1.3f
                }
                context.createConfigurationContext(configuration)
            }
            CompositionLocalProvider(
                LocalContext provides localized,
                LocalResources provides localized.resources,
                LocalConfiguration provides localized.resources.configuration,
            ) {
                AudiophileMusicPlayerTheme {
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        CompositionLocalProvider(LocalDensity provides Density(constraints.maxWidth / 390f, 1.3f)) {
                            val track = com.androidexpert35.audiophilemusicplayer.domain.model.track.Track(
                                1L, "Blue Hour", "Aria Lenz", "Night Sessions", 1L, 180_000L, "", 1, 1,
                                com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat.UNKNOWN, 0L, 0L,
                            )
                            when (page) {
                                0 -> com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibrarySongsToolbar(
                                    com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibrarySortOrder.ALPHABETICAL,
                                    false,
                                    com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryQualityFilter.ALL,
                                    {}, {}, {}, {}, {},
                                )
                                1 -> EditorialPanelFrame("track-options", Modifier.width(370.dp)) {
                                    TrackOptionsContent(track, null, 0L, "", true, {}, {}, {}, {}, {}, {})
                                }
                                2 -> EditorialContentFrame("playlist-picker", modifier = Modifier.fillMaxWidth()) {
                                    PlaylistPickerContent(
                                        listOf("Notte in cuffia", "Test impianto").map {
                                            com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.PlaylistUiModel(it, it, 24, emptyList())
                                        }, track, null, null, {}, {}, {},
                                    )
                                }
                                3 -> EditorialPanelFrame("delete-playlist", Modifier.width(370.dp)) {
                                    com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.DeletePlaylistContent(
                                        "Notte in cuffia", emptyList(), 24, 6_720_000L, {}, {},
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        val play = if (locale == Locale.ITALIAN) "Riproduci" else "Play"
        val shuffle = if (locale == Locale.ITALIAN) "Casuale" else "Shuffle"
        val sortDescription = if (locale == Locale.ITALIAN) "Ordina e vista:" else "Sort and view:"
        val playBounds = compose.onNodeWithText(play).fetchSemanticsNode().boundsInRoot
        val shuffleBounds = compose.onNodeWithText(shuffle).fetchSemanticsNode().boundsInRoot
        val sortBounds = compose.onNodeWithContentDescription(sortDescription, substring = true).fetchSemanticsNode().boundsInRoot
        assertTrue("Toolbar controls overlap at 1.3 (locale = $locale)",
            playBounds.right <= shuffleBounds.left && shuffleBounds.right <= sortBounds.left)
        assertTrue("Toolbar controls no longer share a row (locale = $locale)",
            abs(playBounds.center.y - shuffleBounds.center.y) <= 1f &&
                abs(playBounds.center.y - sortBounds.center.y) <= 1f)
        for (index in 0..3) {
            compose.runOnIdle { page = index }
            compose.waitForIdle()
            val nodes = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
                useUnmergedTree = true).fetchSemanticsNodes()
            val clipped = nodes.flatMap { node ->
                val layouts = mutableListOf<TextLayoutResult>()
                node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
                layouts.filter { layout ->
                    layout.didOverflowHeight || (0 until layout.lineCount).any { line ->
                        layout.isLineEllipsized(line) ||
                            layout.getLineRight(line) > layout.size.width + 1f ||
                            layout.getLineLeft(line) < -1f
                    }
                }.map { it.layoutInput.text.text }
            }
            assertTrue("Text overflow (page $index, locale $locale): $clipped", clipped.isEmpty())
        }
    }
}


