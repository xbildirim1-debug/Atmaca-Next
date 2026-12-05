package com.atmacanext.app.automation

import android.graphics.Rect
import com.atmacanext.app.automation.LinkedPostEngagement.Step
import org.junit.Assert.*
import org.junit.Test

class LinkedPostLaunch27_78Test {
    private val link = requireNotNull(PostLink.parse("https://x.com/yazar/status/2129158611418886205?s=19"))
    private var flow = fromHomeAfterLaunch(link)
    private fun n(label: String, y: Int, x: Int = 20) = NodeSnapshot(label, null, null, "Button", true, true,
        Rect().apply { left = x; right = x + 120; top = y; bottom = y + 40 })
    private fun frame(screen: XScreen, time: Long, nodes: List<NodeSnapshot> = emptyList(), popup: PopupType = PopupType.NONE) =
        flow.read(nodes, screen, popup, 7, time).also { step ->
            if (step is Step.Open) flow.activityResult(step.route, true, time)
        }
    private fun post(author: String = "yazar") = listOf(n("Gönderi", 30), n("@$author", 150), n("Takip et", 140, 490))

    @Test fun copiedAndroidLinkUsesTheSameIntegerIdInBothRoutes() {
        assertEquals("twitter://status?status_id=2129158611418886205", link.uri(PostLink.Route.NATIVE))
        assertEquals("https://x.com/yazar/status/2129158611418886205", link.uri(PostLink.Route.HTTPS))
    }

    @Test fun drawerHeaderIdentifiesActorEvenWithTimelineBehindIt() {
        val drawer = listOf(n("@feed", 125, 760), n("@Current", 160), n("Profil", 335),
            n("@wrong", 100).copy(visible = false), n("@below", 550))
        assertEquals("current", AccountSwitcherInspector.visibleDrawerHandle(drawer))
    }

    @Test fun missingOrAmbiguousDrawerDoesNotProveAnAccount() {
        assertNull(AccountSwitcherInspector.visibleDrawerHandle(listOf(n("Hesaplar", 15), n("@candidate", 130))))
        assertNull(AccountSwitcherInspector.visibleDrawerHandle(listOf(n("@one", 75), n("@two", 130), n("Profil", 300))))
    }

    @Test fun videoSequenceFallsBackOnceWhenAndroidKeepsShowingTheActingProfile() {
        val own = listOf(n("@acting", 120), n("Profili düzenle", 300))
        assertEquals(Step.Wait, frame(XScreen.HOME, 200))
        assertEquals(Step.Wait, frame(XScreen.PROFILE, 3999, own))
        assertEquals(Step.Open(PostLink.Route.NATIVE), frame(XScreen.PROFILE, 4000, own))
        assertEquals(Step.Wait, frame(XScreen.PROFILE, 5000, own))
        assertFalse(flow.reachedPost)
        val action = frame(XScreen.TWEET_DETAIL, 5600, post())
        assertTrue(action is Step.Tap && action.label == "Takip et")
        assertTrue(flow.reachedPost)
    }

    @Test fun rejectedHttpsIntentCanImmediatelyUseNativeButOnlyOnce() {
        flow = fromHomeAfterLaunch(link, accepted = false)
        assertEquals(Step.Open(PostLink.Route.NATIVE), frame(XScreen.HOME, 35))
        assertEquals(Step.Wait, frame(XScreen.HOME, 36))
        assertEquals(Step.Wait, frame(XScreen.HOME, 4500))
        val result = frame(XScreen.HOME, 15_036)
        assertTrue(result is Step.Stop && link.id in result.reason && "HOME" in result.reason)
    }

    @Test fun directArrivalOrPendingFollowNeverRelaunches() {
        assertTrue(frame(XScreen.TWEET_DETAIL, 500, post()) is Step.Tap)
        assertEquals(Step.Wait, frame(XScreen.PROFILE, 4700))
        assertEquals(Step.Wait, frame(XScreen.HOME, 4800))
        assertEquals(Step.Wait, frame(XScreen.TWEET_DETAIL, 4900, post()))
    }

    @Test fun aDifferentTweetOrAnAccountSheetIsNotAnArrival() {
        assertTrue(frame(XScreen.ACCOUNT_SWITCHER, 4200, post()) is Step.Stop)
        assertEquals(Step.Open(PostLink.Route.NATIVE), frame(XScreen.TWEET_DETAIL, 4500, post("someone_else")))
        val conflict = n("https://x.com/yazar/status/999", 220).copy(viewId = "post_detail_permalink")
        assertEquals(Step.Wait, frame(XScreen.TWEET_DETAIL, 4800, post() + conflict))
        assertFalse(flow.reachedPost)
    }

    @Test fun blockedPostDoesNotTryAnotherRouteThroughAnXWarning() {
        assertTrue(frame(XScreen.DIALOG, 4500, popup = PopupType.RATE_LIMIT) is Step.Stop)
    }
}
