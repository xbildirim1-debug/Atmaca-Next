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
    @Test fun confirmedTransfersAreRemovedAndDoNotReturnThroughScansOrImports() {
        val context = RuntimeEnvironment.getApplication()
        SharedFollowPool.merge(context, listOf("@old_member\n@new_member\n@pending".reader()))
        // Model a pre-upgrade pool: the legacy list stored confirmations separately.
        context.getSharedPreferences("shared_follow_pool_v1", 0).edit()
            .remove("confirmed_transfers_migrated").commit()
        context.getSharedPreferences("x_list_transfer", 0).edit()
            .putStringSet("123", setOf("@Old_Member")).commit()
        assertEquals(listOf("new_member", "pending"), SharedFollowPool.read(context).map { it.handle })
        SharedFollowPool.recordTransfer(context, "@New_Member")
        SharedFollowPool.recordTransfer(context, "@New_Member")
        assertEquals(setOf("old_member", "new_member"), SharedFollowPool.transferred(context))
        assertEquals(FollowPoolImport(0, 2, 0), SharedFollowPool.merge(context,
            listOf("@old_member\n@new_member".reader())))
        assertEquals(1, SharedFollowPool.recordScan(context, "owner", listOf("old_member"), listOf("old_member", "fresh")))
        assertEquals(listOf("pending", "fresh"), SharedFollowPool.read(context).map { it.handle })
    }
    @Test fun oldPickerOnlyTransfersCanBeReimportedButAreExcludedFromVerifiedDownloads() {
        val context = RuntimeEnvironment.getApplication()
        SharedFollowPool.recordTransfer(context, "@old")
        assertEquals(emptySet<String>(), SharedFollowPool.verifiedTransfers(context))
        assertEquals(FollowPoolImport(1, 0, 0), SharedFollowPool.merge(context,
            listOf("@old".reader()), recheckOldTransfers = true))
        SharedFollowPool.recordVerifiedTransfer(context, "@old")
        assertEquals(setOf("old"), SharedFollowPool.verifiedTransfers(context))
        assertEquals(emptyList<FollowCandidate>(), SharedFollowPool.read(context))
        assertEquals(FollowPoolImport(0, 1, 0), SharedFollowPool.merge(context,
            listOf("@old".reader()), recheckOldTransfers = true))
    }

    @Test fun importsExternalColumnsAndProfileLinksInFileOrder() {
        val context = RuntimeEnvironment.getApplication()
        val files = listOf(
            """Display name,Username
                |"Kişi, örnek",@Zebra
                |Başka,https://x.com/alpha?s=20
                |Tekrar,@ALPHA""".trimMargin(),
            "name;screen_name\nBir;@middle",
            "name\tprofile_url\nİki\thttps://twitter.com/last",
        )
        assertEquals(FollowPoolImport(4, 1, 0), SharedFollowPool.merge(context, files.map { it.reader() }))
        assertEquals(listOf("zebra", "alpha", "middle", "last"), SharedFollowPool.read(context).map { it.handle })
    }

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
