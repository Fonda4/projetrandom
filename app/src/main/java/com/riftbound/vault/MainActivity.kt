package com.riftbound.vault

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.riftbound.vault.domain.model.RegionTheme
import com.riftbound.vault.ui.RiftboundVaultApp
import com.riftbound.vault.ui.theme.RiftboundVaultTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        val app = application as RiftboundApplication
        setContent {
            val repo = app.container.collectionRepository
            val themeFlow = remember(repo) {
                repo.userPreferences
                    .map { it.regionTheme }
                    .distinctUntilChanged()
            }
            val regionTheme by themeFlow.collectAsStateWithLifecycle(initialValue = RegionTheme.HEXTECH)

            DisposableEffect(regionTheme.isLight) {
                val barStyle = if (regionTheme.isLight) {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                } else {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
                onDispose {}
            }

            RiftboundVaultTheme(regionTheme = regionTheme) {
                RiftboundVaultApp(container = app.container)
            }
        }
    }
}
