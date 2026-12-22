package com.zig.astronomy.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zig.astronomy.domain.AppLanguage
import com.zig.astronomy.ui.MainUiState
import com.zig.astronomy.ui.MainViewModel
import com.zig.astronomy.ui.theme.*
import com.zig.astronomy.ui.theme.ZigSurface
import com.zig.astronomy.ui.theme.squircleShape

enum class LabFeatureType(
    val titleEn: String,
    val titleFa: String,
    val subtitleEn: String,
    val subtitleFa: String,
    val descriptionEn: String,
    val descriptionFa: String,
    val icon: ImageVector,
    val isAvailable: Boolean
) {
    TIME_DILATION(
        titleEn = "Time Dilation",
        titleFa = "انقباض زمان و نسبیت",
        subtitleEn = "Relativistic Journey Calculator",
        subtitleFa = "محاسبه‌گر سفرهای بین‌ستاره‌ای نسبیتی",
        descriptionEn = "Simulate relativistic time dilation, proper time, Lorentz factor, and length contraction for interstellar voyages.",
        descriptionFa = "محاسبه و شبیه‌سازی انقباض زمان آینشتاین، زمان اختصاصی، عامل لورنتس و انقباض طول در سفرهای بین‌ستاره‌ای.",
        icon = Icons.Default.HourglassTop,
        isAvailable = true
    ),
    GRAVITY_SANDBOX(
        // The card's title is the feature's name and nothing else: no subtitle folded into it, no
        // product prefix. The N-body framing already lives in subtitleEn/subtitleFa below, which is
        // where a description belongs.
        titleEn = "Gravity Sandbox",
        titleFa = "میز گرانش",
        subtitleEn = "Newton-Kepler Orbital Simulator",
        subtitleFa = "آزمایشگاه مکانیک سماوی و مدارهای کپلری",
        descriptionEn = "Simulate multi-body gravitational interactions, planetary orbits, binary stars, Lagrange equilibrium points, and black hole slingshots.",
        descriptionFa = "شبیه‌سازی برهم‌کنش‌های گرانشی چندجرمی، مدارهای سیاره‌ای، سامانه‌های دوستاره‌ای، نقاط لاگرانژی و قلاب گرانشی سیاهچاله.",
        icon = Icons.Default.Public,
        isAvailable = true
    ),
    ZIG_BLACKHOLE(
        titleEn = "ZIG's Blackhole",
        titleFa = "سیاه‌چاله زیگ",
        subtitleEn = "Kerr–Schild Null-Geodesic Simulator",
        subtitleFa = "شبیه‌ساز ژئودزیکی کر–شیلد",
        descriptionEn = "Interactive WebGL2 Kerr–Schild black hole, TON 618 quasar, and binary black-hole merger simulator with free-fall horizon plunge, EHT 230 GHz filter, and relativistic accretion physics.",
        descriptionFa = "شبیه‌ساز تعاملی WebGL2 سیاه‌چاله کر–شیلد، اختروش TON 618 و ادغام سیاه‌چاله‌های دوتایی به همراه سقوط آزاد به درون افق رویداد، فیلتر EHT و فیزیک قرص نسبیتی.",
        icon = Icons.Default.Adjust,
        isAvailable = true
    )
}

@Composable
fun LabScreen(
    uiState: MainUiState,
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val isFa = uiState.language == AppLanguage.PERSIAN
    var selectedFeature by rememberSaveable { mutableStateOf<LabFeatureType?>(null) }

    if (selectedFeature == LabFeatureType.TIME_DILATION) {
        TimeDilationCalculatorScreen(
            uiState = uiState,
            onBackToLab = { selectedFeature = null },
            modifier = modifier
        )
    } else if (selectedFeature == LabFeatureType.GRAVITY_SANDBOX) {
        com.zig.gravity.ui.GravitySandboxRoot(
            onBack = { selectedFeature = null },
            modifier = modifier,
            startInPersian = isFa,
            startInDarkTheme = uiState.themeMode != com.zig.astronomy.domain.ThemeMode.LIGHT
        )
    } else if (selectedFeature == LabFeatureType.ZIG_BLACKHOLE) {
        com.zig.antar.ui.AntarRoot(
            onBack = { selectedFeature = null },
            language = uiState.language,
            uiStyle = uiState.uiStyle,
            themeMode = uiState.themeMode,
            modifier = modifier
        )
    } else {
        LazyColumn(
            // The screen owns the status-bar inset now that the app has no shared top band (Part 6,
            // item 8): the list starts below the clock, and keeps doing so on every device.
            modifier = modifier
                .fillMaxSize()
                .statusBarsAndCutoutPadding()
                .testTag("lab_screen"),
            contentPadding = PaddingValues(horizontal = ZigSpacing.lg, vertical = ZigSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(ZigSpacing.lg)
        ) {
            // The screen's title, and nothing else: no banner card introducing a list of tools that
            // already name and describe themselves. It is plain text on the screen's own surface, in the
            // theme's own ink, so it reads in every theme and over every backdrop instead of sitting in a
            // panel that exists only to repeat the word "Lab" above a list of Lab tools.
            item {
                Text(
                    text = if (isFa) "آزمایشگاه اخترفیزیک" else "Astrophysics Lab",
                    style = ZigTypographyTokens.sectionHeading,
                    color = ZigTheme.colors.textPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ZigSpacing.xs, vertical = ZigSpacing.xs)
                        .testTag("lab_title")
                )
            }

            // Section Title
            item {
                ZigSectionHeader(
                    title = if (isFa) "ابزارهای علمی در دسترس" else "Available Scientific Tools",
                    subtitle = if (isFa) "شبیه‌سازها و ماشین‌حساب‌های اخترفیزیک" else "Astrophysics calculators & simulators"
                )
            }

            // Feature List Cards
            items(LabFeatureType.entries) { feature ->
                LabFeatureCard(
                    feature = feature,
                    isFa = isFa,
                    onClick = {
                        if (feature.isAvailable) {
                            selectedFeature = feature
                        }
                    }
                )
            }

            // Bottom spacing for floating navigation bar
            item {
                Spacer(modifier = Modifier.height(112.dp))
            }
        }
    }
}

@Composable
private fun LabFeatureCard(
    feature: LabFeatureType,
    isFa: Boolean,
    onClick: () -> Unit
) {
    ZigSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(squircleShape(ZigCornerRadius.xl))
            .clickable(enabled = feature.isAvailable, onClick = onClick)
            .testTag("lab_feature_card_${feature.name.lowercase()}"),
        shape = squircleShape(ZigCornerRadius.xl),
        color = if (feature.isAvailable) ZigTheme.colors.surfaceElevated else ZigTheme.colors.surfaceGrouped,
        border = BorderStroke(
            width = 1.dp,
            color = if (feature.isAvailable) ZigTheme.colors.border else ZigTheme.colors.border.copy(alpha = 0.5f)
        ),
        elevation = ZigElevation.none,
    ) {
        Row(
            modifier = Modifier.padding(ZigSpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ZigSpacing.md)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (feature.isAvailable) ZigTheme.colors.accentZig.copy(alpha = 0.12f)
                        else ZigTheme.colors.surfaceGrouped
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = feature.icon,
                    contentDescription = null,
                    tint = if (feature.isAvailable) ZigTheme.colors.accentZig else ZigTheme.colors.textSecondary.copy(alpha = 0.5f),
                    modifier = Modifier.size(ZigIconSize.md)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(ZigSpacing.sm)
                ) {
                    Text(
                        text = if (isFa) feature.titleFa else feature.titleEn,
                        style = ZigTypographyTokens.sectionHeading.copy(fontSize = 17.sp),
                        color = if (feature.isAvailable) ZigTheme.colors.textPrimary else ZigTheme.colors.textSecondary
                    )

                    if (!feature.isAvailable) {
                        ZigBadge(
                            text = if (isFa) "به زودی" else "Coming Soon",
                            backgroundColor = ZigTheme.colors.surfaceGrouped,
                            textColor = ZigTheme.colors.textSecondary,
                            borderColor = ZigTheme.colors.border
                        )
                    }
                }

                Text(
                    text = if (isFa) feature.subtitleFa else feature.subtitleEn,
                    style = ZigTypographyTokens.caption.copy(fontWeight = FontWeight.SemiBold),
                    color = if (feature.isAvailable) ZigTheme.colors.accentZig else ZigTheme.colors.textSecondary
                )

                Text(
                    text = if (isFa) feature.descriptionFa else feature.descriptionEn,
                    style = ZigTypographyTokens.bodySecondary,
                    color = ZigTheme.colors.textSecondary,
                    maxLines = 2
                )
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Open",
                tint = if (feature.isAvailable) ZigTheme.colors.accentZig else ZigTheme.colors.textSecondary.copy(alpha = 0.3f),
                modifier = Modifier.size(ZigIconSize.md)
            )
        }
    }
}
