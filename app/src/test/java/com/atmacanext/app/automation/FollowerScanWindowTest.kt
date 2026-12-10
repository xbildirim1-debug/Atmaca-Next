package com.atmacanext.app.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FollowerScanWindowTest {
    @Test fun longScanExposesCandidatesBeforeThePreviousCheckpoint() {
        val scan = FollowerScanWindow(listOf("eda", "ali"))
        for (start in 0..100 step 4) {
            val page = (start..start + 4).map { "user$it" }
            assertEquals(FollowerScanWindow.Result.More, scan.accept(page))
        }
        assertEquals(105, scan.candidatesBeforeCheckpoint().size)
        assertTrue(scan.accept(listOf("unrelated", "eda")) is FollowerScanWindow.Result.Invalid)
        assertEquals(105, scan.candidatesBeforeCheckpoint().size)
        assertEquals(FollowerScanWindow.Result.More, scan.accept(listOf("user104", "eda")))
        assertEquals(105, scan.candidatesBeforeCheckpoint().size)
        assertEquals((0..104).map { "user$it" }, (scan.accept(listOf("eda", "ali"))
            as FollowerScanWindow.Result.Finished).newFollowers)
    }

    @Test fun visibleImportKeepsAnExistingCheckpoint() {
        val page = listOf("mert", "selin", "eda")
        assertEquals(FollowerScanWindow.Result.Finished(listOf("eda", "ali"), page),
            FollowerScanWindow(listOf("eda", "ali"), includeVisible = true).accept(page))
        assertEquals(FollowerScanWindow.Result.Finished(page, page),
            FollowerScanWindow(emptyList(), includeVisible = true).accept(page))
    }

    @Test fun firstScanSavesCheckpointWithoutAddingExistingFollowers() {
        assertEquals(FollowerScanWindow.Result.Finished(listOf("eda", "ali"), emptyList()),
            FollowerScanWindow(emptyList()).accept(listOf("eda", "ali")))
    }

    @Test fun overlappingPagesReturnOnlyPrefixBeforeKnownFollowers() {
        val scan = FollowerScanWindow(listOf("eda", "ali", "deniz"))
        assertEquals(FollowerScanWindow.Result.More, scan.accept(listOf("mert", "selin", "eda")))
        assertEquals(FollowerScanWindow.Result.Finished(listOf("mert", "selin", "eda", "ali"), listOf("mert", "selin")),
            scan.accept(listOf("selin", "eda", "ali")))
    }

    @Test fun aGapOrReorderedCheckpointDoesNotClaimNewFollowers() {
        val scan = FollowerScanWindow(listOf("eda", "ali"))
        scan.accept(listOf("mert", "selin"))
        assertTrue(scan.accept(listOf("eda", "ali")) is FollowerScanWindow.Result.Invalid)
        assertTrue(FollowerScanWindow(listOf("eda", "ali"))
            .accept(listOf("selin", "ali", "eda")) is FollowerScanWindow.Result.Invalid)
    }
}
