package com.zig.astronomy.ui.aether

import androidx.compose.runtime.Composable
import com.zig.astronomy.ui.MainUiState
import com.zig.astronomy.ui.MainViewModel
import com.zig.astronomy.ui.satellites.SatSkin
import com.zig.astronomy.ui.satellites.SatellitesStage

@Composable
fun AetherSatellitesScreen(uiState: MainUiState, viewModel: MainViewModel) {
    SatellitesStage(uiState = uiState, viewModel = viewModel, skin = SatSkin.AETHER)
}
