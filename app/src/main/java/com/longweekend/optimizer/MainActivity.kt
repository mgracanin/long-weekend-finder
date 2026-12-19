package com.longweekend.optimizer

import android.graphics.Color
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import android.os.Bundle
import android.os.StrictMode
import android.view.ViewTreeObserver
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.longweekend.optimizer.repository.ThemeMode
import com.longweekend.optimizer.ui.navigation.AppNavigation
import com.longweekend.optimizer.ui.theme.LongWeekendTheme
import com.longweekend.optimizer.ui.theme.applyNightMode
import com.longweekend.optimizer.viewmodel.MainViewModel
import kotlinx.coroutines.launch

// AppCompatActivity applies the in-app language and appearance chosen in the profile
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder(StrictMode.getThreadPolicy())
                    .detectDiskReads().detectDiskWrites().detectNetwork()
                    .penaltyLog().build()
            )
        }
        // Keep the launch window until we know the theme and whether to show onboarding.
        // Never block the main thread waiting for the repository files.
        val decor = window.decorView
        var ready = false
        decor.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (!ready) return false
                decor.viewTreeObserver.removeOnPreDrawListener(this)
                return true
            }
        })
        lifecycleScope.launch {
            val factory = MainViewModel.factory(application)
            val viewModel = ViewModelProvider(this@MainActivity, factory)[MainViewModel::class.java]
            viewModel.themeMode.value.applyNightMode()
            showApp(viewModel)
            ready = true
            val connectivity = getSystemService(ConnectivityManager::class.java) ?: return@launch
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                connectivity.validatedNetwork().collect { viewModel.onNetworkChanged(it) }
            }
        }
    }

    private fun showApp(viewModel: MainViewModel) {
        // Targeting API 35+ makes edge-to-edge mandatory; opt in explicitly so all versions match.
        // System-bar icons follow the app's appearance (set above), not only the phone's.
        val dark = resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES
        val barStyle = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
        else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
        if (dark && viewModel.themeMode.value == ThemeMode.OLED) {
            // Black from the very first frame instead of the regular dark window background
            window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.BLACK))
        }
        setContent {
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            LongWeekendTheme(darkTheme = isSystemInDarkTheme(), oled = themeMode == ThemeMode.OLED) {
                AppNavigation(viewModel = viewModel)
            }
        }
    }
}

// Only watch the default route while the app is visible. A Wi-Fi association
// alone is not enough to retry (for example, on a captive portal).
private fun ConnectivityManager.validatedNetwork() = callbackFlow<Long?> {
    fun report(network: Network?, capabilities: NetworkCapabilities?) {
        val validated = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        trySend(if (validated) network?.networkHandle else null)
    }
    val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            report(network, capabilities)
        }

        override fun onLost(network: Network) {
            trySend(null)
        }
    }
    val current = activeNetwork
    report(current, getNetworkCapabilities(current))
    registerDefaultNetworkCallback(callback)
    awaitClose { unregisterNetworkCallback(callback) }
}.distinctUntilChanged().flowOn(Dispatchers.IO)
