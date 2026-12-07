package com.atmacanext.app.data.settings

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE, application = Application::class)
class SharedFollowPoolTest {
    @Test fun importsNormalizeDuplicatesAndPreserveAccountHistory() {
        val context = RuntimeEnvironment.getApplication()
        val files = listOf("username\n@Ornek\n", "\uFEFFusername\n ORNEK \ninvalid name\n@diger\n")
        assertEquals(FollowPoolImport(2, 1, 1), SharedFollowPool.merge(context, files.map { it.reader() }))
        SharedFollowPool.mark(context, "ornek", "@Bir", returned = false)
        SharedFollowPool.mark(context, "ornek", "@Iki", returned = true)
        val saved = SharedFollowPool.read(context)
        assertEquals(FollowPoolImport(0, 2, 0), SharedFollowPool.merge(context, listOf(SharedFollowPool.csv(saved).reader())))
        assertEquals(saved, SharedFollowPool.read(context))
        assertEquals(FollowCandidate("ornek", setOf("bir"), setOf("iki")), saved.first())
    }
}
