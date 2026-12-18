package com.alijafari.red.astronomy.ui.demo

/** One screen, one demo: each scene is the feature of the screen its play button lives on. */
enum class ShowcaseScene { IDLE, HOME, GRAVITY, SATELLITES, TIME, BLACK_HOLE }

/**
 * The per-screen demo budget.
 *
 * Every play window is at most three seconds ([MAX_PLAY_MS]) and runs at the display's frame
 * rate; a demo whose content still has to load first — the black hole's WebGL renderer — gets
 * [LOAD_TIMEOUT_MS] to become ready before the window is abandoned and the button returns.
 */
object ShowcasePlan {
    const val MAX_PLAY_MS = 3_000L
    const val LOAD_TIMEOUT_MS = 15_000L

    fun playDurationMs(scene: ShowcaseScene): Long = when (scene) {
        ShowcaseScene.IDLE -> 0L
        ShowcaseScene.HOME,
        ShowcaseScene.GRAVITY,
        ShowcaseScene.SATELLITES,
        ShowcaseScene.TIME,
        ShowcaseScene.BLACK_HOLE -> MAX_PLAY_MS
    }
}
