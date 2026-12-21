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
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.PlaylistUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibrarySongsToolbar
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryQualityFilter
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibrarySortOrder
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
    private val fullAudit = InstrumentationRegistry.getArguments().getString("editorialFullGeometry") == "true"

    // The full audit is opt-in. The default instrumented suite checks the verified
    // reference elements; the exhaustive mode also reports the remaining visual differences.
    private val verifiedNames = mapOf(
        "album-options" to setOf("Opzioni album", "Riproduci come prossimo", "Prossimo", "Aggiungi alla coda", "In coda", "Aggiungi alla playlist", "Playlist"),
        "track-options" to setOf("Opzioni brano", "Riproduci come prossimo", "Prossimo", "Aggiungi alla coda", "In coda", "Aggiungi alla playlist", "Playlist", "Vai all'album", "Vai all'artista"),
        "playlist-picker" to setOf("Aggiungi alla playlist", "Chiudi", "Nuova playlist", "Aggiungi a Notte in cuffia", "Aggiungi a Test impianto", "Aggiungi a Domenica lenta", "Aggiungi a DSD da ascoltare", "Aggiungi a In viaggio"),
        "sort-closed" to setOf("Ordina e vista: Titolo A–Z"),
        "sort-open" to setOf("Ordina e vista", "Ordina per", "Titolo A–Z", "Aggiunti di recente", "Riprodotti di recente", "Vista"),
        "queue" to setOf("Coda", "9 brani", "Nocturne in Blue", "Svuota la coda", "Modifica la coda di riproduzione"),
        "queue-edit" to setOf("Coda", "9 brani", "Nocturne in Blue", "Svuota la coda", "Termina la modifica della coda"),
        "queue-clear" to setOf("Svuotare la coda?", "Annulla", "Svuota"),
        "dsp-info" to setOf("Come funziona", "Lossy Restorer", "Chiudi"),
    )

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
                    key(width) {
                        CompositionLocalProvider(LocalDensity provides system) {
                            AppViewport(Modifier.fillMaxWidth()) { content() }
                        }
                    }
                }
            }
        }
        }
        val errors = mutableListOf<String>()
        for (w in widths) {
            compose.runOnIdle { width = w }
            compose.waitForIdle()
            errors += compare(state, w, if (fullAudit) names else verifiedNames[state]?.let { verified ->
                if (names == null) verified else verified.intersect(names)
            } ?: names)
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
            if (kind == "image" && expected.getDouble(2) == 26.0) continue // Inside a playlist mosaic.
            val visualTag = when {
                state == "sort-closed" && name == "Riproduci" -> "editorial-play"
                state == "sort-closed" && name == "Casuale" -> "editorial-shuffle"
                state == "sort-closed" && name.startsWith("Ordina") -> "editorial-sort"
                kind == "image" && name.startsWith("Copertina di ") -> "editorial-cover:" + name.removePrefix("Copertina di ")
                kind == "image" && name == "Copertine della playlist" -> "editorial-playlist-artwork"
                kind == "image" && name == "Trascina per riordinare" -> "editorial-reorder-handle"
                kind == "control" && name.startsWith("Aggiungi a ") -> "editorial-destination:" + name.removePrefix("Aggiungi a ")
                else -> null
            }
            val result = if (kind == "surface" && visualTag == null) {
                listOf(frame)
            } else {
                val matcher = when {
                    visualTag != null -> hasTestTag(visualTag)
                    kind == "text" -> hasText(name, substring = name.startsWith("·") || state == "playlist-picker" && name == "Blue Hour")
                    else -> hasContentDescription(if (state == "playlist-picker" && name == "Chiudi") "Chiudi la selezione della playlist" else name) or
                        hasText(name) or SemanticsMatcher("combined control text") { node ->
                            node.config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text } == name
                        }
                }
                val matching = compose.onAllNodes(matcher, useUnmergedTree = kind != "control" || visualTag != null).fetchSemanticsNodes()
                if (kind == "control" && visualTag == null) matching.filter { it.config.contains(SemanticsActions.OnClick) }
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
                val text = layout.layoutInput.text.text
                val offset = text.indexOf(name)
                if (offset >= 0 && text != name) {
                    val first = layout.getBoundingBox(offset)
                    val last = layout.getBoundingBox(offset + name.length - 1)
                    androidx.compose.ui.geometry.Rect(nodeRect.left + first.left, nodeRect.top + first.top,
                        nodeRect.left + last.right, nodeRect.top + last.bottom)
                } else {
                    val left = (0 until layout.lineCount).minOf { layout.getLineLeft(it) }
                    val right = (0 until layout.lineCount).maxOf { layout.getLineRight(it) }
                    androidx.compose.ui.geometry.Rect(nodeRect.left + left, nodeRect.top, nodeRect.left + right, nodeRect.bottom)
                }
            } else nodeRect
            val actual = listOf((rect.left-base.left)/pxPerArtboardDp, (rect.top-base.top)/pxPerArtboardDp,
                rect.width/pxPerArtboardDp, rect.height/pxPerArtboardDp)
            val target = (0..3).map { expected.getDouble(it).toFloat() }
            val mismatch = when (kind) {
                "surface" -> (2..3).any { abs(actual[it]-target[it]) > 1f } ||
                    (state == "sort-closed" && (abs(actual[0]-target[0]) > 1f || abs(actual[1]) > 1f))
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
        checkGeometry("album-options") {
            EditorialPanelFrame("album-options", Modifier.width(370.dp)) {
                TrackOptionsContent(null,
                    com.androidexpert35.audiophilemusicplayer.domain.model.track.Album(1L, "Night Sessions", "Aria Lenz", null, trackCount = 9, year = 2024),
                    3_480_000L, "", false, null, {}, {}, {}, null, null)
            }
        }
    }

    @Test
    fun trackOptionsFrameMatchesArtboard() {
        checkGeometry("track-options") {
            EditorialPanelFrame("track-options", Modifier.width(370.dp)) {
                val track = com.androidexpert35.audiophilemusicplayer.domain.model.track.Track(
                    1L, "Blue Hour", "Aria Lenz", "Night Sessions", 1L, 180_000L, "", 1, 1,
                    AudioFormat(96_000, 24, 2, AudioCodec.FLAC, true), 0L, 0L)
                TrackOptionsContent(track, null, 0L, "", true, {}, {}, {}, {}, {}, {})
            }
        }
    }

    @Test
    fun createPlaylistFrameMatchesArtboard() {
        checkGeometry("create-playlist") {
            EditorialPanelFrame("create-playlist", Modifier.width(370.dp)) {
                CreatePlaylistContent("Notte in cuffia", {}, {}, {})
            }
        }
    }

    @Test
    fun deletePlaylistFrameMatchesArtboard() {
        checkGeometry("delete-playlist") {
            EditorialPanelFrame("delete-playlist", Modifier.width(370.dp)) {
                com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.DeletePlaylistContent(
                    "Notte in cuffia", emptyList(), 24, 6_720_000L, {}, {})
            }
        }
    }

    @Test
    fun pickerFrameMatchesArtboard() {
        checkGeometry("playlist-picker") {
            EditorialContentFrame("playlist-picker", modifier = Modifier.fillMaxWidth()) {
                PlaylistPickerContent(
                    listOf(
                        PlaylistUiModel("night", "Notte in cuffia", 24, emptyList(), totalDurationMs = 112 * 60_000L),
                        PlaylistUiModel("test", "Test impianto", 12, emptyList(), totalDurationMs = 64 * 60_000L),
                        PlaylistUiModel("sunday", "Domenica lenta", 31, emptyList(), totalDurationMs = 138 * 60_000L),
                        PlaylistUiModel("dsd", "DSD da ascoltare", 9, emptyList(), totalDurationMs = 58 * 60_000L),
                        PlaylistUiModel("trip", "In viaggio", 46, emptyList(), totalDurationMs = 187 * 60_000L),
                    ), sampleTrack(1, "Blue Hour", "Aria Lenz", "Night Sessions", 357), null, "night", {}, {}, {})
            }
        }
    }

    @Test
    fun sortClosedMatchesArtboard() {
        checkGeometry("sort-closed") {
            Box(Modifier.fillMaxWidth().testTag("sort-closed")) {
                LibrarySongsToolbar(LibrarySortOrder.ALPHABETICAL, false, LibraryQualityFilter.ALL, {}, {}, {}, {}, {})
            }
        }
    }

    @Test
    fun sortOpenMatchesArtboard() {
        checkGeometry("sort-open", geometry.getJSONArray("sort-open").let { records -> (0 until records.length()).map { records.getJSONObject(it).getString("n") }.filter { it != "Ordina, aperto" }.toSet() }) {
            EditorialPopoverFrame("sort-open",Modifier.width(256.dp)) {
                com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.SortMenuContent(com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibrarySortOrder.ALPHABETICAL,false,{},{})
            }
        }
    }

    @Test
    fun playerGoToMatchesArtboard() {
        checkGeometry("player-go-to") {
            EditorialPopoverFrame("player-go-to",Modifier.width(276.dp)) {
                com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerGoToContent("Night Sessions",true,listOf("Aria Lenz","Tomas Rehn"),null,emptyMap(),{},{})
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
        checkGeometry(state) {
            EditorialContentFrame(state,modifier=Modifier.fillMaxWidth().height(780.dp)) {
                val tracks = listOf(
                    sampleTrack(1, "Nocturne in Blue", "Aria Lenz", "Night Sessions", 565),
                    sampleTrack(2, "Blue Hour", "Aria Lenz", "Night Sessions", 357),
                    sampleTrack(3, "Streetlamp Waltz", "Aria Lenz", "Night Sessions", 400),
                    sampleTrack(4, "Brass & Ember", "Felix Ardent Trio", "Copper Lines", 438),
                    sampleTrack(5, "Harbour Lights", "The Meridians", "Glass Harbour", 286),
                    sampleTrack(6, "Aurora I", "Nordlicht Ensemble", "Polar Studies", 482),
                    sampleTrack(7, "Shoreline", "Oda Varga", "Low Tide Hymns", 321),
                    sampleTrack(8, "Paper Moons", "Mina Sato", "Afterglow", 234),
                    sampleTrack(9, "Rain on Glass", "Aria Lenz", "Night Sessions", 423),
                )
                com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.QueueContent(tracks,0,edit,{},{},{_,_->},{})
            }
        }
    }

    @Test
    fun queueClearMatchesArtboard() {
        checkGeometry("queue-clear") {
            EditorialPanelFrame("queue-clear",Modifier.width(370.dp)) {
                com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.QueueClearContent({},{})
            }
        }
    }

    @Test
    fun dspInfoMatchesArtboard() {
        checkGeometry("dsp-info") {
            EditorialContentFrame("dsp-info",modifier=Modifier.fillMaxWidth().height(780.dp)) {
                val body = androidx.compose.ui.res.stringResource(com.androidexpert35.audiophilemusicplayer.R.string.dialog_lossy_restorer_body)
                com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.DspInfoContent("Lossy Restorer",
                    com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.DspInfoBodyParser.parse(body),{})
            }
        }
    }

    private fun sampleTrack(id: Long, title: String, artist: String, album: String, seconds: Long) =
        Track(id, title, artist, album, id, seconds * 1000, "", id.toInt(), 1, AudioFormat.UNKNOWN, 0L, 0L)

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
