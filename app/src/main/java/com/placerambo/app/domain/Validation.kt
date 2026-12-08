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

/** Checks done before calling Supabase, with the website's rules and texts. Returns null when valid. */
object AuthRules {
    fun email(email: String): Problem? = when {
        email.isBlank() -> Problem.Required
        !Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$").matches(email.trim()) -> Problem.InvalidEmail
        else -> null
    }

    fun password(password: String): Problem? = if (password.length < Limits.PASSWORD_MIN) Problem.PasswordTooShort else null

    fun newPassword(password: String, confirm: String): Problem? =
        password(password) ?: if (password != confirm) Problem.PasswordMismatch else null

    fun name(name: String): Problem? = when {
        name.isBlank() -> Problem.Required
        name.trim().length > Limits.NAME_MAX -> Problem.TooLong
        else -> null
    }

    /** Optional on sign-up; when given, the website's rule: at most 20 characters, at least 6 digits. */
    fun phone(phone: String, required: Boolean = false): Problem? = when {
        phone.isBlank() -> if (required) Problem.Required else null
        phone.trim().length > Limits.PHONE_MAX -> Problem.TooLong
        phone.count { it.isDigit() } < Limits.PHONE_MIN_DIGITS -> Problem.InvalidPhone
        else -> null
    }

    enum class Problem { Required, InvalidEmail, PasswordTooShort, PasswordMismatch, TooLong, InvalidPhone }
}
