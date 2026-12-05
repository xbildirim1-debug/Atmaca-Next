package com.atmacanext.app.automation

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE, application = android.app.Application::class)
class ForegroundPost27_80Test {
    private val link = requireNotNull(PostLink.parse("https://x.com/author/status/98765?s=19"))
    private val flow = LinkedPostEngagement(link, "acting", 0)
    private val host = Robolectric.buildActivity(Activity::class.java).setup()
    private val accepted = mutableListOf<Boolean>()

    @After fun clearRequest() { ForegroundPostOpener.cancel(); host.pause().stop().destroy() }

    private fun home(now: Long) = flow.read(emptyList(), XScreen.HOME, PopupType.NONE, 11, now)
    private fun request(route: PostLink.Route, active: () -> Boolean = { true }) {
        ForegroundPostOpener.offer(ForegroundPostOpener.Request(link, route, active) { accepted.add(it) })
    }
    private fun prepare() {
        assertEquals(LinkedPostEngagement.Step.Wait, home(0))
        assertEquals(LinkedPostEngagement.Step.Open(PostLink.Route.HTTPS), home(300))
    }

    @Test fun launchesSharedHttpsLinkOnceFromTheFocusedAndroidActivity() {
        request(PostLink.Route.HTTPS)
        host.windowFocusChanged(false)
        ForegroundPostOpener.dispatch(host.get())
        assertNull(shadowOf(host.get()).nextStartedActivity)
        host.windowFocusChanged(true)
        ForegroundPostOpener.dispatch(host.get())
        val intent = shadowOf(host.get()).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("com.twitter.android", intent.`package`)
        assertEquals("https://x.com/author/status/98765", intent.dataString)
        assertEquals(0, intent.flags)
        ForegroundPostOpener.dispatch(host.get())
        assertNull(shadowOf(host.get()).nextStartedActivity)
        assertEquals(listOf(true), accepted)
    }

    @Test fun cancelledOrStaleSessionCannotLaunchWhenFocusReturns() {
        request(PostLink.Route.HTTPS)
        ForegroundPostOpener.cancel()
        host.windowFocusChanged(true)
        ForegroundPostOpener.dispatch(host.get())
        request(PostLink.Route.NATIVE) { false }
        ForegroundPostOpener.dispatch(host.get())
        assertNull(shadowOf(host.get()).nextStartedActivity)
        assertTrue(accepted.isEmpty())
    }

    @Test fun homeAndTaskSwitcherWhileReturningToAtmacaDoNotConsumeTheFallback() {
        prepare()
        assertEquals(LinkedPostEngagement.Step.Wait, home(5000))
        assertEquals(LinkedPostEngagement.Step.Wait, flow.outsideBeforeArrival(7000, "launcher", false))
        assertEquals(LinkedPostEngagement.Step.Wait, flow.outsideBeforeArrival(7100, "Atmaca", true))
        flow.activityResult(PostLink.Route.HTTPS, true, 7500)
        assertEquals(LinkedPostEngagement.Step.Wait, home(11499))
        assertEquals(LinkedPostEngagement.Step.Open(PostLink.Route.NATIVE), home(11500))
    }

    @Test fun returningToAtmacaAfterDispatchIsNavigationUntilTheTargetIsSeen() {
        prepare()
        flow.activityResult(PostLink.Route.HTTPS, true, 700)
        assertEquals(LinkedPostEngagement.Step.Wait, flow.outsideBeforeArrival(3000, "Atmaca", true))
        assertEquals(LinkedPostEngagement.Step.Open(PostLink.Route.NATIVE), flow.outsideBeforeArrival(4800, "Atmaca", true))
        request(PostLink.Route.NATIVE)
        host.windowFocusChanged(true)
        ForegroundPostOpener.dispatch(host.get())
        assertEquals("twitter://status?status_id=98765", shadowOf(host.get()).nextStartedActivity.dataString)
        flow.activityResult(PostLink.Route.NATIVE, true, 4900)
        assertEquals(LinkedPostEngagement.Step.Wait, home(13000))
        assertTrue(flow.outsideBeforeArrival(20000, "Atmaca", true) is LinkedPostEngagement.Step.Stop)
    }

    @Test fun timeoutWhileWaitingForFocusIsDistinguishedFromAnUnconfirmedAction() {
        prepare()
        val end = flow.outsideBeforeArrival(12300, "Atmaca", true) as LinkedPostEngagement.Step.Stop
        assertTrue(end.reason.contains("penceresi"))
        assertFalse(flow.reachedPost)
    }

    @Test fun verifiedAccountToActivityToPostIgnoresFeedAndConfirmsOnlyTheTarget() {
        prepare()
        val route = PostLink.Route.HTTPS
        ForegroundPostOpener.offer(ForegroundPostOpener.Request(link, route, { true }) { ok ->
            flow.activityResult(route, ok, 2000)
        })
        assertEquals(LinkedPostEngagement.Step.Wait, flow.outsideBeforeArrival(1600, "Atmaca", true))
        host.windowFocusChanged(true)
        ForegroundPostOpener.dispatch(host.get())
        val delivered = requireNotNull(PostLink.parse(shadowOf(host.get()).nextStartedActivity.dataString))
        assertEquals(link, delivered)
        assertEquals(LinkedPostEngagement.Step.Wait, home(2300))
        fun detail(id: String) = listOf(
            NodeSnapshot("Gönderi", null, null, "TextView", true, true, android.graphics.Rect(0, 10, 120, 50)),
            NodeSnapshot("@author", null, null, "TextView", true, true, android.graphics.Rect(15, 140, 160, 180)),
            NodeSnapshot("Takip et", null, null, "Button", true, true, android.graphics.Rect(460, 140, 580, 180)),
            NodeSnapshot("https://x.com/author/status/$id", null, "post_detail_permalink", "TextView", true, true,
                android.graphics.Rect(15, 250, 450, 300))
        )
        assertEquals(LinkedPostEngagement.Step.Wait, flow.read(detail("888"), XScreen.TWEET_DETAIL, PopupType.NONE, 42, 2600))
        assertEquals(LinkedPostEngagement.Step.Tap(2, "Takip et"),
            flow.read(detail(delivered.id), XScreen.TWEET_DETAIL, PopupType.NONE, 42, 3100))
        assertFalse(flow.opening)
        assertEquals(LinkedPostEngagement.Step.Wait, flow.read(detail(delivered.id), XScreen.TWEET_DETAIL, PopupType.NONE, 42, 3400))
    }

    class NoHandler : Activity() {
        override fun startActivity(intent: Intent?) { throw ActivityNotFoundException() }
    }

    @Test fun missingHandlerIsReportedAndAllowsOnlyOneOtherRoute() {
        val unable = Robolectric.buildActivity(NoHandler::class.java).setup().windowFocusChanged(true)
        prepare()
        request(PostLink.Route.HTTPS)
        ForegroundPostOpener.dispatch(unable.get())
        assertEquals(listOf(false), accepted)
        flow.activityResult(PostLink.Route.HTTPS, false, 1000)
        assertEquals(LinkedPostEngagement.Step.Open(PostLink.Route.NATIVE), flow.outsideBeforeArrival(1001, "Atmaca", true))
        flow.activityResult(PostLink.Route.NATIVE, false, 1020)
        assertTrue(flow.outsideBeforeArrival(1021, "Atmaca", true) is LinkedPostEngagement.Step.Stop)
        unable.pause().stop().destroy()
    }
}
