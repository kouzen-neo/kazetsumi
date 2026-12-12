package com.kazetsumi.app.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {
    @Test
    fun comparesSemanticVersionsCleanly() {
        assertTrue(AppUpdater.isNewer("0.2.0", "0.1.0"))
        assertTrue(AppUpdater.isNewer("v0.2.1", "0.2.0"))
        assertTrue(AppUpdater.isNewer("1.0.0", "0.9.9"))
        assertFalse(AppUpdater.isNewer("0.2.0", "0.2.0"))
        assertFalse(AppUpdater.isNewer("0.2.0", "0.2.0-dev"))
        assertFalse(AppUpdater.isNewer("0.1.9", "0.2.0"))
    }
}
