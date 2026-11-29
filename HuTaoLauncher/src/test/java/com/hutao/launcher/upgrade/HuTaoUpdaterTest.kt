package com.hutao.launcher.upgrade

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HuTaoUpdaterTest {

    @Test
    fun computeComparableVersionCode_parsesCiBuildTag() {
        assertEquals(200091, HuTaoGitHubUpdater.computeComparableVersionCode("v2.9-b1"))
        assertEquals(200142, HuTaoGitHubUpdater.computeComparableVersionCode("v2.9-b52"))
        assertTrue(
            HuTaoGitHubUpdater.computeComparableVersionCode("v2.9-b10") >
                HuTaoGitHubUpdater.computeComparableVersionCode("v2.9-b9")
        )
    }

    @Test
    fun computeComparableVersionCode_parsesSemverTag() {
        assertEquals(200090, HuTaoGitHubUpdater.computeComparableVersionCode("v2.9"))
        assertEquals(200091, HuTaoGitHubUpdater.computeComparableVersionCode("v2.9.1"))
        assertEquals(200100, HuTaoGitHubUpdater.computeComparableVersionCode("2.10.0"))
    }
}
