package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality

/**
 * One-shot effects of [QualityCheckViewModel]. There are none: a failed analysis or queueing is
 * part of the phase the sheet already shows ("Analisi non riuscita" with "Riprova"), so nothing
 * needs a second, transient surface.
 */
sealed interface QualityCheckUiEffect
