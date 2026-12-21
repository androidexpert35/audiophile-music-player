package com.androidexpert35.audiophilemusicplayer.data.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * Error object Deezer puts in an otherwise successful (HTTP 200) body when it refuses a request,
 * for example when the request quota is exceeded.
 *
 * Its presence means "no answer", never "no result": callers must not cache anything for it.
 *
 * @property type Deezer error class, such as `Exception` or `DataException`.
 * @property message Human-readable reason.
 * @property code Deezer error code (4 = quota exceeded, 800 = no data).
 */
data class DeezerErrorDto(
    @SerializedName("type") val type: String? = null,
    @SerializedName("message") val message: String? = null,
    @SerializedName("code") val code: Int? = null
)
