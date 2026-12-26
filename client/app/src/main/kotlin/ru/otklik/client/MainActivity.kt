package ru.otklik.client

import android.Manifest
import android.content.pm.PackageManager
import android.net.InetAddresses
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.RequiresApi
import androidx.core.net.toUri

class MainActivity : ComponentActivity() {
    private val holder by viewModels<ClientViewModel>()

    private val requestNetwork = registerForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (allowed) holder.model.login() else holder.model.localNetworkDenied()
    }

    private fun login() {
        val model = holder.model
        if (Build.VERSION.SDK_INT >= 37 &&
            checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED &&
            isLocalServer(model.server)
        ) {
            requestNetwork.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
        } else {
            model.login()
        }
    }

    @RequiresApi(37)
    private fun isLocalServer(address: String): Boolean {
        val host = address.trim().toUri().host ?: return false
        if (host.endsWith(".local", ignoreCase = true)) return true
        if (!InetAddresses.isNumericAddress(host)) return false
        val ip = InetAddresses.parseNumericAddress(host)
        return ip.isSiteLocalAddress || ip.isLinkLocalAddress
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val preferences = getSharedPreferences("appearance", MODE_PRIVATE)
        val appearance = Appearance(preferences.getBoolean("winter", true)) { winter ->
            preferences.edit().putBoolean("winter", winter).apply()
        }
        setContent {
            val model = holder.model
            BackHandler(enabled = model.canGoBack || model.busy != null) { model.back() }
            OtklikApp(model, appearance, onLogin = ::login)
        }
    }
}
