package com.atmacanext.app

import android.os.Bundle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import com.atmacanext.app.automation.ForegroundPostOpener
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
            AccessibilityServiceState.refreshEnabled(this@MainActivity)
        }
    }
    private var askedNotificationPermission = false
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AccessibilityServiceState.refreshEnabled(this)
        AppThemeStore.load(this)
        lifecycleScope.launch { ForegroundPostOpener.pending.collect { openPendingPost() } }
        requestNotificationPermission()
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent {
            AtmacaNextTheme {
                AtmacaNextApp()
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) openPendingPost()
    }

    override fun onPostResume() {
        super.onPostResume()
        openPendingPost()
    }

    private fun openPendingPost() {
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) && hasWindowFocus() && !isFinishing)
            ForegroundPostOpener.dispatch(this)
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
        AccessibilityServiceState.refreshEnabled(this)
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
