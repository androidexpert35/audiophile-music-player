package com.androidexpert35.audiophilemusicplayer.domain.quality

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityAnalyzerVersion
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityReport
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityVerdict
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.SpectralFeatures
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track

internal fun qualityFormat(
    sampleRateHz: Int = 44_100,
    bitDepth: Int = 16,
    codec: AudioCodec = AudioCodec.FLAC
): AudioFormat = AudioFormat(
    sampleRateHz = sampleRateHz,
    bitDepth = bitDepth,
    channelCount = 2,
    codec = codec,
    isLossless = codec.isLossless
)

internal fun qualityFeatures(
    sampleRateHz: Int = 44_100,
    declaredBits: Int = 16,
    effectiveBits: Int = declaredBits,
    durationSec: Float = 240f,
    bandwidthHz: Int = 21_500,
    steep: Float = 10f,
    holes: Float = 0f,
    meanLevelDb: Float = -18f,
    isFloat: Boolean = false
): SpectralFeatures = SpectralFeatures(
    sampleRateHz = sampleRateHz,
    channels = 2,
    declaredBits = declaredBits,
    effectiveBits = effectiveBits,
    durationSec = durationSec,
    bandwidthHz = bandwidthHz,
    cutoffSteepnessDb = steep,
    holeRatio = holes,
    ultrasonicEnergyDb = -200f,
    noiseFloorDb = -110f,
    dynamicRange = 9,
    clippedSamples = 0L,
    analysedFrames = 1_000L,
    meanLevelDb = meanLevelDb,
    isFloatSource = isFloat
)

internal fun qualityTrack(id: Long, codec: AudioCodec = AudioCodec.FLAC): Track = Track(
    id = id,
    title = "Track $id",
    artistName = "Artist",
    albumTitle = "Album",
    albumId = 10L,
    durationMs = 180_000L,
    uri = "content://tracks/$id",
    trackNumber = id.toInt(),
    discNumber = 1,
    audioFormat = qualityFormat(codec = codec),
    fileSizeBytes = 1L,
    dateAdded = id
)

internal fun qualityReport(trackId: Long, verdict: QualityVerdict, score: Float = 0.8f): QualityReport =
    QualityReport(
        trackId = trackId,
        verdict = verdict,
        score = score,
        sourceGuess = null,
        features = qualityFeatures(),
        evidence = emptyList(),
        analyzedAtMs = 1L,
        analyzerVersion = QualityAnalyzerVersion.CURRENT
    )
