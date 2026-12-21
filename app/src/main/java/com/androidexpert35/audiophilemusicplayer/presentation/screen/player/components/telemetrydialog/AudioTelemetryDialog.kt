package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.telemetrydialog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioPathStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.BitPerfectDiagnostics
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.DsdOutputMode
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.DsdRate
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputRouteKind
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputStreamInfo
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.TelemetryStatus
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.AppViewport
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.DarkSheetProperties
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.SmoothModalBottomSheet
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.belowTopInset
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.rememberSmoothSheetState
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileSurfaceContainer
import kotlinx.coroutines.launch

/**
 * Full-height [SmoothModalBottomSheet] with the source, engine and output telemetry, in the
 * flat Editorial style of Library, Search, Album and Artist; it slides with the same calm
 * spring as the player overlay.
 *
 * @param audioFormat File-level format metadata extracted from the current track.
 * @param telemetry Current real-time [AudioTelemetry] snapshot.
 * @param albumId MediaStore album identifier whose cover washes the top of the sheet.
 *   Pass `0L` for the navy/warm fallback.
 * @param onDismiss Callback invoked when the sheet is dismissed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AudioTelemetryDialog(
    audioFormat: AudioFormat,
    telemetry: AudioTelemetry,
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
        shape = RoundedCornerShape(
            topStart = TelemetryEditorialTokens.SheetCorner,
            topEnd = TelemetryEditorialTokens.SheetCorner,
        ),
        dragHandle = null,
        // No inset padding: the surface runs behind the navigation bar and the scrolling column
        // pads itself for it, so no bottom band or outline shows above the bar. The top inset
        // caps the height instead of padding it, so the sheet keeps its height while dragged.
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        properties = DarkSheetProperties,
    ) {
        Box(Modifier.belowTopInset(WindowInsets.safeDrawing)) {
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
}

/**
 * Stateless body of the audio details sheet, measured once on the shared 390 dp
 * `AppViewport` so every display size and density shows the same proportions.
 *
 * The background runs behind the navigation bar; only the scrolling column is padded for
 * it. Insets and gestures stay in system pixels, and the user's font scale is kept.
 *
 * @param audioFormat File-level format of the current track.
 * @param telemetry Runtime telemetry snapshot.
 * @param albumId Album identifier for the cover wash, `0L` for none.
 * @param onDismiss Callback of the close button.
 * @param detailsInitiallyExpanded Whether the technical details start open (previews and
 *   screenshot tests; the sheet opens them collapsed).
 */
@Composable
internal fun TelemetrySheetContent(
    audioFormat: AudioFormat,
    telemetry: AudioTelemetry,
    albumId: Long,
    onDismiss: () -> Unit,
    detailsInitiallyExpanded: Boolean = false,
) {
    AppViewport(Modifier.fillMaxSize()) {
        val sheetShape = RoundedCornerShape(
            topStart = TelemetryEditorialTokens.SheetCorner,
            topEnd = TelemetryEditorialTokens.SheetCorner,
        )
        Box(
            Modifier
                .fillMaxSize()
                .clip(sheetShape)
                .background(AudiophileBlack)
                .border(TelemetryEditorialTokens.StrokeWidth, TelemetryEditorialTokens.SheetOutline, sheetShape),
        ) {
            TelemetrySheetBackground(albumId = albumId)
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(
                        start = TelemetryEditorialTokens.ContentPadding,
                        end = TelemetryEditorialTokens.ContentPadding,
                        bottom = TelemetryEditorialTokens.ContentBottomPadding,
                    ),
            ) {
                DragHandle()
                TelemetrySheetHeader(
                    onDismiss = onDismiss,
                    modifier = Modifier.padding(top = TelemetryEditorialTokens.HeaderTopGap),
                )
                TelemetryVerdictHero(
                    audioFormat = audioFormat,
                    telemetry = telemetry,
                    modifier = Modifier.padding(top = TelemetryEditorialTokens.HeroTopGap),
                )
                SignalPathSection(
                    audioFormat = audioFormat,
                    telemetry = telemetry,
                    modifier = Modifier.padding(top = TelemetryEditorialTokens.SectionTopGap),
                )
                (telemetry.streamInfo as? OutputStreamInfo.Dsd)?.let { dsdStream ->
                    DsdPlaybackInfoSection(
                        stream = dsdStream,
                        modifier = Modifier.padding(top = TelemetryEditorialTokens.SectionTopGap),
                    )
                }
                if (isBluetoothRoute(telemetry)) {
                    BluetoothNote(Modifier.padding(top = TelemetryEditorialTokens.NoteTopGap))
                } else {
                    OutputDetailsSection(
                        telemetry = telemetry,
                        modifier = Modifier.padding(top = TelemetryEditorialTokens.DisclosureTopGap),
                        initiallyExpanded = detailsInitiallyExpanded,
                    )
                }
            }
        }
    }
}

/** Title row: "Audio details" in 32 sp ExtraBold and the round close button. */
@Composable
private fun TelemetrySheetHeader(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TelemetryEditorialTokens.HeaderGap),
    ) {
        Text(
            text = stringResource(R.string.dialog_audio_details_title),
            style = telemetryTextStyle(
                TelemetryEditorialTokens.TitleSize,
                TelemetryEditorialTokens.TitleLineHeight,
                FontWeight.ExtraBold,
                TelemetryEditorialTokens.TitleLetterSpacing,
            ),
            color = AudiophileOnSurface,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        // 44 dp visual circle; the pointer hit area still expands to the 48 system dp
        // minimum that AppViewport keeps in LocalViewConfiguration.
        Box(
            modifier = Modifier
                .size(TelemetryEditorialTokens.CloseButtonSize)
                .clip(CircleShape)
                .background(
                    AudiophileSurfaceContainer.copy(alpha = TelemetryEditorialTokens.CloseButtonFillAlpha),
                    CircleShape,
                )
                .border(TelemetryEditorialTokens.StrokeWidth, TelemetryEditorialTokens.CloseButtonOutline, CircleShape)
                .clickable(role = Role.Button, onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = stringResource(R.string.action_close),
                tint = AudiophileOnSurface,
                modifier = Modifier.size(TelemetryEditorialTokens.CloseIconSize),
            )
        }
    }
}

/** Centred 36 × 4 drag-handle pill in a 40 dp band. */
@Composable
private fun DragHandle() {
    Box(
        modifier = Modifier.fillMaxWidth().height(TelemetryEditorialTokens.HandleAreaHeight),
        contentAlignment = Alignment.Center,
    ) {
        Spacer(
            Modifier
                .size(TelemetryEditorialTokens.HandleWidth, TelemetryEditorialTokens.HandleHeight)
                .background(
                    TelemetryEditorialTokens.HandleColor,
                    RoundedCornerShape(TelemetryEditorialTokens.HandleCorner),
                ),
        )
    }
}

// --- Previews ---------------------------------------------------------------------------

private val PreviewFlac = AudioFormat(96_000, 24, 2, AudioCodec.FLAC, true)
private val PreviewDsdFile = AudioFormat(5_644_800, 1, 2, AudioCodec.DSD_128, true)
private val PreviewUsb = AudioTelemetry(
    streamInfo = OutputStreamInfo.Pcm(AudioCodec.FLAC, 96_000, 24, 3200),
    isAudiophileEngineActive = true,
    isBitPerfect = TelemetryStatus.ACTIVE,
    isDirectPlayback = TelemetryStatus.ACTIVE,
    bitPerfectDiagnostics = BitPerfectDiagnostics(
        pathStatus = AudioPathStatus.DIRECT_BIT_PERFECT,
        activeDeviceName = "FiiO K7",
        outputRouteKind = OutputRouteKind.USB,
        isDirectUsbBypass = true,
    ),
)

@Composable
private fun PreviewSheet(
    telemetry: AudioTelemetry,
    format: AudioFormat = PreviewFlac,
    expanded: Boolean = false,
) {
    AudiophileMusicPlayerTheme {
        TelemetrySheetContent(
            audioFormat = format,
            telemetry = telemetry,
            albumId = 0L,
            onDismiss = {},
            detailsInitiallyExpanded = expanded,
        )
    }
}

@PreviewLightDark
@Composable
private fun TelemetrySheetUsbBitPerfectPreview() {
    PreviewSheet(PreviewUsb, expanded = true)
}

@PreviewLightDark
@Composable
private fun TelemetrySheetBluetoothPreview() {
    PreviewSheet(
        PreviewUsb.copy(
            isBitPerfect = TelemetryStatus.INACTIVE,
            isDirectPlayback = TelemetryStatus.INACTIVE,
            bitPerfectDiagnostics = BitPerfectDiagnostics(
                pathStatus = AudioPathStatus.RESAMPLED,
                activeDeviceName = "WH-1000XM5",
                outputRouteKind = OutputRouteKind.BLUETOOTH,
            ),
        ),
    )
}

@PreviewLightDark
@Composable
private fun TelemetrySheetNativeDsdPreview() {
    PreviewSheet(
        PreviewUsb.copy(
            streamInfo = OutputStreamInfo.Dsd(
                AudioCodec.DSD_128, "DSF", DsdRate.DSD128, DsdOutputMode.NativeDsd(DsdRate.DSD128),
            ),
        ),
        format = PreviewDsdFile,
    )
}

@PreviewLightDark
@Composable
private fun TelemetrySheetResampledPreview() {
    PreviewSheet(
        PreviewUsb.copy(
            streamInfo = OutputStreamInfo.Pcm(AudioCodec.FLAC, 48_000, 16, 0),
            isAudiophileEngineActive = false,
            isBitPerfect = TelemetryStatus.INACTIVE,
            isDirectPlayback = TelemetryStatus.INACTIVE,
            bitPerfectDiagnostics = BitPerfectDiagnostics(
                pathStatus = AudioPathStatus.RESAMPLED,
                activeDeviceName = "Speaker",
                outputRouteKind = OutputRouteKind.BUILT_IN,
            ),
        ),
        expanded = true,
    )
}

@PreviewLightDark
@Composable
private fun TelemetrySheetUnknownPreview() {
    PreviewSheet(AudioTelemetry.IDLE)
}

@PreviewLightDark
@Composable
private fun TelemetrySheetLongDacNamePreview() {
    PreviewSheet(
        PreviewUsb.copy(
            bitPerfectDiagnostics = PreviewUsb.bitPerfectDiagnostics?.copy(
                activeDeviceName = "Topping D90 III Discrete USB Audio Class 2.0 Interface",
            ),
        ),
        expanded = true,
    )
}
