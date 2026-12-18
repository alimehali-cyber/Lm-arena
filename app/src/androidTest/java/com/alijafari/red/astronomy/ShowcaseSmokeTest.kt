package com.alijafari.red.astronomy

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alijafari.red.astronomy.domain.AppLanguage
import com.alijafari.red.astronomy.domain.TimeMachineMode
import com.alijafari.red.astronomy.ui.MainViewModel
import com.alijafari.red.astronomy.ui.demo.Showcase
import com.alijafari.red.astronomy.ui.demo.ShowcaseScene
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Real-activity regression test: every screen's play button starts a bounded demo that loads,
 * plays, and hands the user's state back untouched.
 */
@RunWith(AndroidJUnit4::class)
class ShowcaseSmokeTest {
    private fun onMain(block: () -> Unit) {
        val latch = CountDownLatch(1)
        val error = AtomicReference<Throwable?>()
        Handler(Looper.getMainLooper()).post {
            try { block() } catch (t: Throwable) { error.set(t) } finally { latch.countDown() }
        }
        assertTrue("Main thread did not respond", latch.await(20, TimeUnit.SECONDS))
        error.get()?.let { throw it }
    }

    @Test fun eachScreenDemoRunsAndRestoresUserState() {
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        val vmRef = AtomicReference<MainViewModel>()
        scenario.onActivity { vmRef.set(ViewModelProvider(it)[MainViewModel::class.java]) }
        // Let launch/splash finish before the buttons are pressed.
        SystemClock.sleep(12_000)
        val vm = vmRef.get()
        onMain {
            vm.setLanguage(AppLanguage.ENGLISH)
            vm.selectTab(4)
            vm.returnToLiveTime()
        }
        val demos = listOf(
            ShowcaseScene.HOME,
            ShowcaseScene.SATELLITES,
            ShowcaseScene.TIME,
            ShowcaseScene.GRAVITY,
            // No renderer is mounted on this tab, so this one exercises the bounded load timeout.
            ShowcaseScene.BLACK_HOLE
        )
        for (scene in demos) {
            onMain { Showcase.start(scene) }
            val deadline = SystemClock.elapsedRealtime() + 30_000
            var started = false
            var finished = false
            while (SystemClock.elapsedRealtime() < deadline && !finished) {
                onMain {
                    if (Showcase.scene == scene) started = true
                    else if (started && Showcase.scene == ShowcaseScene.IDLE) finished = true
                }
                SystemClock.sleep(100)
            }
            assertTrue("$scene demo never started", started)
            assertTrue("$scene demo never finished", finished)
            // Let a frame land with IDLE visible before the next demo starts, so every screen's
            // own effects and the driver both observe the handover cleanly.
            SystemClock.sleep(150)
        }
        onMain {
            assertEquals(AppLanguage.ENGLISH, vm.uiState.value.language)
            assertEquals(4, vm.uiState.value.selectedTab)
            assertEquals(TimeMachineMode.LIVE, vm.uiState.value.timeMachineState.mode)
        }
        // The animated renderers may never leave the main looper idle, so do not use
        // ActivityScenario.close(), which waits for idle indefinitely on some emulators.
        onMain {
            androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED)
                .firstOrNull { it is MainActivity }?.finish()
        }
    }
}
