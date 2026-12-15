package com.riftbound.vault

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.riftbound.vault.ui.RiftboundVaultApp
import com.riftbound.vault.ui.theme.RiftboundVaultTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        val app = application as RiftboundApplication
        setContent {
            RiftboundVaultTheme {
                RiftboundVaultApp(container = app.container)
            }
        }
    }
}
