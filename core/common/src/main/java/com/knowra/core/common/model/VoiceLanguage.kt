package com.knowra.core.common.model

import java.util.Locale

/** The languages Knowra listens to, answers in and speaks. */
enum class VoiceLanguage(val code: String, val nativeName: String, val englishName: String) {
    ENGLISH("en", "English", "English"),
    BENGALI("bn", "বাংলা", "Bengali"),
    HINDI("hi", "हिन्दी", "Hindi");

    /** Keeps the phone's own accent, such as Indian English. */
    fun locale(phone: Locale = Locale.getDefault()): Locale = when {
        phone.language == code && phone.country.isNotEmpty() -> Locale(code, phone.country)
        this == ENGLISH -> Locale.US
        this == BENGALI && phone.country == "BD" -> Locale("bn", "BD")
        else -> Locale(code, "IN")
    }

    companion object {
        /** The saved language, or else the phone's if Knowra speaks it. */
        fun of(code: String?, phone: Locale = Locale.getDefault()): VoiceLanguage =
            entries.find { it.code == code } ?: entries.find { it.code == phone.language } ?: ENGLISH
    }
}
