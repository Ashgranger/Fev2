package com.ashgranger.fevro.localization

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import java.util.Locale

enum class AppLanguage(
    val tag: String,
    val nativeName: String,
    val englishName: String,
    val isRtl: Boolean = false
) {
    SYSTEM("system", "System Default", "Follow device language"),
    ENGLISH("en", "English", "English"),
    SPANISH("es", "Español", "Spanish"),
    HINDI("hi", "हिन्दी", "Hindi"),
    KOREAN("ko", "한국어", "Korean"),
    FRENCH("fr", "Français", "French"),
    GERMAN("de", "Deutsch", "German"),
    PORTUGUESE("pt", "Português", "Portuguese"),
    ARABIC("ar", "العربية", "Arabic", isRtl = true),
    JAPANESE("ja", "日本語", "Japanese"),
    INDONESIAN("id", "Bahasa Indonesia", "Indonesian");

    companion object {
        fun fromTag(tag: String?): AppLanguage {
            val normalized = tag?.trim()?.lowercase(Locale.ROOT) ?: return SYSTEM
            if (normalized == "in") return INDONESIAN
            return entries.firstOrNull { it.tag == normalized } ?: SYSTEM
        }

        fun resolveEffective(
            selected: AppLanguage,
            deviceLocale: Locale = Locale.getDefault()
        ): AppLanguage {
            if (selected != SYSTEM) return selected
            val deviceLang = deviceLocale.language.lowercase(Locale.ROOT)
            return when (deviceLang) {
                "es" -> SPANISH
                "hi" -> HINDI
                "ko" -> KOREAN
                "fr" -> FRENCH
                "de" -> GERMAN
                "pt" -> PORTUGUESE
                "ar" -> ARABIC
                "ja" -> JAPANESE
                "id", "in" -> INDONESIAN
                else -> ENGLISH
            }
        }

        fun acceptLanguageHeader(
            selected: AppLanguage,
            deviceLocale: Locale = Locale.getDefault()
        ): String {
            val effective = resolveEffective(selected, deviceLocale)
            return when (effective) {
                ENGLISH -> "en-US,en;q=0.9"
                SPANISH -> "es-ES,es;q=0.9,en;q=0.7"
                HINDI -> "hi-IN,hi;q=0.9,en;q=0.7"
                KOREAN -> "ko-KR,ko;q=0.9,en;q=0.7"
                FRENCH -> "fr-FR,fr;q=0.9,en;q=0.7"
                GERMAN -> "de-DE,de;q=0.9,en;q=0.7"
                PORTUGUESE -> "pt-BR,pt;q=0.9,en;q=0.7"
                ARABIC -> "ar,ar-SA;q=0.9,en;q=0.7"
                JAPANESE -> "ja-JP,ja;q=0.9,en;q=0.7"
                INDONESIAN -> "id-ID,id;q=0.9,en;q=0.7"
                SYSTEM -> "en-US,en;q=0.9"
            }
        }

        fun translateTargetCode(
            selected: AppLanguage,
            deviceLocale: Locale = Locale.getDefault()
        ): String {
            val effective = resolveEffective(selected, deviceLocale)
            return if (effective == SYSTEM) "en" else effective.tag
        }

        /**
         * Syncs the user's chosen language with Android 13+ per-app LocaleManager
         * so Android System Settings > Apps > Fevro Browser > Language stays aligned.
         */
        fun syncSystemAppLocale(context: Context, language: AppLanguage) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
            runCatching {
                val localeManager = context.getSystemService(LocaleManager::class.java) ?: return
                val targetList = if (language == SYSTEM) {
                    LocaleList.getEmptyLocaleList()
                } else {
                    LocaleList.forLanguageTags(language.tag)
                }
                if (localeManager.applicationLocales != targetList) {
                    localeManager.applicationLocales = targetList
                }
            }
        }
    }
}
