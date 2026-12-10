package com.kazetsumi.app.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineUpdaterTest {
    @Test
    fun comparesDottedVersionsNumerically() {
        assertTrue(EngineUpdater.isNewer("1.32.23", "1.32.22"))
        assertTrue(EngineUpdater.isNewer("1.33.0", "1.32.22"))
        assertTrue(EngineUpdater.isNewer("1.32.22.1", "1.32.22"))
        assertFalse(EngineUpdater.isNewer("1.32.22", "1.32.22"))
        assertFalse(EngineUpdater.isNewer("1.9.0", "1.32.22"))
    }
}
