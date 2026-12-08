package com.atmacanext.app.automation

import android.graphics.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE, application = android.app.Application::class)
class ProfileAvatarEvidenceTest {
    private fun node(label: String?, resource: String?, type: String, left: Int, top: Int, size: Int) =
        NodeSnapshot(label, null, resource, type, false, true, Rect().apply {
            this.left = left
            this.top = top
            right = left + size
            bottom = top + size
        }, visible = true)

    @Test fun profilePhotoUsesImageBoundsAndRejectsLargerUnrelatedSquare() {
        val photo = node(null, "com.twitter.android:id/profile_image", "android.widget.ImageView", 42, 280, 120)
        val unrelated = node(null, null, "android.view.View", 230, 310, 175)
        val followers = node("120 takipçi", null, "android.widget.TextView", 95, 520, 45)

        assertEquals(photo.bounds, ProfileAvatarEvidence.bounds(listOf(unrelated, followers, photo), 1080, 80, 200))
        assertNull(ProfileAvatarEvidence.bounds(listOf(unrelated, followers), 1080, 80, 200))
    }
}
