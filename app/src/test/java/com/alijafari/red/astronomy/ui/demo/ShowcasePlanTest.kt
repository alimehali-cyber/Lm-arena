package com.alijafari.red.astronomy.ui.demo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShowcasePlanTest {
    @Test fun featuresAreIndependentAndLimitedToThreeSeconds() {
        assertEquals(3_000L, ShowcasePlan.FEATURE_DURATION_MS)
        assertEquals(listOf(ShowcaseScene.HOME, ShowcaseScene.GRAVITY, ShowcaseScene.SATELLITES,
            ShowcaseScene.TIME, ShowcaseScene.BLACK_HOLE), ShowcasePlan.features)
        assertEquals(ShowcasePlan.features.size, ShowcasePlan.features.distinct().size)
        assertTrue(ShowcaseScene.IDLE !in ShowcasePlan.features)
    }

    @Test fun onlyOneFeatureCanRunAndStopResetsLoading() {
        Showcase.stop()
        Showcase.start(ShowcaseScene.HOME)
        Showcase.start(ShowcaseScene.GRAVITY)
        assertEquals(ShowcaseScene.HOME, Showcase.scene)
        Showcase.blackHoleReady = true
        Showcase.ready = true
        Showcase.playing = true
        Showcase.stop()
        assertEquals(ShowcaseScene.IDLE, Showcase.scene)
        assertTrue(!Showcase.blackHoleReady)
        assertTrue(!Showcase.ready && !Showcase.playing)
        Showcase.start(ShowcaseScene.IDLE)
        assertEquals(ShowcaseScene.IDLE, Showcase.scene)
    }
}
