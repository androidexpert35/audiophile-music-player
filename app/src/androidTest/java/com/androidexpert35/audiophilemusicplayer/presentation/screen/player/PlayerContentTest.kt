package com.androidexpert35.audiophilemusicplayer.presentation.screen.player

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.platform.app.InstrumentationRegistry
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.PlaybackState
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.PlaybackStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.QueueState
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.RepeatMode
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.ShuffleMode
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.LocalPlayerVolumeSource
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.LyricsSheet
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerVolumeRow
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerVolumeSource
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.LyricsState
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.PlayerUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.PlayerUiModel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Checks actual transport and destination events from the full-screen layout. */
class PlayerContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val events = mutableListOf<PlayerUiEvent>()
    private val track = Track(
        id = 1L,
        title = "So What",
        artistName = "Miles Davis",
        albumTitle = "Kind of Blue",
        albumId = 7L,
        durationMs = 202_000L,
        uri = "content://media/external/audio/media/1",
        trackNumber = 1,
        discNumber = 1,
        audioFormat = AudioFormat(
            sampleRateHz = 96_000,
            bitDepth = 24,
            channelCount = 2,
            codec = AudioCodec.FLAC,
            isLossless = true
        ),
        fileSizeBytes = 226_000_000L,
        dateAdded = 0L
    )

    private fun showPlayer() {
        val model = PlayerUiModel(
            playbackState = PlaybackState.IDLE.copy(
                currentTrack = track,
                status = PlaybackStatus.PLAYING,
                durationMs = track.durationMs
            ),
            queueState = QueueState.EMPTY.copy(tracks = listOf(track), currentIndex = 0),
            likedSongIds = setOf(track.id)
        )
        compose.setContent {
            AudiophileMusicPlayerTheme {
                PlayerContent(
                    model = model,
                    positionState = remember { mutableStateOf(104_000L to track.durationMs) },
                    telemetryState = remember { mutableStateOf(AudioTelemetry.IDLE) },
                    lyricsState = remember { mutableStateOf(LyricsState.Idle) },
                    snackbarHostState = remember { SnackbarHostState() },
                    onEvent = { events.add(it) }
                )
            }
        }
    }

    private fun click(id: Int) {
        compose.onNodeWithContentDescription(context.getString(id)).assertIsDisplayed().performClick()
    }

    @Test
    fun controlsDispatchPlaybackEvents() {
        showPlayer()
        compose.onNodeWithText(track.artistName).assertIsDisplayed()
        click(R.string.cd_toggle_favorite)
        click(R.string.cd_pause)
        click(R.string.cd_skip_previous)
        click(R.string.cd_skip_next)
        click(R.string.cd_shuffle)
        click(R.string.cd_repeat)
        compose.runOnIdle {
            assertEquals(
                listOf(
                    PlayerUiEvent.ToggleLikeSong(track.id),
                    PlayerUiEvent.Pause, PlayerUiEvent.SkipPrevious, PlayerUiEvent.SkipNext,
                    PlayerUiEvent.SetShuffleMode(ShuffleMode.ON),
                    PlayerUiEvent.SetRepeatMode(RepeatMode.ALL)
                ),
                events
            )
        }
    }

    @Test
    fun overflowOffersAlbumAndArtist() {
        showPlayer()
        click(R.string.cd_open_track_destinations)
        compose.onNodeWithText(track.albumTitle).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.player_go_to_artist_title)).performClick()
        compose.runOnIdle {
            assertEquals(listOf(PlayerUiEvent.NavigateToArtist(track.artistName)), events)
        }
    }

    @Test
    fun seekSliderCommitsPositionAndLyricsRequestsText() {
        showPlayer()
        compose.onNodeWithContentDescription(context.getString(R.string.cd_player_seek))
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.5f) }
        click(R.string.cd_open_lyrics)
        compose.runOnIdle {
            assertEquals(listOf(PlayerUiEvent.SeekTo(101_000L), PlayerUiEvent.RequestLyrics), events)
        }
    }

    @Test
    fun lyricsBackdropCoversTheStatusBarInset() {
        compose.setContent {
            AudiophileMusicPlayerTheme {
                LyricsSheet(
                    lyricsState = remember { mutableStateOf(LyricsState.Idle) },
                    positionMs = { 0L },
                    trackTitle = track.title,
                    artistName = track.artistName,
                    albumTitle = track.albumTitle,
                    albumId = 0L,
                    onDismiss = {},
                    onEvent = {}
                )
            }
        }
        compose.onNodeWithText(track.title).assertIsDisplayed()
        val backdrop = compose.onNodeWithTag("lyrics_backdrop").fetchSemanticsNode()
        assertEquals(0f, backdrop.boundsInWindow.top, 1f)
    }

    @Test
    fun volumeSliderUsesUsbLevelAndHonorsDsdLock() {
        val volume = MutableStateFlow(30)
        var locked by mutableStateOf(false)
        val source = PlayerVolumeSource(volume, { true }, { locked }, { volume.value = it })
        compose.setContent {
            CompositionLocalProvider(LocalPlayerVolumeSource provides source) {
                PlayerVolumeRow()
            }
        }
        val slider = compose.onNodeWithContentDescription(context.getString(R.string.cd_player_volume))
        slider.performSemanticsAction(SemanticsActions.SetProgress) { it(0.42f) }
        compose.runOnIdle {
            assertEquals(42, volume.value)
            locked = true
        }
        slider.assertIsNotEnabled()
    }
}
