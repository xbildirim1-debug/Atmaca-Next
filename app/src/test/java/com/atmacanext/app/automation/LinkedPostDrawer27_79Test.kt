package com.atmacanext.app.automation

import android.graphics.Rect
import com.atmacanext.app.automation.LinkedPostEngagement.Step
import org.junit.Assert.*
import org.junit.Test

/** The older post-action fixtures begin at t=0, just after dispatch from the home screen. */
internal fun fromHomeAfterLaunch(link: PostLink, accepted: Boolean = true): LinkedPostEngagement {
    val flow = LinkedPostEngagement(link, "acting", -500)
    assertEquals(Step.Wait, flow.read(emptyList(), XScreen.HOME, PopupType.NONE, 7, -400))
    assertEquals(Step.Open(PostLink.Route.HTTPS), flow.read(emptyList(), XScreen.HOME, PopupType.NONE, 7, 0))
    flow.activityResult(PostLink.Route.HTTPS, accepted, 0)
    return flow
}

class LinkedPostDrawer27_79Test {
    private val link = requireNotNull(PostLink.parse("https://x.com/author/status/987654"))
    private val flow = LinkedPostEngagement(link, "acting", 0)
    private fun node(text: String, y: Int, x: Int = 15) = NodeSnapshot(text, null, null, "Button", true, true,
        Rect().apply { left = x; top = y; right = x + 100; bottom = y + 40 })
    private val drawer = listOf(node("@acting", 140), node("Profil", 320))
    private val post = listOf(node("Gönderi", 10), node("@author", 145), node("Takip et", 145, 500))
    private fun frame(time: Long, screen: XScreen, nodes: List<NodeSnapshot> = emptyList(), window: Int? = 7,
                      popup: PopupType = PopupType.NONE) = flow.read(nodes, screen, popup, window, time).also { step ->
        if (step is Step.Open) flow.activityResult(step.route, true, time)
    }

    @Test fun twoAcceptedRequestsInTheOpenDrawerAreReplacedWithOneLaunchFromHome() {
        assertEquals(Step.CloseAccountDrawer, frame(0, XScreen.ACCOUNT_DRAWER, drawer))
        assertEquals(Step.Wait, frame(400, XScreen.ACCOUNT_DRAWER, drawer))
        assertEquals(Step.Wait, frame(700, XScreen.UNKNOWN))
        assertEquals(Step.Wait, frame(1000, XScreen.HOME))
        assertEquals(Step.Open(PostLink.Route.HTTPS), frame(1400, XScreen.HOME))
        assertEquals(Step.Wait, frame(5399, XScreen.HOME))
        assertEquals(Step.Open(PostLink.Route.NATIVE), frame(5400, XScreen.HOME))
        assertEquals(Step.Wait, frame(6000, XScreen.HOME))
        assertEquals(Step.Tap(2, "Takip et"), frame(6400, XScreen.TWEET_DETAIL, post))
    }

    @Test fun persistentDrawerGetsAtMostTwoBacksAndNoLink() {
        val steps = (0..10500 step 250).map { frame(it.toLong(), XScreen.ACCOUNT_DRAWER, drawer) }
        assertEquals(2, steps.count { it == Step.CloseAccountDrawer })
        assertTrue(steps.all { it == Step.CloseAccountDrawer || it == Step.Wait || it is Step.Stop })
        assertTrue((steps.last() as Step.Stop).reason.contains("menüsünden çıkış"))
    }

    @Test fun ambiguousOrWrongAccountCannotBeDismissedOrLaunched() {
        assertEquals(Step.Wait, frame(0, XScreen.ACCOUNT_DRAWER, drawer + node("@second", 200)))
        assertTrue(frame(400, XScreen.ACCOUNT_DRAWER, listOf(node("@other", 140), node("Profil", 320))) is Step.Stop)
    }

    @Test fun overlayOrChangedWindowResetsTheClearScreenObservation() {
        assertEquals(Step.Wait, frame(0, XScreen.HOME))
        assertEquals(Step.Wait, frame(310, XScreen.HOME, popup = PopupType.UNKNOWN_DIALOG))
        assertEquals(Step.Wait, frame(600, XScreen.HOME))
        assertEquals(Step.Wait, frame(950, XScreen.HOME, window = 8))
        assertEquals(Step.Wait, frame(1400, XScreen.HOME, window = null))
        assertEquals(Step.Wait, frame(1600, XScreen.HOME, window = 8))
        assertEquals(Step.Open(PostLink.Route.HTTPS), frame(2000, XScreen.HOME, window = 8))
    }

    @Test fun aPreExistingPostCannotReceiveActionsBeforeAnyLaunch() {
        assertEquals(Step.Wait, frame(0, XScreen.TWEET_DETAIL, post))
        assertEquals(Step.Wait, frame(800, XScreen.TWEET_DETAIL, post))
        assertEquals(Step.Wait, frame(900, XScreen.PROFILE))
        assertEquals(Step.Wait, frame(1400, XScreen.PROFILE))
        assertFalse(flow.reachedPost)
    }

    @Test fun verifiedOwnProfileRevealedByDrawerIsAlsoAValidDeparture() {
        val profile = listOf(node("@acting", 140), node("Profili düzenle", 250), node("8 takipçi", 450),
            node("20 takip ediliyor", 450, 280))
        assertEquals(Step.CloseAccountDrawer, frame(0, XScreen.ACCOUNT_DRAWER, drawer))
        assertEquals(Step.Wait, frame(600, XScreen.PROFILE, profile))
        assertEquals(Step.Open(PostLink.Route.HTTPS), frame(1000, XScreen.PROFILE, profile))
    }

    @Test fun fallbackCannotFireBehindAReopenedDrawer() {
        assertEquals(Step.Wait, frame(0, XScreen.HOME))
        assertEquals(Step.Open(PostLink.Route.HTTPS), frame(400, XScreen.HOME))
        assertEquals(Step.CloseAccountDrawer, frame(4600, XScreen.ACCOUNT_DRAWER, drawer))
        assertEquals(Step.Wait, frame(5200, XScreen.HOME))
        assertEquals(Step.Open(PostLink.Route.NATIVE), frame(5600, XScreen.HOME))
    }

    @Test fun targetRevealedByClosingDrawerAfterDispatchUsesTheExistingRequest() {
        assertEquals(Step.Wait, frame(0, XScreen.HOME))
        assertEquals(Step.Open(PostLink.Route.HTTPS), frame(400, XScreen.HOME))
        assertEquals(Step.CloseAccountDrawer, frame(4600, XScreen.ACCOUNT_DRAWER, drawer))
        assertEquals(Step.Wait, frame(5000, XScreen.TWEET_DETAIL, post))
        assertEquals(Step.Tap(2, "Takip et"), frame(5400, XScreen.TWEET_DETAIL, post))
        assertTrue(flow.reachedPost)
    }

    @Test fun accountPickerOrRestrictionStopsBeforeOpeningLink() {
        assertTrue(frame(0, XScreen.ACCOUNT_SWITCHER) is Step.Stop)
        assertTrue(frame(100, XScreen.DIALOG, popup = PopupType.RATE_LIMIT) is Step.Stop)
    }
}
