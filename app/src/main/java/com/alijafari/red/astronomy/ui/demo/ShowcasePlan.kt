package com.alijafari.red.astronomy.ui.demo

enum class ShowcaseScene { IDLE, HOME, BLACK_HOLE, GRAVITY, SATELLITES, AR, TIME, END }

/** Each feature is played independently; loading time is outside the playback budget. */
object ShowcasePlan {
    const val FEATURE_DURATION_MS = 3_000L
    val features = listOf(
        ShowcaseScene.HOME, ShowcaseScene.GRAVITY, ShowcaseScene.SATELLITES,
        ShowcaseScene.TIME, ShowcaseScene.BLACK_HOLE
    )
}
