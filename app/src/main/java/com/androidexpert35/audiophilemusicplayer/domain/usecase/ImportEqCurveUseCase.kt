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
     * @param presetName Name to save it under; an earlier import with this name is replaced.
     * @return What was found; nothing changes unless it is a [EqParseResult.Success].
     */
    operator fun invoke(text: String, presetName: String): EqParseResult {
        val result = ParametricEqParser.parse(text)
        if (result is EqParseResult.Success) equalizerRepository.savePreset(presetName, result.curve)
        return result
    }
}
