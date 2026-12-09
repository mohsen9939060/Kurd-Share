package app.kurdshare.ui.theme

import androidx.annotation.StringRes
import app.kurdshare.R

/** The five app themes. [key] is what gets stored on disk, so never rename a key. */
enum class ThemeId(val key: String, @StringRes val labelRes: Int, val palette: AppPalette) {
    SUN("sun", R.string.theme_sun, ColorTokens.Sun),
    SKY("sky", R.string.theme_sky, ColorTokens.Sky),
    MINT("mint", R.string.theme_mint, ColorTokens.Mint),
    DUSK("dusk", R.string.theme_dusk, ColorTokens.Dusk),
    FLAG("flag", R.string.theme_flag, ColorTokens.Flag);

    companion object {
        /** Returns null for an unknown or missing key (caller picks the default). */
        fun fromKey(key: String?): ThemeId? = entries.firstOrNull { it.key == key }

        /** Default when the user never chose: calm dark theme if the system is dark. */
        fun default(systemDark: Boolean): ThemeId = if (systemDark) DUSK else SUN
    }
}
