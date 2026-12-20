package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.BitPerfectDiagnostics
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputRouteKind
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerOutputRouteTest {

    private fun routeFor(kind: OutputRouteKind): PlayerOutputRoute =
        PlayerOutputRoute.from(AudioTelemetry(bitPerfectDiagnostics = BitPerfectDiagnostics(outputRouteKind = kind)))

    @Test
    fun `given each known route kind when mapping then the matching pill route is used`() {
        assertEquals(PlayerOutputRoute.USB_DAC, routeFor(OutputRouteKind.USB))
        assertEquals(PlayerOutputRoute.BLUETOOTH, routeFor(OutputRouteKind.BLUETOOTH))
        assertEquals(PlayerOutputRoute.WIRED, routeFor(OutputRouteKind.WIRED))
        assertEquals(PlayerOutputRoute.BUILT_IN, routeFor(OutputRouteKind.BUILT_IN))
    }

    @Test
    fun `given other or unknown route kind when mapping then generic output is used`() {
        assertEquals(PlayerOutputRoute.GENERIC, routeFor(OutputRouteKind.OTHER))
        assertEquals(PlayerOutputRoute.GENERIC, routeFor(OutputRouteKind.UNKNOWN))
    }

    @Test
    fun `given no diagnostics when mapping then generic output is used`() {
        assertEquals(PlayerOutputRoute.GENERIC, PlayerOutputRoute.from(AudioTelemetry.IDLE))
    }
}
