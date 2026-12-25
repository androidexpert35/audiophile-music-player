package com.androidexpert35.audiophilemusicplayer.domain.usecase

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqPreset
import com.androidexpert35.audiophilemusicplayer.domain.repository.EqualizerRepository
import kotlinx.coroutines.flow.StateFlow

/**
 * Gives the listener a library of equalizer curves to recall, store and tidy up.
 *
 * @property equalizerRepository Owner of the equalizer state.
 */
class ManageEqPresetsUseCase(
    private val equalizerRepository: EqualizerRepository,
) {
    /**
     * @return The listener's presets followed by the factory ones, then every change.
     */
    fun observe(): StateFlow<List<EqPreset>> = equalizerRepository.presets

    /**
     * Makes a preset the curve in use.
     *
     * @param id Identity of the preset.
     * @return False when it does not exist.
     */
    fun load(id: String): Boolean = equalizerRepository.loadPreset(id)

    /**
     * Stores the curve in use, overwriting the listener's preset of the same name.
     *
     * @param name Name typed by the listener.
     * @return False when the name is blank.
     */
    fun save(name: String): Boolean = equalizerRepository.savePreset(name)

    /**
     * Gives a preset of the listener another name.
     *
     * @param id Identity of the preset.
     * @param name New name.
     * @return False when the name is blank or taken, or the preset cannot be changed.
     */
    fun rename(id: String, name: String): Boolean = equalizerRepository.renamePreset(id, name)

    /**
     * Removes a preset of the listener and keeps the curve in use.
     *
     * @param id Identity of the preset.
     * @return False when the preset cannot be removed.
     */
    fun delete(id: String): Boolean = equalizerRepository.deletePreset(id)
}
