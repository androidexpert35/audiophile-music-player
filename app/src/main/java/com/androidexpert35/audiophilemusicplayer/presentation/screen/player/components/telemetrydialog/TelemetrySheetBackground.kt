package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.telemetrydialog

import android.content.ContentUris
import android.provider.MediaStore
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.LayoutDirection
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.EditorialArtworkWash
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack

/**
 * Washes the top of the audio details sheet with the cover colours, like the album page.
 *
 * Without a cover (or while it loads) two blurred blobs, navy on the left and warm on the
 * right, stand in for it under the same scrim. Below the wash the sheet stays flat black.
 *
 * @param albumId MediaStore album id of the current track, `0L` for none.
 * @param modifier Optional [Modifier]; the wash spans the full width and
 *   [TelemetryEditorialTokens.WashHeight].
 */
@Composable
internal fun TelemetrySheetBackground(albumId: Long, modifier: Modifier = Modifier) {
    val artwork = remember(albumId) {
        albumId.takeIf { it != 0L }?.let {
            ContentUris.withAppendedId(MediaStore.Audio.Albums.EXTERNAL_CONTENT_URI, it)
        }
    }
    val scrim = remember {
        Brush.verticalGradient(
            0f to AudiophileBlack.copy(alpha = TelemetryEditorialTokens.WashScrimTopAlpha),
            TelemetryEditorialTokens.WashScrimMidStop to
                AudiophileBlack.copy(alpha = TelemetryEditorialTokens.WashScrimMidAlpha),
            1f to AudiophileBlack,
        )
    }
    EditorialArtworkWash(
        artwork = artwork,
        blur = TelemetryEditorialTokens.WashBlur,
        imageAlpha = TelemetryEditorialTokens.WashImageAlpha,
        scrim = scrim,
        modifier = modifier.fillMaxWidth().height(TelemetryEditorialTokens.WashHeight),
        fallback = { FallbackBlobs() },
    )
}

/**
 * Mockup's no-cover wash: a 340 × 300 navy block from (-50, -60) and a 200 dp warm circle
 * centred at (340, 80), blurred and drawn at the cover's opacity.
 */
@Composable
private fun FallbackBlobs() {
    Canvas(
        Modifier.fillMaxSize().blur(TelemetryEditorialTokens.WashBlur, BlurredEdgeTreatment.Unbounded),
    ) {
        val alpha = TelemetryEditorialTokens.WashImageAlpha
        val rtl = layoutDirection == LayoutDirection.Rtl
        fun x(value: Float, width: Float = 0f) = if (rtl) size.width - value - width else value
        with(TelemetryEditorialTokens) {
            val navyWidth = FallbackNavyWidth.toPx()
            drawRect(
                color = FallbackNavy,
                topLeft = Offset(x(FallbackNavyLeft.toPx(), navyWidth), FallbackNavyTop.toPx()),
                size = Size(navyWidth, FallbackNavyHeight.toPx()),
                alpha = alpha,
            )
            drawCircle(
                color = FallbackWarm,
                radius = FallbackWarmRadius.toPx(),
                center = Offset(x(FallbackWarmCenterX.toPx()), FallbackWarmCenterY.toPx()),
                alpha = alpha,
            )
        }
    }
}
