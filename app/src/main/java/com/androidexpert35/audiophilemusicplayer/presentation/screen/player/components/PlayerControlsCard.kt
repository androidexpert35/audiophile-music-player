package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.PlaybackStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.RepeatMode
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.ShuffleMode
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.liquidglass.LiquidGlassTokens
import com.androidexpert35.audiophilemusicplayer.presentation.theme.paddingMedium
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.PlayerUiEvent
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight

/**
 * **Liquid Glass** card stacking the track metadata row, audio telemetry,
 * seek bar, and transport controls into a single cohesive panel.
 *
 * The card samples the player background ([backdrop]) and renders it as glass —
 * vibrancy, frosted blur, and a lens that bends the album colours at the rim — with a
 * specular rim highlight and a light `surfaceContainer` tint for legibility, matching the
 * shell's bottom panel. The glass is drawn on a background sibling and exported as a
 * second backdrop, which the glass like button, audio-format pill, transport buttons and
 * seek thumb refract: they sample the card, never the content they live in.
 *
 * All recomposition scopes are kept narrow:
 * - [telemetryState] is not read in this composable; only [PlayerTelemetrySection]
 *   and [AudioInfoRow] observe it.
 * - [positionState] is not read here; only [SeekBar] reads it through lambdas.
 *
 * @param supportingText Pre-computed artist / album secondary line for [TrackInfoRow].
 * @param isFavorite Whether the current track is marked as a favourite.
 * @param playbackStatus Current [PlaybackStatus] driving the play/pause icon.
 * @param shuffleMode Current [ShuffleMode] controlling the shuffle chip highlight.
 * @param repeatMode Current [RepeatMode] cycling the repeat chip icon.
 * @param audioFormat File-level audio format metadata for the current track.
 * @param telemetryState Isolated telemetry [State] forwarded to [PlayerTelemetrySection]
 *   without being read in this composable.
 * @param fallbackBitrateKbps Estimated encoded bitrate shown before runtime telemetry
 *   arrives.
 * @param albumId MediaStore album identifier forwarded to the telemetry sheet so its
 *   blurred background reflects the currently playing album art.
 * @param positionState Live position + duration [State] forwarded to [SeekBar] as lambdas.
 * @param onEvent Callback emitting player intents to the ViewModel.
 * @param backdrop Player background captured behind the card, sampled by the glass.
 * @param modifier Optional [Modifier] applied to the outer container.
 */
@Composable
internal fun PlayerControlsCard(
    supportingText: String,
    isFavorite: Boolean,
    playbackStatus: PlaybackStatus,
    shuffleMode: ShuffleMode,
    repeatMode: RepeatMode,
    audioFormat: AudioFormat,
    telemetryState: State<AudioTelemetry>,
    fallbackBitrateKbps: Int,
    albumId: Long = 0L,
    positionState: State<Pair<Long, Long>>,
    onEvent: (PlayerUiEvent) -> Unit,
    title: String,
    trackId: Long,
    backdrop: Backdrop,
    modifier: Modifier = Modifier
) {
    val cardShape = MaterialTheme.shapes.extraLarge
    val glassTint = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = LiquidGlassTokens.TintAlpha)
    // The rendered card glass, re-exported for the controls laid on top of it.
    val cardBackdrop = rememberLayerBackdrop()

    Box(modifier = modifier) {
        // Glass on a background sibling (drawBackdrop clips its own children, and the
        // exported layer must not contain the controls that sample it).
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { cardShape },
                    effects = {
                        vibrancy()
                        blur(LiquidGlassTokens.PanelBlur.toPx())
                        lens(
                            refractionHeight = LiquidGlassTokens.PanelLensHeight.toPx(),
                            refractionAmount = LiquidGlassTokens.PanelLensAmount.toPx(),
                            depthEffect = true
                        )
                    },
                    highlight = { Highlight.Default },
                    shadow = null,
                    exportedBackdrop = cardBackdrop,
                    onDrawSurface = { drawRect(glassTint) }
                )
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(paddingMedium),
            // 16 dp (was 14): with the thinner glass seek track the card would lose height
            // and the artwork would float in extra space; 3 gaps × 2 dp plus the seek bar's
            // own inset (see LiquidGlassTokens.SeekBarVerticalInset) restore the original
            // card height.
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            TrackInfoRow(
                title = title,
                supportingText = supportingText,
                isFavorite = isFavorite,
                onLikeClick = { onEvent(PlayerUiEvent.ToggleLikeSong(trackId)) },
                backdrop = cardBackdrop
            )

            // telemetryState is passed without reading .value here — only
            // AudioInfoRow (inside PlayerTelemetrySection) subscribes.
            // Dialog state lives inside PlayerTelemetrySection.
            PlayerTelemetrySection(
                audioFormat = audioFormat,
                telemetryState = telemetryState,
                fallbackBitrateKbps = fallbackBitrateKbps,
                albumId = albumId,
                backdrop = cardBackdrop,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            SeekBar(
                positionMs = { positionState.value.first },
                durationMs = { positionState.value.second },
                backdrop = cardBackdrop,
                onEvent = onEvent,
                modifier = Modifier.fillMaxWidth()
            )

            PlaybackControls(
                playbackStatus = playbackStatus,
                shuffleMode = shuffleMode,
                repeatMode = repeatMode,
                backdrop = cardBackdrop,
                onEvent = onEvent
            )
        }
    }
}

