package app.hedgefundtips

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.core.util.Consumer
import androidx.navigation.compose.rememberNavController
import app.hedgefundtips.ui.navigation.HftApp
import app.hedgefundtips.ui.theme.HedgeFundTipsTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app always uses the light design v3 palette, so the bar icons are always dark.
        val bars = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        setContent {
            val navController = rememberNavController()
            // The launch intent's deep link is handled by the NavHost. Later ones (singleTop) arrive as new intents;
            // a listener, not stored state, so a recreated activity never replays an old one.
            DisposableEffect(navController) {
                val listener = Consumer<Intent> { navController.handleDeepLink(it) }
                addOnNewIntentListener(listener)
                onDispose { removeOnNewIntentListener(listener) }
            }
            HedgeFundTipsTheme {
                HftApp(navController)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }
}
