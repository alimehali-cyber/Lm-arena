package com.alijafari.red.astronomy.ui.demo

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.alijafari.red.astronomy.ui.theme.solidSurface

/**
 * Ephemeral presentation state, deliberately never persisted in user settings.
 *
 * A demo starts on [start] with its button already hidden ([active]), spends [loading] while the
 * screen loads its content, then plays for [ShowcasePlan.playDurationMs] before the host driver
 * calls [stop] and the button returns.
 */
object Showcase {
    var scene by mutableStateOf(ShowcaseScene.IDLE)
    /** True from the tap until the scene reports loaded; screens hold their animation until it clears. */
    var loading by mutableStateOf(false)
    /** BLACK_HOLE only: its renderer finished compiling and the play window may open. */
    var blackHoleReady by mutableStateOf(false)
    /**
     * Bumped on every successful [start] so the host driver relaunches for each demo even when
     * two demos start back to back and no recomposition ever observed the IDLE moment between.
     */
    var runId by mutableIntStateOf(0)
    val active get() = scene != ShowcaseScene.IDLE

    fun start(scene: ShowcaseScene) {
        if (active || scene == ShowcaseScene.IDLE) return
        blackHoleReady = false
        loading = true
        runId++
        this.scene = scene
    }

    /** The load finished; the play window may begin. */
    fun markReady() {
        loading = false
    }

    fun stop() {
        scene = ShowcaseScene.IDLE
        loading = false
        blackHoleReady = false
    }
}

/** The Home screen's play button: it demos the sky canvas's fake time travel. */
@Composable
fun ShowcaseButton() {
    if (!Showcase.active) {
        Box(
            modifier = Modifier.size(38.dp)
                .solidSurface(shape = CircleShape, color = Color.Black.copy(alpha = 0.38f),
                    border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.32f)))
                .clickable { Showcase.start(ShowcaseScene.HOME) }.testTag("home_showcase_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = "نمایش زیگ", tint = Color.White,
                modifier = Modifier.size(19.dp))
        }
    }
}
