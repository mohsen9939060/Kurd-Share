package app.kurdshare.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.kurdshare.R

/**
 * Bundled Vazirmatn (SIL OFL). It covers Persian, the extra Sorani Kurdish
 * letters and Latin, so text looks the same on every phone.
 */
val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
)

private fun TextStyle.vazir(): TextStyle = copy(fontFamily = Vazirmatn)

/** Material 3 default type scale, with the bundled font applied to every style. */
fun appTypography(): Typography {
    val base = Typography()
    return base.copy(
        displayLarge = base.displayLarge.vazir(),
        displayMedium = base.displayMedium.vazir(),
        displaySmall = base.displaySmall.vazir(),
        headlineLarge = base.headlineLarge.vazir(),
        headlineMedium = base.headlineMedium.vazir(),
        headlineSmall = base.headlineSmall.vazir(),
        titleLarge = base.titleLarge.vazir(),
        titleMedium = base.titleMedium.vazir(),
        titleSmall = base.titleSmall.vazir(),
        bodyLarge = base.bodyLarge.vazir(),
        bodyMedium = base.bodyMedium.vazir(),
        bodySmall = base.bodySmall.vazir(),
        labelLarge = base.labelLarge.vazir(),
        labelMedium = base.labelMedium.vazir(),
        labelSmall = base.labelSmall.vazir(),
    )
}
