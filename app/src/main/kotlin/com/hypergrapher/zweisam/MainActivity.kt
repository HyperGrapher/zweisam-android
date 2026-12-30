package com.hypergrapher.zweisam

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hypergrapher.zweisam.crash.CrashScreen
import com.hypergrapher.zweisam.speech.SpeedPage
import com.hypergrapher.zweisam.speech.SpeedViewModel
import com.hypergrapher.zweisam.ui.ZweisamTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // White symbols in the bars, also when the phone itself is light.
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        super.onCreate(savedInstanceState)
        val container = (application as App).container
        setContent {
            // Burak's page, so Turkish and turquoise. From A1 on the signed-in person decides.
            ZweisamTheme {
                var crash by rememberSaveable { mutableStateOf(container.crashReport.read()) }
                val report = crash
                if (report != null) {
                    CrashScreen(
                        report = report,
                        onClose = {
                            container.crashReport.delete()
                            crash = null
                        },
                    )
                } else {
                    SpeedPage(
                        viewModel {
                            with(container) {
                                SpeedViewModel(if (webUrl.isEmpty()) null else models, engine, recorder)
                            }
                        },
                    )
                }
            }
        }
    }
}
