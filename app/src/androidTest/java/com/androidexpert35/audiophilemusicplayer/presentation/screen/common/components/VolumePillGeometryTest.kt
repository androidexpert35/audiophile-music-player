package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.platform.app.InstrumentationRegistry
import java.util.Locale
import kotlin.math.abs
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Checks the volume pill against the measured 390 dp artboard (`volume-editorial/geometry.json`).
 *
 * The real `UsbVolumeOverlay` is rendered at five simulated widths by changing the system
 * density, so no `wm size` is needed. Positions are read from the semantics tree, converted
 * to artboard dp and compared relative to the pill.
 */
class VolumePillGeometryTest {
    @get:Rule
    val compose = createComposeRule()

    private val geometry = JSONObject(
        InstrumentationRegistry.getInstrumentation().context.assets
            .open("volume-editorial/geometry.json").bufferedReader().use { it.readText() }
    )

    /** Hosts the overlay once; tests switch state and width afterwards. */
    private fun hosted(
        current: MutableState<VolumeTestState>,
        width: MutableIntState,
        fontScale: Float = 1f,
        locale: Locale = Locale.ITALIAN,
    ) = compose.setVolumeHost(width, fontScale, locale) {
        val state = current.value
        UsbVolumeOverlay(
            isVisible = true,
            volumePct = state.pct,
            onVolumeChange = {},
            isDsdLocked = state.isDsd,
            isUsbMode = state.isUsb,
        )
    }

    private fun checkAllWidths(fontScale: Float) {
        val errors = mutableListOf<String>()
        val width = mutableIntStateOf(VolumeTestWidths.first())
        val current = mutableStateOf(VolumeTestStates.first())
        hosted(current, width, fontScale)
        for (state in VolumeTestStates) {
            compose.runOnIdle { current.value = state }
            for (w in VolumeTestWidths) {
                compose.runOnIdle { width.intValue = w }
                compose.waitForIdle()
                errors += compare(state, w, fontScale)
            }
        }
        assertTrue(errors.joinToString("\n"), errors.isEmpty())
    }

    @Test
    fun allStatesMatchArtboardAtAllWidths() = checkAllWidths(fontScale = 1f)

    @Test
    fun enlargedSystemFontScaleChangesNothing() {
        val errors = mutableListOf<String>()
        val current = mutableStateOf(VolumeTestStates.first())
        hosted(current, mutableIntStateOf(390), fontScale = 1.3f)
        for (state in VolumeTestStates) {
            compose.runOnIdle { current.value = state }
            compose.waitForIdle()
            errors += compare(state, 390, 1.3f)
        }
        assertTrue(errors.joinToString("\n"), errors.isEmpty())
    }

    private fun pill(): Rect =
        compose.onNodeWithTag(VolumePillTag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    private fun bounds(tag: String): Rect =
        compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    /** The thumb box has no width, so its semantics bounds are empty: use position and size. */
    private fun thumbCenter(): Offset {
        val node = compose.onNodeWithTag(VolumeThumbTag, useUnmergedTree = true).fetchSemanticsNode()
        return node.positionInRoot + Offset(node.size.width / 2f, node.size.height / 2f)
    }

    private fun compare(state: VolumeTestState, width: Int, fontScale: Float): List<String> {
        val records: JSONArray = geometry.getJSONArray(state.key)
        val tag = "${state.key} W=$width fs=$fontScale"
        val errors = mutableListOf<String>()
        val pill = pill()
        val px = compose.onRoot(useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.width / 390f

        if (abs(pill.left / px - 10f) > 1f || abs(pill.width / px - 370f) > 1f) {
            errors += "$tag pill expected x=10 w=370 actual x=${pill.left / px} w=${pill.width / px}"
        }

        fun rel(r: Rect) = listOf((r.left - pill.left) / px, (r.top - pill.top) / px, r.width / px, r.height / px)
        fun shape(name: String, actual: List<Float>, expected: List<Float>) {
            if ((0..3).any { abs(actual[it] - expected[it]) > 1f }) {
                errors += "$tag $name expected $expected actual $actual"
            }
        }

        var boxIndex = 0
        for (i in 0 until records.length()) {
            val item = records.getJSONObject(i)
            val expected = (item.optJSONArray("b") ?: continue).let { a -> (0..3).map { a.getDouble(it).toFloat() } }
            when (item.getString("k")) {
                "icon" -> shape("icon", rel(bounds(VolumeIconTag)), expected)
                "box" -> {
                    if (state.isDsd) {
                        shape("circle", rel(bounds(VolumeDsdCircleTag)), expected)
                    } else {
                        val track = bounds(VolumeTrackTag)
                        val actual = when (boxIndex) {
                            0 -> rel(track)
                            1 -> rel(
                                Rect(
                                    track.left, track.top,
                                    track.left + editorialSliderActiveWidth(track.width, state.pct / 100f),
                                    track.bottom,
                                ),
                            )
                            else -> {
                                val c = thumbCenter()
                                rel(Rect(c.x - 6 * px, c.y - 6 * px, c.x + 6 * px, c.y + 6 * px))
                            }
                        }
                        shape("box#$boxIndex", actual, expected)
                        boxIndex++
                    }
                }
                "text" -> {
                    val name = item.getString("n")
                    val actual = rel(textBounds(name))
                    val isDb = name.endsWith("dB") || name == "Muto"
                    val dx = if (isDb) {
                        abs((actual[0] + actual[2]) - (expected[0] + expected[2]))
                    } else {
                        abs((actual[0] + actual[2] / 2) - (expected[0] + expected[2] / 2))
                    }
                    val dy = abs((actual[1] + actual[3] / 2) - (expected[1] + expected[3] / 2))
                    if (dx > 1.5f || dy > 1.5f) errors += "$tag text '$name' expected $expected actual $actual"
                }
            }
        }
        return errors
    }

    private fun textBounds(name: String): Rect {
        val node = compose.onAllNodes(hasText(name, substring = false), useUnmergedTree = true)
            .fetchSemanticsNodes().firstOrNull() ?: return Rect.Zero
        val layouts = mutableListOf<TextLayoutResult>()
        val box = node.boundsInRoot
        if (node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts) == true &&
            layouts.isNotEmpty()
        ) {
            val layout = layouts.first()
            val left = (0 until layout.lineCount).minOf { layout.getLineLeft(it) }
            val right = (0 until layout.lineCount).maxOf { layout.getLineRight(it) }
            return Rect(box.left + left, box.top, box.left + right, box.bottom)
        }
        return box
    }

    @Test
    fun englishStringsNeitherOverlapNorGetCut() {
        val errors = mutableListOf<String>()
        val width = mutableIntStateOf(VolumeTestWidths.first())
        val current = mutableStateOf(VolumeTestStates.first())
        hosted(current, width, locale = Locale.ENGLISH)
        for (state in VolumeTestStates) {
            compose.runOnIdle { current.value = state }
            for (w in VolumeTestWidths) {
                compose.runOnIdle { width.intValue = w }
                compose.waitForIdle()
                val pill = pill()
                val nodes = compose.onAllNodes(
                    SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true,
                ).fetchSemanticsNodes()
                val rects = mutableListOf<Pair<String, Rect>>()
                for (node in nodes) {
                    val text = node.config[SemanticsProperties.Text].joinToString("") { it.text }
                    val layouts = mutableListOf<TextLayoutResult>()
                    node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
                    val cut = layouts.any { layout ->
                        layout.didOverflowHeight || (0 until layout.lineCount).any { line ->
                            layout.isLineEllipsized(line) ||
                                layout.getLineRight(line) > layout.size.width + 1f ||
                                layout.getLineLeft(line) < -1f
                        }
                    }
                    if (cut) errors += "${state.key} W=$w '$text' is cut"
                    val r = node.boundsInRoot
                    if (r.left < pill.left || r.right > pill.right || r.top < pill.top || r.bottom > pill.bottom) {
                        errors += "${state.key} W=$w '$text' leaves the pill"
                    }
                    rects += text to r
                }
                for (a in rects.indices) for (b in a + 1 until rects.size) {
                    val overlap = rects[a].second.intersect(rects[b].second)
                    if (overlap.width > 0.5f && overlap.height > 0.5f) {
                        errors += "${state.key} W=$w '${rects[a].first}' overlaps '${rects[b].first}'"
                    }
                }
            }
        }
        assertTrue(errors.joinToString("\n"), errors.isEmpty())
    }

    @Test
    fun draggingToTheMiddleSendsFiftyWithoutRepeats() {
        val state = VolumeTestStates.first()
        val sent = mutableListOf<Int>()
        var pct by mutableIntStateOf(state.pct)
        compose.setVolumeHost(mutableIntStateOf(390)) {
            UsbVolumeOverlay(
                isVisible = true,
                volumePct = pct,
                onVolumeChange = { sent += it; pct = it },
                isUsbMode = true,
            )
        }
        compose.onNode(hasContentDescription("Volume USB"), useUnmergedTree = true).performTouchInput {
            down(centerLeft)
            repeat(10) { step -> moveTo(Offset(center.x * (step + 1) / 10f, center.y)) }
            up()
        }
        compose.waitForIdle()
        assertTrue("no volume sent", sent.isNotEmpty())
        assertTrue("last value ${sent.last()} not 50 +- 1", sent.last() in 49..51)
        assertTrue("repeated values $sent", sent.zipWithNext().all { (a, b) -> a != b })
    }

    @Test
    fun tappingTheMiddleSendsFifty() {
        val sent = mutableListOf<Int>()
        compose.setVolumeHost(mutableIntStateOf(390)) {
            UsbVolumeOverlay(isVisible = true, volumePct = 75, onVolumeChange = { sent += it })
        }
        compose.onNode(hasContentDescription("Volume USB"), useUnmergedTree = true)
            .performTouchInput { click(center) }
        compose.waitForIdle()
        assertEquals(listOf(50), sent)
    }

    @Test
    fun nativeDsdHasNoSlider() {
        compose.setVolumeHost(mutableIntStateOf(390)) {
            UsbVolumeOverlay(isVisible = true, volumePct = 75, onVolumeChange = {}, isDsdLocked = true)
        }
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
            .assertCountEquals(0)
    }

    @Test
    fun areaAroundThePillLetsTouchesThroughButThePillKeepsThem() {
        var taps = 0
        compose.setVolumeHost(mutableIntStateOf(390)) {
            Box(Modifier.fillMaxSize().clickable { taps++ })
            UsbVolumeOverlay(isVisible = true, volumePct = 75, onVolumeChange = {})
        }
        val pill = pill()
        // Empty pixel of the pill (left of the speaker icon): consumed.
        compose.onRoot().performTouchInput { click(Offset(pill.left + 4f, pill.center.y)) }
        compose.waitForIdle()
        assertEquals("tap on the pill reached the screen below", 0, taps)
        // The 64 dp shadow area under the pill: passes through.
        compose.onRoot().performTouchInput { click(Offset(pill.center.x, pill.bottom + 20f)) }
        compose.waitForIdle()
        assertEquals("tap under the pill was blocked", 1, taps)
    }
}
