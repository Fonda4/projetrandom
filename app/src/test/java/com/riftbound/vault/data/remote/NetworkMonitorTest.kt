package com.riftbound.vault.data.remote

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.NetworkInfo
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetwork
import org.robolectric.shadows.ShadowNetworkCapabilities
import org.robolectric.shadows.ShadowNetworkInfo

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class NetworkMonitorTest {

    private lateinit var context: Context
    private lateinit var connectivityManager: ConnectivityManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        connectivityManager = context.getSystemService(ConnectivityManager::class.java)
        Shadows.shadowOf(connectivityManager).clearAllNetworks()
    }

    @Test
    fun `isCurrentlyOnline returns false without an active network`() {
        assertFalse(NetworkMonitor(context).isCurrentlyOnline())
    }

    @Test
    fun `isOnline emits the current connectivity state`() = runTest {
        assertFalse(NetworkMonitor(context).isOnline.first())
    }

    @Test
    fun `network monitor reports a validated active network`() = runTest {
        val network = ShadowNetwork.newInstance(1)
        val networkInfo = ShadowNetworkInfo.newInstance(
            NetworkInfo.DetailedState.CONNECTED,
            ConnectivityManager.TYPE_WIFI,
            0,
            true,
            NetworkInfo.State.CONNECTED
        )
        val shadow = Shadows.shadowOf(connectivityManager)
        shadow.addNetwork(network, networkInfo)
        shadow.setActiveNetworkInfo(networkInfo)
        val capabilities = ShadowNetworkCapabilities.newInstance()
        val capabilitiesShadow = Shadows.shadowOf(capabilities)
        capabilitiesShadow.addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        capabilitiesShadow.addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        shadow.setNetworkCapabilities(network, capabilities)
        val monitor = NetworkMonitor(context)

        assertTrue(monitor.isCurrentlyOnline())
        assertTrue(monitor.isOnline.first())
    }
}
