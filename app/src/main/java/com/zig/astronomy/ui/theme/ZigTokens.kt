package com.zig.astronomy.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * ZIG Design System - Central Design Tokens
 * Follows modern Apple-inspired design principles (restraint, strong hierarchy,
 * concentric geometry, adaptive surfaces, content-first layout) without copying iOS.
 */

// Spacing Scale (Standard 4dp/8dp base grid)
object ZigSpacing {
    val none: Dp = 0.dp
    val xxs: Dp = 2.dp
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 20.dp
    val xxl: Dp = 24.dp
    val xxxl: Dp = 32.dp
    val quad: Dp = 40.dp
    val section: Dp = 48.dp
}

// Concentric Corner Radii Scale
// A squircle corner reaches [Squircle.EXTENT] x its radius along each edge, so a 40 dp radius removes
// 64 dp of straight edge per side. The tokens below are radii, not reaches — that keeps the scale
// readable and lets the reach rule change in one place.
object ZigCornerRadius {
    val none: Dp = 0.dp
    val xs: Dp = 4.dp       // Small badges, tags
    val sm: Dp = 6.dp       // Inner items, nested chips, small controls
    val md: Dp = 8.dp       // Standard buttons, text inputs, nested section blocks
    /**
     * The one radius every card and window in the app wears — the Home moon card set the standard.
     * [lg], [xl] and [xxl] are aliases of it so the three historical "container" steps of the scale
     * cannot drift apart again: a card is a card, whichever token the call site happens to use.
     * Small controls above keep their own radii, so the concentric hierarchy still reads.
     *
     * The visual size of this token is not 40 dp: with [Squircle.EXTENT] the corner box is
     * `40 x 1.6 = 64 dp`, which is what the eye measures. That is deliberate and is why the tokens
     * are smaller than the corner they draw — a design that specifies `40` as the *reach* has to
     * write `25` here, and two numbers for one corner is how a system drifts.
     */
    val window: Dp = 40.dp      // Cards, sheets, windows — 64 dp of corner box
    val lg: Dp = window     // Primary cards, list grouped containers
    val xl: Dp = window     // Hero cards, sheet dialogs
    val xxl: Dp = window    // Floating bars, modals
    val pill: Dp = 999.dp   // Capsule / pill buttons
    val full: Dp = 999.dp   // Fully rounded
}

// Restrained Elevation / Depth Scale
object ZigElevation {
    val none: Dp = 0.dp
    val subtle: Dp = 1.dp
    val card: Dp = 2.dp
    val popover: Dp = 4.dp
    val modal: Dp = 8.dp
    val floatingNav: Dp = 6.dp
    val floating: Dp = 6.dp
}

// Standard Icon Sizes
object ZigIconSize {
    val xs: Dp = 14.dp
    val sm: Dp = 18.dp
    val md: Dp = 22.dp
    val lg: Dp = 28.dp
    val xl: Dp = 36.dp
}

// Standard Control Heights (Respects min 44dp/48dp touch targets)
object ZigControlHeight {
    val compact: Dp = 32.dp
    val standard: Dp = 40.dp
    val regular: Dp = 44.dp     // Minimum interactive touch target
    val prominent: Dp = 48.dp
    val large: Dp = 56.dp
}

/**
 * Adaptive Color Tokens for ZIG Design System
 */
data class ZigColorTokens(
    val isDark: Boolean,
    // Backgrounds
    val background: Color,
    val backgroundSecondary: Color,
    val backgroundTertiary: Color,
    // Surfaces
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceGrouped: Color,
    val surfaceVariant: Color,
    // Text Hierarchy
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val textQuaternary: Color,
    // Borders & Hairlines
    val border: Color,
    val separator: Color,
    val separatorOpaque: Color,
    // Signature ZIG Brand Accent
    val accentZig: Color,
    val accentZigSubtle: Color,
    // Secondary & Tertiary Celestial Accents
    val accentGold: Color,
    val accentBlue: Color,
    val accentPurple: Color,
    // Semantic Status Colors
    val statusSuccess: Color,
    val statusSuccessContainer: Color,
    val statusWarning: Color,
    val statusWarningContainer: Color,
    val statusError: Color,
    val statusErrorContainer: Color,
    val statusInfo: Color,
    val statusInfoContainer: Color,
    // Navigation & Overlay
    val navSurface: Color,
    val navBorder: Color
)

// Default Dark Palette (Obsidian / Deep Slate)
val ZigDarkColorTokens = ZigColorTokens(
    isDark = true,
    background = Color(0xFF000000),          // iOS 27 system background primary (dark)
    backgroundSecondary = Color(0xFF1C1C1E),  // iOS 27 system background secondary (dark)
    backgroundTertiary = Color(0xFF2C2C2E),   // iOS 27 system background tertiary (dark)
    surface = Color(0xFF1C1C1E),
    surfaceElevated = Color(0xFF2C2C2E),
    surfaceGrouped = Color(0xFF1C1C1E),
    surfaceVariant = Color(0xFF3A3A3C),
    textPrimary = Color(0xFFFFFFFF),         // iOS 27 label primary (dark)
    textSecondary = Color(0xB3EBEBF5),       // iOS 27 label secondary (dark, 70%)
    textTertiary = Color(0x4DEBEBF5),        // iOS 27 label tertiary (dark, 30%)
    textQuaternary = Color(0x28EBEBF5),      // iOS 27 label quaternary (dark, 16%)
    border = Color(0x2BFFFFFF),             // iOS 27 separator non-opaque (dark, 17%)
    separator = Color(0x2BFFFFFF),          // 17% hairline separator (dark)
    separatorOpaque = Color(0xFF38383A),     // iOS 27 opaque separator (dark)
    accentZig = Color(0xFFE53935),          // Refined ZIG vermilion crimson
    accentZigSubtle = Color(0x28E53935),
    accentGold = Color(0xFFD4AF37),
    accentBlue = Color(0xFF38BDF8),
    accentPurple = Color(0xFFA855F7),
    statusSuccess = Color(0xFF34C759),      // System Green
    statusSuccessContainer = Color(0x2634C759),
    statusWarning = Color(0xFFFF9F0A),      // System Amber
    statusWarningContainer = Color(0x26FF9F0A),
    statusError = Color(0xFFFF453A),        // System Red
    statusErrorContainer = Color(0x26FF453A),
    statusInfo = Color(0xFF0A84FF),         // System Blue
    statusInfoContainer = Color(0x260A84FF),
    navSurface = Color(0xF012131C),
    navBorder = Color(0x26FFFFFF)
)

// Default Light Palette (Pure Light & Warm Ivory)
val ZigLightColorTokens = ZigColorTokens(
    isDark = false,
    background = Color(0xFFFFFFFF),          // iOS 27 system background primary (light)
    backgroundSecondary = Color(0xFFF2F2F7),  // iOS 27 system background secondary (light)
    backgroundTertiary = Color(0xFFFFFFFF),   // iOS 27 system background tertiary (light)
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF2F2F7),
    surfaceGrouped = Color(0xFFF2F2F7),
    surfaceVariant = Color(0xFFF2F2F7),
    textPrimary = Color(0xFF000000),         // iOS 27 label primary (light)
    textSecondary = Color(0x993C3C43),       // iOS 27 label secondary (light, 60%)
    textTertiary = Color(0x4D3C3C43),        // iOS 27 label tertiary (light, 30%)
    textQuaternary = Color(0x2E3C3C43),      // iOS 27 label quaternary (light, 18%)
    border = Color(0x1F000000),             // iOS 27 separator non-opaque (light, 12%)
    separator = Color(0x1F000000),          // 12% hairline separator (light)
    separatorOpaque = Color(0xFFC6C6C8),     // iOS 27 opaque separator (light)
    accentZig = Color(0xFFD32F2F),          // High-contrast deep ZIG
    accentZigSubtle = Color(0x1CD32F2F),
    accentGold = Color(0xFFB8860B),
    accentBlue = Color(0xFF0284C7),
    accentPurple = Color(0xFF7C3AED),
    statusSuccess = Color(0xFF2E7D32),
    statusSuccessContainer = Color(0x1A2E7D32),
    statusWarning = Color(0xFFD97706),
    statusWarningContainer = Color(0x1AD97706),
    statusError = Color(0xFFDC2626),
    statusErrorContainer = Color(0x1ADC2626),
    statusInfo = Color(0xFF0284C7),
    statusInfoContainer = Color(0x1A0284C7),
    navSurface = Color(0xF0FFFFFF),
    navBorder = Color(0x1A000000)
)

// Wine ("می") Palette (Wine Red, Merlot & Deep Burgundy)
val ZigWineColorTokens = ZigColorTokens(
    isDark = true,
    background = WineBackground,
    backgroundSecondary = WineSurface,
    backgroundTertiary = WineSurfaceElevated,
    surface = WineSurface,
    surfaceElevated = WineSurfaceElevated,
    surfaceGrouped = WineSurfaceGrouped,
    surfaceVariant = WineSurfaceVariant,
    textPrimary = WineTextPrimary,
    textSecondary = WineTextSecondary,
    textTertiary = Color(0x8FEDD2D9),
    textQuaternary = Color(0x47EDD2D9),
    border = Color(0x42E86480),
    separator = Color(0x2BE86480),
    separatorOpaque = WineOutline,
    accentZig = WineAccentCrimson,
    accentZigSubtle = Color(0x33B82245),
    accentGold = WineCognacGold,
    accentBlue = WineVintageRose,
    accentPurple = WinePlumVelvet,
    statusSuccess = Color(0xFF4ADE80),
    statusSuccessContainer = Color(0x264ADE80),
    statusWarning = WineCognacGold,
    statusWarningContainer = Color(0x26E2A86F),
    statusError = Color(0xFFFF5C77),
    statusErrorContainer = Color(0x26FF5C77),
    statusInfo = WineVintageRose,
    statusInfoContainer = Color(0x26E87A98),
    navSurface = Color(0xF21B070E),
    navBorder = Color(0x40E86480)
)

// Composition Locals
val LocalZigColors = staticCompositionLocalOf { ZigDarkColorTokens }
val LocalZigSpacing = staticCompositionLocalOf { ZigSpacing }
val LocalZigRadius = staticCompositionLocalOf { ZigCornerRadius }
val LocalZigElevation = staticCompositionLocalOf { ZigElevation }

/**
 * Accessor for the ZIG Design System
 */
object ZigTheme {
    val colors: ZigColorTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalZigColors.current

    val spacing: ZigSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalZigSpacing.current

    val radius: ZigCornerRadius
        @Composable
        @ReadOnlyComposable
        get() = LocalZigRadius.current

    val elevation: ZigElevation
        @Composable
        @ReadOnlyComposable
        get() = LocalZigElevation.current
}
