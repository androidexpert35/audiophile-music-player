package com.androidexpert35.audiophilemusicplayer.data.scanner

/**
 * Coarse, privacy-safe classification of the document provider that serves a granted folder.
 *
 * Diagnostics record this category instead of the provider authority or any URI, which is
 * enough to tell "external storage tree" from "vendor or third-party provider" in a report.
 */
enum class DocumentProviderCategory {
    /** The AOSP external-storage provider (`primary:` / `UUID:` document IDs). */
    EXTERNAL_STORAGE,

    /** The platform downloads provider. */
    DOWNLOADS,

    /** The platform media provider's document view. */
    MEDIA,

    /** Any other provider, whose document IDs must be treated as opaque. */
    OTHER;

    /** Resolves provider categories from document-provider authorities. */
    companion object {
        /** Authority of the AOSP external-storage documents provider. */
        const val EXTERNAL_STORAGE_AUTHORITY: String = "com.android.externalstorage.documents"
        private const val DOWNLOADS_AUTHORITY = "com.android.providers.downloads.documents"
        private const val MEDIA_AUTHORITY = "com.android.providers.media.documents"

        /**
         * Classifies a document-provider authority.
         *
         * @param authority Authority of a document-tree URI, or `null` when absent.
         * @return Matching category, [OTHER] for any unrecognised provider.
         */
        fun fromAuthority(authority: String?): DocumentProviderCategory = when (authority) {
            EXTERNAL_STORAGE_AUTHORITY -> EXTERNAL_STORAGE
            DOWNLOADS_AUTHORITY -> DOWNLOADS
            MEDIA_AUTHORITY -> MEDIA
            else -> OTHER
        }
    }
}
