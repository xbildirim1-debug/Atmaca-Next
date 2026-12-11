package com.atmacanext.app.automation

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import com.atmacanext.app.automation.LinkedPostEngagement.Step
import com.atmacanext.app.automation.LinkedPostSearch.Action
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE, application = android.app.Application::class)
class ExploreAccount27_88Test {
    private fun node(label: String, x: Int, y: Int, width: Int, height: Int = 55,
                     id: String? = null, type: String = "TextView") =
        NodeSnapshot(label, null, id, type, true, true, Rect(x, y, x + width, y + height))
    private val root = node("", 0, 56, 1080, 2230, type = "FrameLayout").copy(clickable = false)
    // Layout reconstructed from the 17:45 recording. Bottom navigation is out of view.
    private val explore = listOf(root, node("", 42, 132, 92, 92, type = "ImageView"),
        node("Ara", 181, 121, 744, 112), node("Ayarlar", 954, 133, 95, 85),
        node("Keşfet", 28, 301, 174), node("Gündemdekiler", 252, 301, 341),
        node("Haberler", 645, 301, 178), node("Spor", 913, 301, 99),
        node("Bizimkisi Kara Sevda", 37, 793, 700), node("Türkiye içinde gündemde", 37, 1100, 550),
        node("Mert Hakan", 37, 1280, 300))
    private val link = PostLink("sabriamcaparodi", "2129317303661539668")
    private val flow = LinkedPostEngagement(link, "acting", 0)
    private val drawer = listOf(node("@acting", 28, 290, 360), node("Profil", 30, 600, 250))
    private fun read(nodes: List<NodeSnapshot>, now: Long, screen: XScreen = ScreenDetector.detect(nodes, includeExplore = true),
                     popup: PopupType = PopupType.NONE) = flow.read(nodes, screen, popup, 11, now)

    @Test fun recordedExploreHeaderWithHiddenBottomRailIsRecognized() {
        assertEquals("EXPLORE", ScreenDetector.detect(explore, includeExplore = true).name)
    }

    @Test fun closingTheVerifiedDrawerStartsTheQueryInTheAlreadyOpenExplorePage() {
        assertEquals(Step.CloseAccountDrawer, read(drawer, 200, XScreen.ACCOUNT_DRAWER))
        assertEquals(Step.Wait, read(explore, 700))
        assertEquals(Step.Search(2, Action.ENTRY), read(explore, 1100))
        flow.searchActionResult(Action.ENTRY, true, 1100)
        val field = node("", 190, 124, 660, 98, "search_src_text", "EditText").copy(editable = true)
        assertEquals(Step.Search(1, Action.WRITE), read(listOf(root, field), 3000, XScreen.UNKNOWN))
        assertEquals("from:sabriamcaparodi since_id:2129317303661539667 max_id:2129317303661539668", flow.searchQuery)
    }

    @Test fun tweetMentioningExploreTopicsDoesNotLookLikeAnExploreLandingPage() {
        val feed = listOf(root, node("Gönderi", 20, 120, 240), node("Ara", 50, 610, 120),
            node("Haberler", 20, 1140, 230), node("Spor", 20, 1220, 170), node("Keşfet", 20, 1340, 190))
        assertNotEquals("EXPLORE", ScreenDetector.detect(feed, includeExplore = true).name)
    }

    @Test fun anotherAccountInTheVerifiedDrawerCannotStartALinkSearch() {
        assertTrue(read(drawer.map { if (it.text == "@acting") it.copy(text = "@other") else it },
            400, XScreen.ACCOUNT_DRAWER) is Step.Stop)
        assertNull(flow.searchQuery)
    }

    @Test fun accountTargetIsTheAvatarWithOrWithoutTheVideoPlaying() {
        for (nodes in listOf(explore, explore + node("Profil fotoğrafı", 28, 589, 100, 100))) {
            val header = requireNotNull(ExploreSurface.read(nodes))
            assertEquals(1, header.avatarIndex)
            assertEquals(2, header.searchIndex)
            assertNull(header.avatarX)
            assertEquals(DiscoveryHandoffPolicy.Action.DONE,
                DiscoveryHandoffPolicy.action(ScreenDetector.detect(nodes, includeExplore = true), false, false, true))
        }
    }

    @Test fun hiddenCanvasAvatarUsesTheOppositeSettingsButtonAtTheSameHeight() {
        val nodes = explore.filterIndexed { index, _ -> index != 1 }
        val header = requireNotNull(ExploreSurface.read(nodes))
        assertNull(header.avatarIndex)
        assertTrue(requireNotNull(header.avatarX) in 42f..134f)
        assertTrue(header.toolbarY in 132f..224f)
        val noGear = nodes.filterNot { it.text == "Ayarlar" }
        assertNull(ExploreSurface.read(noGear)?.avatarX)
    }

    @Test fun englishTopicsAndAnUnlabelledSearchBoxIdentifyTheSameLandingPage() {
        val words = mapOf("Ara" to "", "Ayarlar" to "Explore settings", "Keşfet" to "For you",
            "Gündemdekiler" to "Trending, tab", "Haberler" to "News", "Spor" to "Sports")
        val nodes = explore.map { it.copy(text = words[it.text] ?: it.text) }
        assertEquals("EXPLORE", ScreenDetector.detect(nodes, includeExplore = true).name)
        assertEquals(2, ExploreSurface.read(nodes)?.searchIndex)
    }

    @Test fun hiddenTopicsAndVerticallyStackedFeedItemsCannotAuthorizeAToolbarTap() {
        val hidden = explore.mapIndexed { i, n -> if (i in 4..7) n.copy(visible = false) else n }
        assertNull(ExploreSurface.read(hidden))
        assertNull(ExploreSurface.read(hidden + listOf(node("Gündemdekiler", 0, 300, 400),
            node("Haberler", 0, 380, 400))))
    }

    @Test fun searchEditorBackButtonAndOpenDialogTakePrecedence() {
        val back = explore.toMutableList().apply { this[1] = this[1].copy(contentDescription = "Geri") }
        assertNull(ExploreSurface.read(back))
        val editor = node("", 191, 122, 650, 102, "search_src_text", "EditText").copy(editable = true)
        assertNull(ExploreSurface.read(explore + editor))
        val dialog = explore + node("", 40, 350, 980, 500, "android:id/parentPanel")
        assertEquals(XScreen.DIALOG, ScreenDetector.detect(dialog, includeExplore = true))
    }

    @Test fun serviceDispatchesExactlyOneClickToTheExploreAvatar() {
        val service = Robolectric.buildService(AtmacaAccessibilityService::class.java).get()
        val taps = mutableListOf<Int>()
        val live = explore.mapIndexed { index, n ->
            AccessibilityNodeInfo.obtain().apply {
                packageName = "com.twitter.android"
                text = n.text
                className = n.className
                isVisibleToUser = true
                isEnabled = true
                isClickable = n.clickable
                setBoundsInScreen(n.bounds)
                shadowOf(this).setOnPerformActionListener { action, _ ->
                    if (action == AccessibilityNodeInfo.ACTION_CLICK) taps.add(index) else false
                }
            }
        }
        live.drop(1).forEach { shadowOf(live.first()).addChild(it) }
        assertTrue(XNavigator.clickExploreAccountMenu(service, live.first()))
        assertEquals(listOf(1), taps)
        live.first().packageName = "com.atmacanext.v258"
        assertFalse(XNavigator.clickExploreAccountMenu(service, live.first()))
        assertEquals(listOf(1), taps)
    }

    @Test fun exploreDrawerCanRetryEarlierWithoutAcceptingATransientFrame() {
        val gate = AccountNavigationGate()
        gate.issued(XScreen.EXPLORE, 1_000L, XScreen.ACCOUNT_DRAWER)
        assertTrue(gate.wait(XScreen.UNKNOWN, 2_500L, expectedTimeoutMs = 1_800L))
        assertFalse(gate.wait(XScreen.EXPLORE, 2_800L, expectedTimeoutMs = 1_800L))
        gate.issued(XScreen.EXPLORE, 3_000L, XScreen.ACCOUNT_DRAWER)
        assertFalse(gate.wait(XScreen.ACCOUNT_DRAWER, 3_300L, expectedTimeoutMs = 1_800L))
    }

    @Test fun existingTasksKeepTheirHomeRailDetection() {
        val withRail = explore + node("Anasayfa", 18, 2112, 92, 82, "navigation_home")
        assertEquals(XScreen.HOME, ScreenDetector.detect(withRail))
        assertEquals(XScreen.EXPLORE, ScreenDetector.detect(withRail, includeExplore = true))
    }
}
