package com.zig.astronomy.ui.screens

import androidx.compose.runtime.Composable
import com.zig.astronomy.ui.MainUiState
import com.zig.astronomy.ui.MainViewModel
import com.zig.astronomy.ui.satellites.SatSkin
import com.zig.astronomy.ui.satellites.SatellitesStage

@Composable
fun ISSScreen(uiState: MainUiState, viewModel: MainViewModel) {
    SatellitesStage(uiState = uiState, viewModel = viewModel, skin = SatSkin.DEFAULT)
}
