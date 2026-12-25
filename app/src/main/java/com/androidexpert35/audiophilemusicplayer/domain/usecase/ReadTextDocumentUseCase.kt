package com.androidexpert35.audiophilemusicplayer.domain.usecase

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.ParametricEqParser
import com.androidexpert35.audiophilemusicplayer.domain.repository.TextDocumentRepository

/**
 * Reads a picked ParametricEQ file for the import preview.
 *
 * Reads one character more than the parser accepts, so that an oversized file is refused rather
 * than silently cut.
 */
class ReadTextDocumentUseCase(
    private val textDocumentRepository: TextDocumentRepository,
) {
    suspend operator fun invoke(uri: String): String? =
        textDocumentRepository.readText(uri, ParametricEqParser.MAX_TEXT_LENGTH + 1)
}
