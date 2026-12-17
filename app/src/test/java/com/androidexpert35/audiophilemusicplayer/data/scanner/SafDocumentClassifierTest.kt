package com.androidexpert35.audiophilemusicplayer.data.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Classification by extension and MIME type, aligned with the decoders the app supports. */
class SafDocumentClassifierTest {

    @Test
    fun `given audio extensions with audio or generic MIME types then they are audio`() {
        listOf(
            "a.mp3" to "audio/mpeg",
            "a.FLAC" to "audio/flac",
            "a.flac" to "application/octet-stream",
            "a.m4a" to "",
            "a.opus" to "*/*",
            "a.wav" to "audio/x-wav; codecs=1",
            "a.aiff" to "application/octet-stream",
        ).forEach { (name, mime) ->
            assertEquals("$name / $mime", SafDocumentKind.AUDIO, SafDocumentClassifier.classify(name, mime))
        }
    }

    @Test
    fun `given DSD files then they are DSD whatever the MIME type`() {
        assertEquals(SafDocumentKind.DSD, SafDocumentClassifier.classify("a.dsf", "application/octet-stream"))
        assertEquals(SafDocumentKind.DSD, SafDocumentClassifier.classify("a.DFF", "audio/x-dff"))
    }

    @Test
    fun `given playlists then they are playlists and never audio`() {
        assertEquals(SafDocumentKind.PLAYLIST, SafDocumentClassifier.classify("a.m3u8", "audio/x-mpegurl"))
        assertEquals(SafDocumentKind.PLAYLIST, SafDocumentClassifier.classify("a.m3u", ""))
        // A playlist MIME type on another extension is not mistaken for audio.
        assertNull(SafDocumentClassifier.classify("a.txt", "audio/x-mpegurl"))
    }

    @Test
    fun `given non audio files then they are ignored`() {
        assertNull(SafDocumentClassifier.classify("cover.jpg", "image/jpeg"))
        assertNull(SafDocumentClassifier.classify("notes.txt", "text/plain"))
        // An audio extension with a contradicting specific MIME type is not audio.
        assertNull(SafDocumentClassifier.classify("a.mp3", "video/mp4"))
    }

    @Test
    fun `given a name without extension then the row cannot be classified without a MIME type`() {
        assertFalse(SafDocumentClassifier.hasExtension("Albums"))
        assertTrue(SafDocumentClassifier.hasExtension("a.flac"))
    }
}
