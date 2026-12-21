package com.androidexpert35.audiophilemusicplayer.domain.model.quality

/**
 * One observation shown in the "Perché" list of the quality sheet.
 *
 * @property code What was observed; Presentation turns it into localized text.
 * @property tone How the observation weighs on the verdict.
 * @property hz Frequency the text refers to (cutoff, bandwidth), when the code needs one.
 * @property bits Bit count the text refers to (padded bits), when the code needs one.
 */
data class QualityEvidence(
    val code: QualityEvidenceCode,
    val tone: QualityTone,
    val hz: Int? = null,
    val bits: Int? = null
)
