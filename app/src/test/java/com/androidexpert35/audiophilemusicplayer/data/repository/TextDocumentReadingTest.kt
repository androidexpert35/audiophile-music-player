package com.androidexpert35.audiophilemusicplayer.data.repository

import org.junit.Assert.assertEquals
import org.junit.Test

class TextDocumentReadingTest {

    private fun read(bytes: ByteArray, maxChars: Int = 100) = readTextOf(bytes.inputStream(), maxChars)

    @Test
    fun `given UTF-8 and marked UTF-16 files when read then the text is the same`() {
        val text = "Preamp: -5 dB è"
        assertEquals(text, read(text.toByteArray()))
        assertEquals(text, read(byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + text.toByteArray(Charsets.UTF_16LE)))
        assertEquals(text, read(byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + text.toByteArray(Charsets.UTF_16BE)))
    }

    @Test
    fun `given an empty or a long file when read then it stops at the end or at the limit`() {
        assertEquals("", read(ByteArray(0)))
        assertEquals("a", read("a".toByteArray()))
        assertEquals("aaa", read("a".repeat(50_000).toByteArray(), maxChars = 3))
    }
}
