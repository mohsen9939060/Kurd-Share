package app.kurdshare

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.kurdshare.ui.home.HomeScreen
import app.kurdshare.ui.theme.KurdShareTheme

/** Single-activity host. All screens are Jetpack Compose. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KurdShareTheme {
                HomeScreen()
            }
        }
    }
}
