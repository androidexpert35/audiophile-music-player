package com.androidexpert35.audiophilemusicplayer.domain.repository

/** Reads the text of a document the listener picked with the system picker. */
interface TextDocumentRepository {
    /**
     * Reads the start of a document.
     *
     * @param uri The picked document, as the picker returned it.
     * @param maxChars Longest text returned; the rest of the document is not read.
     * @return The text, or null when the document cannot be read.
     */
    suspend fun readText(uri: String, maxChars: Int): String?
}
