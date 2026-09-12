package lv.aki.verina.ui.screen.settings

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lv.aki.verina.service.VerinaForegroundService
import lv.aki.verina.web.service.NetworkAddressProvider
import lv.aki.verina.web.service.WebControlPreferences
import lv.aki.verina.web.service.WebControlService
import lv.aki.verina.web.service.WebControlStatus
import lv.aki.verina.web.service.WebControlStatusStore

data class SettingsUiState(
    val isServiceRunning: Boolean = false,
    val isBatteryOptimizationIgnored: Boolean = false,
    val webControlEnabled: Boolean = false,
    val webControl: WebControlPresentation = WebControlPresentation("已关闭")
)

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val webControlPreferences = WebControlPreferences(application)
    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()
    private val connectivityManager = application.getSystemService(ConnectivityManager::class.java)
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = refreshWebControlAddress()
        override fun onLost(network: Network) = refreshWebControlAddress()
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) =
            refreshWebControlAddress()
    }

    init {
        runCatching { connectivityManager.registerDefaultNetworkCallback(networkCallback) }
        viewModelScope.launch {
            combine(webControlPreferences.enabled, WebControlStatusStore.status) { enabled, status ->
                enabled to status
            }.collect { (enabled, status) ->
                _state.update {
                    it.copy(
                        webControlEnabled = enabled,
                        webControl = presentWebControl(enabled, status, NetworkAddressProvider.currentAddress())
                    )
                }
            }
        }
    }

    override fun onCleared() {
        runCatching { connectivityManager.unregisterNetworkCallback(networkCallback) }
        super.onCleared()
    }

    private fun refreshWebControlAddress() {
        viewModelScope.launch {
            _state.update {
                it.copy(
                    webControl = presentWebControl(
                        it.webControlEnabled,
                        WebControlStatusStore.status.value,
                        NetworkAddressProvider.currentAddress()
                    )
                )
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val pm = app.getSystemService(Context.POWER_SERVICE) as PowerManager
            _state.update {
                it.copy(
                isServiceRunning = isServiceRunning(),
                    isBatteryOptimizationIgnored = pm.isIgnoringBatteryOptimizations(app.packageName),
                    webControl = presentWebControl(
                        it.webControlEnabled,
                        WebControlStatusStore.status.value,
                        NetworkAddressProvider.currentAddress()
                    )
                )
            }
        }
    }

    fun toggleService(context: Context) {
        val intent = Intent(context, VerinaForegroundService::class.java)
        if (_state.value.isServiceRunning) {
            context.stopService(intent)
        } else {
            ContextCompat.startForegroundService(context, intent)
        }
        viewModelScope.launch {
            kotlinx.coroutines.delay(500)
            refresh()
        }
    }

    fun requestBatteryOptimizationExemption(context: Context) {
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun toggleWebControl(context: Context, enabled: Boolean) {
        viewModelScope.launch {
            if (enabled) WebControlStatusStore.update(WebControlStatus.Starting)
            webControlPreferences.setEnabled(enabled)
            if (enabled) WebControlService.start(context) else WebControlService.stop(context)
        }
    }

    fun retryWebControl(context: Context) {
        WebControlStatusStore.update(WebControlStatus.Starting)
        WebControlService.start(context)
    }

    private fun isServiceRunning(): Boolean {
        val app = getApplication<Application>()
        val manager = app.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        @Suppress("DEPRECATION")
        return manager.getRunningServices(Int.MAX_VALUE)
            .any { it.service.className == VerinaForegroundService::class.java.name }
    }
}
