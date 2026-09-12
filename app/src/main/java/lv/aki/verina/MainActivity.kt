package lv.aki.verina

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import lv.aki.verina.ui.navigation.VerinaNavGraph
import lv.aki.verina.ui.theme.VerinaTheme
import lv.aki.verina.web.service.WebControlPreferences
import lv.aki.verina.service.VerinaForegroundService

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            val preferences = WebControlPreferences(applicationContext)
            val shouldRun = combine(
                preferences.eventMonitorEnabled,
                preferences.enabled
            ) { eventEnabled, webEnabled -> eventEnabled || webEnabled }.first()
            if (shouldRun) {
                VerinaForegroundService.reconcile(this@MainActivity)
            }
        }
        enableEdgeToEdge()
        setContent {
            VerinaTheme {
                val navController = rememberNavController()
                VerinaNavGraph(navController = navController)
            }
        }
    }
}
