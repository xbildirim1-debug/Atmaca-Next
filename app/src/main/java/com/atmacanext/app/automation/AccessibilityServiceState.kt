package com.atmacanext.app.automation

import android.content.Context
import com.atmacanext.app.scheduling.DeviceReadinessChecker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class AccessibilityHealth(
    val enabled: Boolean = false,
    val connected: Boolean = false,
    val operational: Boolean = false,
    val lastEventAt: Long? = null,
    val activePackage: String? = null,
    val activeScreen: XScreen = XScreen.UNKNOWN,
    val popup: PopupType = PopupType.NONE,
    val revoked: Boolean = false,
    val checked: Boolean = false,
) {
    val needsInitialSetup: Boolean get() = checked && !enabled && !connected && !revoked
}

object AccessibilityServiceState {
    private val _health = MutableStateFlow(AccessibilityHealth())
    val health = _health.asStateFlow()

    @Synchronized fun onConnected(context: Context) {
        rememberGrant(context)
        _health.update { it.copy(enabled = true, connected = true, operational = true, revoked = false, checked = true) }
    }

    fun onDisconnected() {
        _health.update { it.copy(connected = false, operational = false) }
    }

    fun onEvent(packageName: String?, screen: XScreen, popup: PopupType) {
        _health.update { current -> current.copy(
            enabled = true,
            connected = true,
            operational = true,
            lastEventAt = System.currentTimeMillis(),
            activePackage = packageName,
            activeScreen = screen,
            popup = popup,
            revoked = false,
            checked = true,
        ) }
    }

    /** Android ayarındaki kalıcı yetki ile proses içindeki canlı bağlantı aynı şey değildir. */
    @Synchronized fun refreshEnabled(context: Context) {
        val granted = DeviceReadinessChecker.read(context).accessibilityEnabled
        val alive = AtmacaAccessibilityService.peek() != null
        val enabled = granted || alive
        if (enabled) rememberGrant(context)
        val wasEnabled = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_WAS_ENABLED, false)
        _health.update { it.copy(enabled = enabled, connected = alive, operational = alive,
            revoked = wasEnabled && !enabled, checked = true) }
    }

    private fun rememberGrant(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_WAS_ENABLED, false)) prefs.edit().putBoolean(KEY_WAS_ENABLED, true).apply()
    }

    private const val PREFS = "atmaca_a11y"
    private const val KEY_WAS_ENABLED = "was_enabled"
}
