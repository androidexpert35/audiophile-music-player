package com.androidexpert35.audiophilemusicplayer.presentation.theme

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.androidexpert35.audiophilemusicplayer.R

/** Bundled Roboto weights used by the Editorial reference, regardless of the OEM UI font. */
@OptIn(ExperimentalTextApi::class)
internal val EditorialRoboto = FontFamily(
    Font(R.font.editorial_roboto, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.editorial_roboto, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.editorial_roboto, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.editorial_roboto, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
    Font(R.font.editorial_roboto, FontWeight.ExtraBold, variationSettings = FontVariation.Settings(FontVariation.weight(800))),
)

/** Bundled monospace used for track positions and file resolution. */
internal val EditorialRobotoMono = FontFamily(Font(R.font.editorial_roboto_mono))
