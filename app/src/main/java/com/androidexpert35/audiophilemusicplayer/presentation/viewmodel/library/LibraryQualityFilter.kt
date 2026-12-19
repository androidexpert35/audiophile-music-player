package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library

import com.androidexpert35.audiophilemusicplayer.R

/**
 * Quality filter pills of the Songs (Brani) section: Tutti, Hi-Res, DSD, Lossless, Lossy.
 *
 * Each value narrows the Songs list to one [LibraryTrackQuality] class derived locally from
 * the indexed file format; [ALL] keeps every track. Declaration order is the pill order.
 *
 * @property labelRes String resource for the pill label.
 * @property quality Class kept by this filter, or `null` for [ALL].
 */
enum class LibraryQualityFilter(val labelRes: Int, val quality: LibraryTrackQuality?) {

    /** No narrowing: every track. */
    ALL(R.string.library_quality_filter_all, null),

    /** Lossless PCM above CD resolution. */
    HI_RES(R.string.library_quality_filter_hires, LibraryTrackQuality.HI_RES),

    /** Native DSD files. */
    DSD(R.string.library_quality_filter_dsd, LibraryTrackQuality.DSD),

    /** CD-class lossless PCM. */
    LOSSLESS(R.string.library_quality_filter_lossless, LibraryTrackQuality.LOSSLESS),

    /** Lossy codecs and unreadable formats. */
    LOSSY(R.string.library_quality_filter_lossy, LibraryTrackQuality.LOSSY),
}
