package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.telemetrydialog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioPathStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.BitPerfectDiagnostics
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputRouteKind
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputStreamInfo
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.TelemetryStatus
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.SmoothModalBottomSheet
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.rememberSmoothSheetState
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.BlurredBackground
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileGlassHighlight
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimary
import com.androidexpert35.audiophilemusicplayer.presentation.theme.HiResGold
import com.androidexpert35.audiophilemusicplayer.presentation.theme.paddingMedium
import com.androidexpert35.audiophilemusicplayer.presentation.theme.paddingSMedium
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.launch

/**
 * Full-screen [SmoothModalBottomSheet] displaying source, engine, and output telemetry;
 * it slides with the same calm spring as the player overlay.
 *
 * The sheet keeps the polished liquid-glass style while reducing visual noise: the
 * verified output summary leads into the signal path and optional diagnostics.
 *
 * @param audioFormat File-level format metadata extracted from the current track.
 * @param telemetry Current real-time [AudioTelemetry] snapshot.
 * @param fallbackBitrateKbps Encoded bitrate estimate retained for API compatibility
 *   with the player telemetry entry point.
 * @param albumId MediaStore album identifier used to resolve the blurred art background.
 *   Pass `0L` to show the dark gradient fallback.
 * @param onDismiss Callback invoked when the sheet is dismissed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AudioTelemetryDialog(
    audioFormat: AudioFormat,
    telemetry: AudioTelemetry,
    fallbackBitrateKbps: Int,
    albumId: Long = 0L,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberSmoothSheetState()
    val scope = rememberCoroutineScope()
    SmoothModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        scrimColor = Color.Black.copy(alpha = 0.50f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = null,
    ) {
        TelemetrySheetContent(
            audioFormat = audioFormat,
            telemetry = telemetry,
            albumId = albumId,
            // The close button slides the sheet out like a swipe, then removes it.
            onDismiss = {
                scope.launch { sheetState.hide() }.invokeOnCompletion {
                    if (!sheetState.isVisible) onDismiss()
                }
            },
        )
    }
}

/**
 * Stateless inner content of the telemetry bottom sheet.
 *
 * @param audioFormat File-level format metadata used by [SourceSignalCard].
 * @param telemetry Runtime telemetry snapshot used by all telemetry cards.
 * @param albumId Album identifier for the blurred art background. `0L` = no art.
 * @param onDismiss Callback forwarded to the header close button.
 */
@Composable
private fun TelemetrySheetContent(
    audioFormat: AudioFormat,
    telemetry: AudioTelemetry,
    albumId: Long,
    onDismiss: () -> Unit,
) {
    val backdrop = rememberLayerBackdrop()
    Box(Modifier.fillMaxSize()) {
        // Only capture artwork. The summary draws the refracted layer as a sibling.
        Box(
            Modifier.matchParentSize().layerBackdrop(backdrop).background(AudiophileBlack)
                .drawWithCache {
                    // A subdued wash keeps the glass legible while the cover loads or is missing.
                    val cool = Brush.radialGradient(
                        listOf(AudiophilePrimary.copy(alpha = 0.38f), Color.Transparent),
                        center = Offset(0f, size.height * 0.22f),
                        radius = size.width * 0.92f,
                    )
                    val warm = Brush.radialGradient(
                        listOf(HiResGold.copy(alpha = 0.3f), Color.Transparent),
                        center = Offset(size.width, 0f),
                        radius = size.width * 0.84f,
                    )
                    onDrawBehind {
                        drawRect(cool)
                        drawRect(warm)
                    }
                },
        ) {
            if (albumId != 0L) BlurredBackground(albumId = albumId)
        }
        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.34f)))

        TelemetryViewport {
            TopEdgeHighlight()

            DragHandle()

            TelemetrySheetHeader(
                onDismiss = onDismiss,
            )

            Spacer(modifier = Modifier.height(paddingSMedium))

            OutputHardwareCard(telemetry, backdrop)
            Spacer(Modifier.height(paddingMedium))
            SourceSignalCard(
                audioFormat = audioFormat,
                telemetry = telemetry,
            )

            (telemetry.streamInfo as? OutputStreamInfo.Dsd)?.let { dsdStream ->
                Spacer(modifier = Modifier.height(paddingSMedium))
                DsdPlaybackInfoSection(stream = dsdStream, backdrop = backdrop)
            }
            Spacer(modifier = Modifier.height(paddingSMedium))
            OutputDetails(telemetry)
        }
    }
}

/**
 * Preserve the reference phone's proportions when display zoom reduces available width.
 * Insets and scroll gestures use the system density. Only this sheet's content is
 * remeasured, retaining Android's font scale and at least 48 system dp per control.
 */
@Composable
private fun TelemetryViewport(content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().navigationBarsPadding()) {
        val system = LocalDensity.current
        val scale = telemetryLayoutScale(maxWidth.value)
        val density = remember(system, scale) {
            Density(system.density * scale, system.fontScale)
        }
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            CompositionLocalProvider(
                LocalDensity provides density,
                LocalMinimumInteractiveComponentSize provides (48.dp / scale),
            ) {
                Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) { content() }
            }
        }
    }
}

/**
 * Sheet title row rendered on the glass background.
 *
 * @param onDismiss Callback invoked when the close button is tapped.
 */
@Composable
private fun TelemetrySheetHeader(
    onDismiss: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(R.string.dialog_audio_details_title),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.headlineLarge,
            color = Color.White,
            fontWeight = FontWeight.Bold,
        )

        IconButton(onClick = onDismiss, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
            Icon(
                modifier = Modifier.size(48.dp).background(AudiophileGlassHighlight, CircleShape).padding(12.dp),
                imageVector = Icons.Outlined.Close,
                contentDescription = stringResource(R.string.action_close),
                tint = Color.White.copy(alpha = 0.80f),
            )
        }
    }
}

/** Thin glass-highlight line along the top edge of the sheet. */
@Composable
private fun TopEdgeHighlight() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        AudiophileGlassHighlight.copy(alpha = 0.55f),
                        AudiophileGlassHighlight.copy(alpha = 0.85f),
                        AudiophileGlassHighlight.copy(alpha = 0.55f),
                        Color.Transparent,
                    ),
                ),
            ),
    )
}

/** Centred drag-handle pill matching the glass-highlight tint used across bottom sheets. */
@Composable
private fun DragHandle() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 40.dp, height = 4.dp)
                .background(
                    color = AudiophileGlassHighlight,
                    shape = RoundedCornerShape(50),
                ),
        )
    }
}

@PreviewLightDark
@Composable
private fun TelemetrySheetPreview() {
    AudiophileMusicPlayerTheme {
        val codec = AudioCodec.FLAC
        TelemetrySheetContent(
            audioFormat = AudioFormat(96_000, 24, 2, codec, true),
            telemetry = AudioTelemetry(
                streamInfo = OutputStreamInfo.Pcm(codec, 96_000, 24, 3200),
                isAudiophileEngineActive = true,
                isBitPerfect = TelemetryStatus.ACTIVE,
                bitPerfectDiagnostics = BitPerfectDiagnostics(
                    pathStatus = AudioPathStatus.DIRECT_BIT_PERFECT,
                    activeDeviceName = "USB DAC",
                    outputRouteKind = OutputRouteKind.USB,
                    isDirectUsbBypass = true,
                ),
            ),
            albumId = 0L,
            onDismiss = {},
        )
    }
}
