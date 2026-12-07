package com.atmacanext.app

import android.os.Bundle
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import com.atmacanext.app.automation.AppForegroundState
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import com.atmacanext.app.automation.AccessibilityServiceState
import com.atmacanext.app.ui.AtmacaNextApp
import com.atmacanext.app.ui.theme.AppThemeStore
import com.atmacanext.app.ui.theme.AtmacaNextTheme

class MainActivity : ComponentActivity() {
    private val accessObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            refreshAccess()
        }
    }
    private fun refreshAccess() {
        AccessibilityServiceState.refreshEnabled(this)
        val service = com.atmacanext.app.service.AutomationForegroundService
        val health = AccessibilityServiceState.health.value
        if (health.enabled && !service.accessibilityHeld) {
            runCatching { service.hold(this) }.onFailure {
                service.accessibilityHeld = false
                android.util.Log.w("Atmaca", "Ekran okuma bekleme servisi başlatılamadı", it)
            }
        } else if (!health.enabled && service.accessibilityHeld) service.release(this)
    }

    private var askedNotificationPermission = false
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AccessibilityServiceState.refreshEnabled(this)
        AppThemeStore.load(this)
        requestNotificationPermission()
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent {
            AtmacaNextTheme {
                AtmacaNextApp()
            }
        }
    }

    override fun onPause() {
        AppForegroundState.resumed = false
        contentResolver.unregisterContentObserver(accessObserver)
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        AppForegroundState.resumed = true
        getSystemService(android.app.NotificationManager::class.java)?.cancel(1210)
        contentResolver.registerContentObserver(
            Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES), false, accessObserver)
        refreshAccess()
    }

    private fun requestNotificationPermission() {
        if (askedNotificationPermission || android.os.Build.VERSION.SDK_INT < 33) return
        if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return
        askedNotificationPermission = true
        requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 41)
    }
}
