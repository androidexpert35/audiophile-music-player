package com.androidexpert35.audiophilemusicplayer.data.repository

import android.content.SharedPreferences
import androidx.core.content.edit
import com.androidexpert35.audiophilemusicplayer.di.ApplicationScope
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqCurve
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqFactoryPresets
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqPreset
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqState
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.hasSameSettingsAs
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.sanitized
import com.androidexpert35.audiophilemusicplayer.domain.repository.EqualizerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps the equalizer in memory and saves it in the app settings.
 *
 * The flows are the truth: a drag changes the curve on every frame, so writing waits until the
 * curve has been still for [SAVE_DELAY_MS]. Switching the equalizer and changing presets are
 * saved right away.
 *
 * @param preferences The app settings file.
 * @param appScope Process-lifetime scope that outlives the equalizer screen.
 */
@Singleton
class EqualizerRepositoryImpl @Inject constructor(
    private val preferences: SharedPreferences,
    @param:ApplicationScope private val appScope: CoroutineScope,
) : EqualizerRepository {

    private val json = EqualizerJson()

    private val _presets = MutableStateFlow(readPresets())
    override val presets: StateFlow<List<EqPreset>> = _presets.asStateFlow()

    private val _state = MutableStateFlow(readState())
    override val state: StateFlow<EqState> = _state.asStateFlow()

    private val _isComparing = MutableStateFlow(false)
    override val isComparing: StateFlow<Boolean> = _isComparing.asStateFlow()

    init {
        // Compared by identity, so an edit made before the collector starts is saved too.
        val loaded = _state.value
        appScope.launch {
            _state.dropWhile { it === loaded }.collectLatest {
                delay(SAVE_DELAY_MS)
                save()
            }
        }
    }

    @Synchronized
    override fun setEnabled(isEnabled: Boolean) {
        if (!isEnabled) _isComparing.value = false
        if (_state.value.isEnabled == isEnabled) return
        _state.value = _state.value.copy(isEnabled = isEnabled)
        save()
    }

    @Synchronized
    override fun updateCurve(curve: EqCurve, activePresetId: String?) {
        _isComparing.value = false
        setCurve(curve.sanitized(), activePresetId)
    }

    @Synchronized
    override fun setComparing(isComparing: Boolean) {
        _isComparing.value = isComparing && _state.value.isEnabled
    }

    @Synchronized
    override fun loadPreset(id: String): Boolean {
        val preset = _presets.value.firstOrNull { it.id == id } ?: return false
        updateCurve(preset.curve, preset.id)
        save()
        return true
    }

    @Synchronized
    override fun savePreset(name: String, curve: EqCurve): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return false
        val current = userPresets()
        val existing = current.firstOrNull { it.name.equals(trimmed, ignoreCase = true) }
        val saved = EqPreset(
            id = existing?.id ?: UUID.randomUUID().toString(),
            name = trimmed,
            curve = curve.sanitized(),
            isFactory = false,
        )
        setUserPresets(if (existing == null) current + saved else current.map { if (it.id == saved.id) saved else it })
        if (!saved.curve.hasSameSettingsAs(_state.value.curve)) _isComparing.value = false
        setCurve(saved.curve, saved.id)
        save()
        return true
    }

    @Synchronized
    override fun renamePreset(id: String, name: String): Boolean {
        val trimmed = name.trim()
        val current = userPresets()
        val isTaken = current.any { it.id != id && it.name.equals(trimmed, ignoreCase = true) }
        if (trimmed.isEmpty() || isTaken || current.none { it.id == id }) return false
        setUserPresets(current.map { if (it.id == id) it.copy(name = trimmed) else it })
        save()
        return true
    }

    @Synchronized
    override fun deletePreset(id: String): Boolean {
        val current = userPresets()
        if (current.none { it.id == id }) return false
        setUserPresets(current.filterNot { it.id == id })
        setCurve(_state.value.curve, _state.value.activePresetId)
        save()
        return true
    }

    private fun userPresets() = _presets.value.filterNot { it.isFactory }

    private fun setUserPresets(userPresets: List<EqPreset>) {
        _presets.value = userPresets + EqFactoryPresets.ALL
    }

    private fun setCurve(curve: EqCurve, activePresetId: String?) {
        _state.value = stateOf(_state.value.isEnabled, curve, activePresetId)
    }

    private fun stateOf(isEnabled: Boolean, curve: EqCurve, activePresetId: String?): EqState {
        val preset = _presets.value.firstOrNull { it.id == activePresetId }
        return EqState(
            isEnabled = isEnabled,
            curve = curve,
            activePresetId = preset?.id,
            isModified = preset != null && !preset.curve.hasSameSettingsAs(curve),
        )
    }

    /** Writes everything at once, so the state never refers to a preset that was not saved. */
    @Synchronized
    private fun save() {
        val current = _state.value
        preferences.edit {
            putBoolean(SettingsPreferences.KEY_EQ_ENABLED, current.isEnabled)
            putString(SettingsPreferences.KEY_EQ_STATE, json.encodeState(current.curve, current.activePresetId))
            putString(SettingsPreferences.KEY_EQ_PRESETS, json.encodePresets(userPresets()))
        }
    }

    private fun readPresets(): List<EqPreset> =
        readString(SettingsPreferences.KEY_EQ_PRESETS)?.let(json::decodePresets).orEmpty() + EqFactoryPresets.ALL

    private fun readState(): EqState {
        val isEnabled = runCatching {
            preferences.getBoolean(SettingsPreferences.KEY_EQ_ENABLED, SettingsPreferences.DEFAULT_EQ_ENABLED)
        }.getOrDefault(SettingsPreferences.DEFAULT_EQ_ENABLED)
        val stored = readString(SettingsPreferences.KEY_EQ_STATE)?.let(json::decodeState)
            ?: return EqState.DEFAULT.copy(isEnabled = isEnabled)
        return stateOf(isEnabled, stored.curve, stored.activePresetId)
    }

    /** A value of another type under the same key throws; it is as unusable as corrupt text. */
    private fun readString(key: String): String? = runCatching { preferences.getString(key, null) }.getOrNull()

    private companion object {
        const val SAVE_DELAY_MS = 300L
    }
}
