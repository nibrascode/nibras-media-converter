package com.nibrascode.mediaconverter.domain

import androidx.annotation.StringRes
import com.nibrascode.mediaconverter.R

/** Every failure the user can see maps to a translated message. */
enum class ProcessingError(@param:StringRes val message: Int) {
    UNSUPPORTED_VIDEO(R.string.error_unsupported_video),
    UNSUPPORTED_IMAGE(R.string.error_unsupported_image),
    CORRUPTED(R.string.error_corrupted),
    NO_SPACE(R.string.error_no_space),
    PERMISSION(R.string.error_permission),
    EXPORT_FAILED(R.string.error_export_failed),
    INVALID_DIMENSIONS(R.string.error_invalid_dimensions),
    TOO_LARGE(R.string.error_too_large),
    ENCODER(R.string.error_encoder),
    UNKNOWN(R.string.error_unknown),
}

class ProcessingException(val error: ProcessingError, cause: Throwable? = null) : Exception(error.name, cause)
