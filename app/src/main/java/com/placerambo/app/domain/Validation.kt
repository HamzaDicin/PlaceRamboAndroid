package com.placerambo.app.domain

/** Limits enforced by the database (schema.sql) and the website's forms. */
object Limits {
    const val TITLE_MIN = 3
    const val TITLE_MAX = 120
    const val DESCRIPTION_MAX = 5000
    const val DISTRICT_MAX = 60
    const val PHONE_MAX = 20
    const val PHONE_MIN_DIGITS = 6
    const val NAME_MAX = 80
    const val REPORT_MAX = 500
    const val PASSWORD_MIN = 6
    const val PHOTOS_MAX = 8
    const val PHOTO_MAX_SIDE = 1400
    const val PHOTO_JPEG_QUALITY = 82
    const val PHOTO_MAX_BYTES = 5L * 1024 * 1024
    const val GUEST_ADS_PER_DAY = 3
}
