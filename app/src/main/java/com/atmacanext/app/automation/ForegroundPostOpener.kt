package com.atmacanext.app.automation

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Single-use in-process handoff from the verified task to the focused Atmaca Activity. */
internal object ForegroundPostOpener {
    class Request(val link: PostLink, val route: PostLink.Route, val active: () -> Boolean, val result: (Boolean) -> Unit)

    private val requests = MutableStateFlow<Request?>(null)
    val pending = requests.asStateFlow()

    @Synchronized fun offer(request: Request) { requests.value = request }
    @Synchronized fun cancel() { requests.value = null }

    @Synchronized fun dispatch(activity: Activity) {
        val request = requests.value ?: return
        if (!activity.hasWindowFocus() || activity.isFinishing || activity.isDestroyed) return
        requests.value = null
        if (!request.active()) return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(request.link.uri(request.route))).setPackage("com.twitter.android")
        val accepted = try {
            activity.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            false
        } catch (e: SecurityException) {
            false
        }
        OperationLog.i("LINK_OPEN", "Atmaca ön planda gönderi=${request.link.id} yol=${request.route} Android isteği=$accepted")
        request.result(accepted)
    }
}
