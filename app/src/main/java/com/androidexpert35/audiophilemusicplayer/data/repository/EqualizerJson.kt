package com.androidexpert35.audiophilemusicplayer.data.repository

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqBand
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqCurve
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqFilterType
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqPreamp
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqPreset
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.sanitized

/**
 * Stores equalizer curves as text inside the app settings.
 *
 * Anything that cannot be read completely (corrupt text, a newer format, an unknown filter)
 * reads as null: a curve with a band silently missing would sound wrong without saying why.
 */
internal class EqualizerJson(private val gson: Gson = Gson()) {

    /** The stored part of the current state; whether it is modified is worked out from the presets. */
    data class StoredCurve(val curve: EqCurve, val activePresetId: String?)

    fun encodeState(curve: EqCurve, activePresetId: String?): String =
        gson.toJson(StateDto(VERSION, curve.toDto(), activePresetId))

    fun decodeState(json: String): StoredCurve? = runCatching {
        val dto = gson.fromJson(json, StateDto::class.java)?.takeIf { it.version == VERSION }
        dto?.curve?.toDomain()?.let { StoredCurve(it, dto.activePresetId) }
    }.getOrNull()

    fun encodePresets(presets: List<EqPreset>): String =
        gson.toJson(PresetsDto(VERSION, presets.map { PresetDto(it.id, it.name, it.curve.toDto()) }))

    /** Reads the listener's presets, leaving out only those that are damaged. */
    fun decodePresets(json: String): List<EqPreset>? = runCatching {
        val dto = gson.fromJson(json, PresetsDto::class.java)?.takeIf { it.version == VERSION }
        dto?.presets?.mapNotNull { it?.toDomain() }?.distinctBy { it.id }
    }.getOrNull()

    private fun EqCurve.toDto() = CurveDto(
        bands = bands.map { BandDto(it.id, it.type.name, it.frequencyHz, it.gainDb, it.q, it.isEnabled) },
        preampDb = (preamp as? EqPreamp.Manual)?.db,
    )

    private fun CurveDto.toDomain(): EqCurve? {
        val storedBands = bands ?: return null
        val readBands = storedBands.map { it?.toDomain() ?: return null }
        return EqCurve(readBands, preampDb?.let(EqPreamp::Manual) ?: EqPreamp.Auto).sanitized()
    }

    private fun BandDto.toDomain(): EqBand? {
        return EqBand(
            id = id ?: return null,
            type = EqFilterType.entries.firstOrNull { it.name == type } ?: return null,
            frequencyHz = frequencyHz ?: return null,
            gainDb = gainDb ?: return null,
            q = q ?: return null,
            isEnabled = isEnabled ?: true,
        )
    }

    private fun PresetDto.toDomain(): EqPreset? {
        return EqPreset(
            id = id ?: return null,
            name = name?.takeIf { it.isNotBlank() } ?: return null,
            curve = curve?.toDomain() ?: return null,
            isFactory = false,
        )
    }

    // Every field is nullable because Gson fills missing ones with null whatever Kotlin declares.
    private data class StateDto(
        @SerializedName("version") val version: Int?,
        @SerializedName("curve") val curve: CurveDto?,
        @SerializedName("activePresetId") val activePresetId: String?,
    )

    private data class PresetsDto(
        @SerializedName("version") val version: Int?,
        @SerializedName("presets") val presets: List<PresetDto?>?,
    )

    private data class PresetDto(
        @SerializedName("id") val id: String?,
        @SerializedName("name") val name: String?,
        @SerializedName("curve") val curve: CurveDto?,
    )

    private data class CurveDto(
        @SerializedName("bands") val bands: List<BandDto?>?,
        @SerializedName("preampDb") val preampDb: Float?,
    )

    private data class BandDto(
        @SerializedName("id") val id: Int?,
        @SerializedName("type") val type: String?,
        @SerializedName("frequencyHz") val frequencyHz: Float?,
        @SerializedName("gainDb") val gainDb: Float?,
        @SerializedName("q") val q: Float?,
        @SerializedName("isEnabled") val isEnabled: Boolean?,
    )

    private companion object {
        const val VERSION = 1
    }
}
