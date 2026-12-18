package com.alijafari.red.astronomy.ui.demo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShowcasePlanTest {
    @Test fun everyScreenDemoPlaysAtMostThreeSeconds() {
        val demoScenes = ShowcaseScene.entries.filter { it != ShowcaseScene.IDLE }
        assertEquals(
            setOf(
                ShowcaseScene.HOME, ShowcaseScene.GRAVITY, ShowcaseScene.SATELLITES,
                ShowcaseScene.TIME, ShowcaseScene.BLACK_HOLE
            ),
            demoScenes.toSet()
        )
        for (scene in demoScenes) {
            val playMs = ShowcasePlan.playDurationMs(scene)
            assertTrue("$scene must play for a moment", playMs > 0L)
            assertTrue("$scene must fit inside three seconds", playMs <= 3_000L)
        }
        assertTrue("three seconds is the hard cap", ShowcasePlan.MAX_PLAY_MS <= 3_000L)
        assertTrue("loading gets a bounded grace period", ShowcasePlan.LOAD_TIMEOUT_MS >= ShowcasePlan.MAX_PLAY_MS)
    }
}
