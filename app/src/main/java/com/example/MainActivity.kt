package com.example

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.Brand
import com.example.data.network.PortalNetworkClient
import com.example.ui.navigation.EmpleoNavGraph
import com.example.ui.screens.main.MainViewModel
import com.example.ui.theme.EmpleoEcTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val mainViewModel: MainViewModel by viewModels()

    @Inject
    lateinit var portalNetworkClient: PortalNetworkClient

    private var lastBackgroundedAtMillis: Long = 0L

    override fun onStart() {
        super.onStart()
        val backgroundedAt = lastBackgroundedAtMillis
        if (backgroundedAt > 0L && System.currentTimeMillis() - backgroundedAt >= Brand.IDLE_EVICT_THRESHOLD_MS) {
            portalNetworkClient.evictIdleConnections()
        }
    }

    override fun onStop() {
        lastBackgroundedAtMillis = System.currentTimeMillis()
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            splashScreen.setOnExitAnimationListener { splashScreenView ->
                splashScreenView.remove()
            }
        }
        enableEdgeToEdge()

        setContent {
            val isDarkTheme by mainViewModel.isDarkTheme.collectAsStateWithLifecycle()

            LaunchedEffect(isDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
            }

            EmpleoEcTheme(darkTheme = isDarkTheme) {
                EmpleoNavGraph(mainViewModel = mainViewModel)
            }
        }
    }
}
