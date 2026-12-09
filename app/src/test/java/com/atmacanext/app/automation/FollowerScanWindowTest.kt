package com.atmacanext.app.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FollowerScanWindowTest {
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
