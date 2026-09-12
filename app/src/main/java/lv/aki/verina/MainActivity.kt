package lv.aki.verina

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import lv.aki.verina.ui.navigation.VerinaNavGraph
import lv.aki.verina.ui.theme.VerinaTheme
import lv.aki.verina.web.service.WebControlPreferences
import lv.aki.verina.web.service.WebControlService

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            if (WebControlPreferences(applicationContext).enabled.first()) {
                WebControlService.start(this@MainActivity)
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
