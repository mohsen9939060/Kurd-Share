package app.kurdshare.core.i18n

import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import app.kurdshare.R

/**
 * Languages the user can pick inside the app.
 * [tag] is a BCP-47 language tag; null means "follow the phone language".
 * [labelRes] is the language's own name (never translated) or the "system" label.
 */
enum class AppLanguage(val tag: String?, @StringRes val labelRes: Int) {
    SYSTEM(null, R.string.lang_system),
    FA("fa", R.string.lang_native_fa),
    CKB("ckb", R.string.lang_native_ckb),
    EN("en", R.string.lang_native_en);

    companion object {
        /** Languages written right-to-left. Used to set the layout direction. */
        private val RTL_LANGUAGES = setOf("fa", "ckb", "ar", "ur", "he", "ps", "sd")

        fun isRtlLanguage(language: String): Boolean = language.lowercase() in RTL_LANGUAGES

        /** Maps a stored language tag (or null) back to an option; unknown tags mean SYSTEM. */
        fun fromTag(tag: String?): AppLanguage {
            if (tag.isNullOrBlank()) return SYSTEM
            val lang = tag.substringBefore('-').lowercase()
            return entries.firstOrNull { it.tag == lang } ?: SYSTEM
        }
    }
}

/**
 * Thin wrapper over AppCompat per-app locales.
 * AppCompat stores the choice itself (see autoStoreLocales in the manifest),
 * and restarts the activity when it changes.
 */
object LanguageController {
    /** The language currently chosen inside the app (SYSTEM if none). */
    fun current(): AppLanguage {
        val locales = AppCompatDelegate.getApplicationLocales()
        return if (locales.isEmpty) AppLanguage.SYSTEM else AppLanguage.fromTag(locales[0]?.toLanguageTag())
    }

    fun apply(language: AppLanguage) {
        val list = language.tag?.let { LocaleListCompat.forLanguageTags(it) }
            ?: LocaleListCompat.getEmptyLocaleList()
        AppCompatDelegate.setApplicationLocales(list)
    }
}
