package com.alijafari.red.astronomy.ui.demo

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.alijafari.red.astronomy.ui.theme.solidSurface

/** Ephemeral presentation state, deliberately never persisted in user settings. */
object Showcase {
    var scene by mutableStateOf(ShowcaseScene.IDLE)
    var blackHoleReady by mutableStateOf(false)
    var ready by mutableStateOf(false)
    var playing by mutableStateOf(false)
    val active get() = scene != ShowcaseScene.IDLE
    fun start(target: ShowcaseScene = ShowcaseScene.HOME) {
        if (!active && target in ShowcasePlan.features) { scene = target }
    }
    fun stop() { scene = ShowcaseScene.IDLE; blackHoleReady = false; ready = false; playing = false }
}

@Composable
fun ShowcaseButton(
    target: ShowcaseScene = ShowcaseScene.HOME,
    modifier: Modifier = Modifier,
    isPersian: Boolean = false,
    onStart: () -> Unit = {}
) {
    if (Showcase.scene == target && !Showcase.playing) {
        Box(modifier = modifier.size(38.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp)
        }
    } else if (!Showcase.active) {
        Box(
            modifier = modifier.size(38.dp)
                .solidSurface(shape = CircleShape, color = Color.Black.copy(alpha = 0.38f),
                    border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.32f)))
                .clickable { onStart(); Showcase.start(target) }.testTag(if (target == ShowcaseScene.HOME) "home_showcase_button" else "showcase_button_${target.name.lowercase()}"),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = if (isPersian) "نمایش کوتاه" else "Play feature demo", tint = Color.White,
                modifier = Modifier.size(19.dp))
        }
    }
}
