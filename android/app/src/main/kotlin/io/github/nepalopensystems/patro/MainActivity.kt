package io.github.nepalopensystems.patro

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.nepalopensystems.patro.ui.PatroApp
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val model by viewModels<PatroViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen().setKeepOnScreenCondition { model.state == null }
        enableEdgeToEdge(
            SystemBarStyle.dark(Color.TRANSPARENT),
            SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            val state = model.state
            ReportDrawnWhen { state != null }
            if (state != null) {
                val lifecycle = LocalLifecycleOwner.current.lifecycle
                LaunchedEffect(state, lifecycle) {
                    lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                        while (true) {
                            state.now = nowMinutes()
                            delay(60_000 - System.currentTimeMillis() % 60_000)
                        }
                    }
                }
                PatroApp(state)
            }
        }
    }
}
