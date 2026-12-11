package app.kurdshare

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import app.kurdshare.ui.KurdShareApp
import app.kurdshare.ui.discovery.DiscoveryViewModel
import app.kurdshare.ui.settings.BackupViewModel
import app.kurdshare.ui.settings.SettingsViewModel

/**
 * Single-activity host. It extends AppCompatActivity because per-app language
 * switching (AppCompatDelegate.setApplicationLocales) needs it on Android < 13.
 */
class MainActivity : AppCompatActivity() {
    private val settingsViewModel: SettingsViewModel by viewModels {
        SettingsViewModel.Factory(applicationContext)
    }

    private val backupViewModel: BackupViewModel by viewModels {
        BackupViewModel.Factory(applicationContext)
    }

    private val discoveryViewModel: DiscoveryViewModel by viewModels {
        DiscoveryViewModel.Factory(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KurdShareApp(
                viewModel = settingsViewModel,
                backupViewModel = backupViewModel,
                discoveryViewModel = discoveryViewModel,
                onSystemBars = ::applySystemBars,
            )
        }
    }

    /** Dark icons on light themes, light icons on dark themes; bars stay transparent. */
    private fun applySystemBars(dark: Boolean) {
        val style = if (dark) {
            SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
}
