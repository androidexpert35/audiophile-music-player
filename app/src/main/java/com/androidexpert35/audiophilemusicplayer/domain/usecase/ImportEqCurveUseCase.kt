package com.androidexpert35.audiophilemusicplayer.domain.usecase

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqParseResult
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.ParametricEqParser
import com.androidexpert35.audiophilemusicplayer.domain.repository.EqualizerRepository

/**
 * Brings in a curve made for the listener's headphones by AutoEq or a similar tool.
 *
 * @property equalizerRepository Owner of the equalizer state.
 */
class ImportEqCurveUseCase(
    private val equalizerRepository: EqualizerRepository,
) {
    /**
     * Reads the text and, if it holds a usable curve, saves it as a preset and puts it in use.
     *
     * @param text Content of a ParametricEQ file.
     * @param presetName Name to save it under, "ParametricEQ" if blank; an earlier import with this name is replaced.
     * @return What was found; nothing changes unless it is a [EqParseResult.Success].
     */
    operator fun invoke(text: String, presetName: String): EqParseResult {
        val result = ParametricEqParser.parse(text)
        if (result is EqParseResult.Success) {
            equalizerRepository.savePreset(presetName.ifBlank { DEFAULT_NAME }, result.curve)
        }
        return result
    }

    private companion object {
        /** Name of the file format, the same in every language. */
        const val DEFAULT_NAME = "ParametricEQ"
    }
}
