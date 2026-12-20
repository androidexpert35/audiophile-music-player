package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class VolumeOverlayFormatterTest {
    private lateinit var previousLocale: Locale

    @Before
    fun useItalianLocale() {
        previousLocale = Locale.getDefault()
        Locale.setDefault(Locale.ITALIAN)
    }

    @After
    fun restoreLocale() {
        Locale.setDefault(previousLocale)
    }

    @Test
    fun `given usb volume at zero when formatting then there is no dB value`() {
        assertNull(VolumeOverlayFormatter.usbGainText(0))
    }

    @Test
    fun `given usb volume when formatting then the quartic gain uses a point and a real minus`() {
        assertEquals("\u2212160.0 dB", VolumeOverlayFormatter.usbGainText(1))
        assertEquals("\u221224.1 dB", VolumeOverlayFormatter.usbGainText(50))
        assertEquals("\u221210.0 dB", VolumeOverlayFormatter.usbGainText(75))
        assertEquals("\u22120.3 dB", VolumeOverlayFormatter.usbGainText(99))
        assertEquals("0.0 dB", VolumeOverlayFormatter.usbGainText(100))
    }

    @Test
    fun `given volume levels when choosing the icon then the waves follow the level`() {
        assertEquals(VolumeIconLevel.Muted, VolumeOverlayFormatter.iconLevel(0))
        assertEquals(VolumeIconLevel.Low, VolumeOverlayFormatter.iconLevel(1))
        assertEquals(VolumeIconLevel.Low, VolumeOverlayFormatter.iconLevel(50))
        assertEquals(VolumeIconLevel.High, VolumeOverlayFormatter.iconLevel(51))
        assertEquals(VolumeIconLevel.High, VolumeOverlayFormatter.iconLevel(100))
    }
}
