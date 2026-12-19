package com.alijafari.red.astronomy.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.util.Log
import android.view.Surface
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.alijafari.red.astronomy.R
import com.alijafari.red.astronomy.ar.android.ArAssets
import com.alijafari.red.astronomy.ar.android.ArCameraBinder
import com.alijafari.red.astronomy.ar.android.ArGlyphCache
import com.alijafari.red.astronomy.ar.android.ArSkyGlFrame
import com.alijafari.red.astronomy.ar.android.ArSkyGlView
import com.alijafari.red.astronomy.ar.core.ArCameraIntrinsics
import com.alijafari.red.astronomy.ar.core.ArCameraModel
import com.alijafari.red.astronomy.ar.core.ArConstellation
import com.alijafari.red.astronomy.ar.core.ArObserver
import com.alijafari.red.astronomy.ar.core.ArPlaced
import com.alijafari.red.astronomy.ar.core.ArSkyFrame
import com.alijafari.red.astronomy.ar.core.ArSkyLighting
import com.alijafari.red.astronomy.ar.core.ArSkySceneComputer
import com.alijafari.red.astronomy.ar.core.ArSkySnapshot
import com.alijafari.red.astronomy.ar.core.ArStarCatalog
import com.alijafari.red.astronomy.ar.core.M3
import com.alijafari.red.astronomy.ar.core.V3
import com.alijafari.red.astronomy.astro_engine.*
import com.alijafari.red.astronomy.domain.*
import com.alijafari.red.astronomy.ui.MainUiState
import com.alijafari.red.astronomy.ui.MainViewModel
import com.alijafari.red.astronomy.ui.components.ARSensorCalibrationDialog
import com.alijafari.red.astronomy.ui.components.TimeMachineControlBar
import com.alijafari.red.astronomy.ui.rendering.*
import com.alijafari.red.astronomy.ui.screens.ar.ArDrawnItem
import com.alijafari.red.astronomy.ui.screens.ar.ArOverlayOptions
import com.alijafari.red.astronomy.ui.screens.ar.ArOverlayState
import com.alijafari.red.astronomy.ui.screens.ar.ArSatelliteFamily
import com.alijafari.red.astronomy.ui.screens.ar.ArSatelliteInfo
import com.alijafari.red.astronomy.ui.screens.ar.ArScreenSupport
import com.alijafari.red.astronomy.ui.screens.ar.ArSkyOverlay
import com.alijafari.red.astronomy.ui.screens.ar.SimulatedSkyFallback
import com.alijafari.red.astronomy.ui.theme.*
import com.alijafari.red.astronomy.ui.theme.RedSurface
import com.alijafari.red.astronomy.ui.theme.squircleShape
import java.util.Locale
import kotlin.math.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ArExpandedPanel {
    SEARCH, TIME_MACHINE, FILTERS, SENSORS
}

private fun formatObjectDistance(
    obj: CelestialObject,
    isFa: Boolean,
    calculatedState: CalculatedAstroState? = null
): String = ARDistanceFormatter.formatDistance(obj, isFa, calculatedState)

/**
 * An AR smart pill.
 *
 * It is the shared [ChromeCapsule] — the very same composable the Gravity Sandbox's scene, predict
 * and inspector chips are drawn by — so the two immersive screens cannot drift apart in height,
 * padding, ink or press behaviour. [isActive] means "this panel is the open one" and fills the
 * capsule with the accent; [isHighlighted] means "a setting has moved away from its default" and
 * leaves the capsule on the panel fill with an accent border and glyph, which is the quieter of the
 * two states the app uses for exactly that distinction.
 */
@Composable
private fun ArSmartPill(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    isHighlighted: Boolean = false,
    testTag: String? = null,
    onClick: () -> Unit
) {
    ChromeCapsule(
        label = label,
        icon = icon,
        onClick = onClick,
        selected = isActive,
        highlighted = isHighlighted && !isActive,
        testTag = testTag
    )
}

private enum class ArHealthLevel { GREEN, AMBER, RED, GRAY }

private data class ArSubsystemHealth(
    val level: ArHealthLevel,
    val titleEn: String,
    val titleFa: String,
    val detailEn: String,
    val detailFa: String
)

/**
 * The colour of a subsystem's health, taken from the theme.
 *
 * It used to return two literals — a hand-picked amber and a slate grey — which meant the AR screen
 * carried status colours the rest of the app does not have, and they did not move when the user
 * switched to the Wine theme. Green / amber / red are the theme's own success / warning / accent and
 * an unlit subsystem is the theme's tertiary ink.
 */
private fun arHealthColor(level: ArHealthLevel, chrome: ChromeTokens): Color = when (level) {
    ArHealthLevel.GREEN -> chrome.success
    ArHealthLevel.AMBER -> chrome.warning
    ArHealthLevel.RED -> chrome.accent
    ArHealthLevel.GRAY -> chrome.textTertiary
}

private fun worstHealthLevel(levels: List<ArHealthLevel>): ArHealthLevel {
    return when {
        levels.any { it == ArHealthLevel.RED } -> ArHealthLevel.RED
        levels.any { it == ArHealthLevel.AMBER } -> ArHealthLevel.AMBER
        levels.any { it == ArHealthLevel.GRAY } -> ArHealthLevel.GRAY
        else -> ArHealthLevel.GREEN
    }
}

private fun isVisibleByArFilter(
    obj: CelestialObject,
    filterStars: Boolean,
    filterSun: Boolean,
    filterMoons: Boolean,
    filterPlanets: Boolean,
    filterSatellites: Boolean,
    filterDeepSky: Boolean,
    filterMeteorShowers: Boolean
): Boolean {
    // Not a sky object at all, so not something the visibility filters can ever switch on.
    if (ARSkyCatalog.isExcludedFromArSky(obj)) return false
    return when (obj.type) {
        ObjectType.STAR, ObjectType.ASTERISM -> filterStars
        ObjectType.SUN -> filterSun
        ObjectType.MOON -> filterMoons
        ObjectType.PLANET, ObjectType.DWARF_PLANET -> filterPlanets
        ObjectType.SATELLITE -> filterSatellites
        ObjectType.METEOR_SHOWER -> filterMeteorShowers
        ObjectType.DEEP_SKY, ObjectType.GALAXY, ObjectType.NEBULA,
        ObjectType.STAR_CLUSTER, ObjectType.GLOBULAR_CLUSTER, ObjectType.BLACK_HOLE -> filterDeepSky
        else -> true
    }
}

private const val AR_TAG = "CompassAR"

/**
 * The [Activity] hosting a view's composition. `LocalContext` cannot be used for this: the app
 * replaces it with a locale-configured context (`createConfigurationContext`), which is neither an
 * Activity nor a wrapper around one.
 */
private fun Context.findHostActivity(): Activity? {
    var current: Context = this
    while (true) {
        if (current is Activity) return current
        current = (current as? ContextWrapper)?.baseContext ?: return null
    }
}

/**
 * Runs background AR work, returning null (and logging) if it fails. Coroutine cancellation is
 * re-thrown; every other failure is contained — including Errors such as OutOfMemoryError or
 * ExceptionInInitializerError, which a `catch (e: Exception)` would let escape and crash the app.
 */
private inline fun <T> arBackground(what: String, block: () -> T): T? = try {
    block()
} catch (c: CancellationException) {
    throw c
} catch (t: Throwable) {
    Log.e(AR_TAG, "$what failed", t)
    null
}

/** Inputs of one AR sky computation; the worker recomputes whenever these change. */
private data class ArSkyInputs(
    val timeMs: Long,
    val observer: ArObserver,
    val stars: ArStarCatalog?,
    val figures: List<ArConstellation>,
    val bortle: Int,
    val focusedSatelliteId: String?,
)

private fun calibrationLabel(state: CalibrationState, isFa: Boolean): String = when (state) {
    CalibrationState.EXCELLENT -> if (isFa) "عالی" else "Excellent"
    CalibrationState.GOOD -> if (isFa) "خوب" else "Good"
    CalibrationState.POOR -> if (isFa) "ضعیف" else "Poor"
    CalibrationState.NEEDS_CALIBRATION -> if (isFa) "نیازمند کالیبراسیون" else "Needs calibration"
    CalibrationState.UNCALIBRATED -> if (isFa) "در حال سنجش" else "Measuring"
}

/** Live sensor-fusion readouts for the Sensors & Telemetry panel. */
@Composable
private fun ArLiveSensorLines(status: ArSensorStatus, atmosphere: ArAtmosphereReading, isFa: Boolean) {
    val f = status.fusion
    fun n(v: Double, d: Int): String {
        if (!v.isFinite()) return "—"
        val t = String.format(Locale.US, "%.${d}f", v)
        return if (isFa) TimeEngine.formatPersianNumbers(t) else t
    }
    fun sgn(v: Double, d: Int): String {
        if (!v.isFinite()) return "—"
        val t = String.format(Locale.US, "%+.${d}f", v)
        return if (isFa) TimeEngine.formatPersianNumbers(t) else t
    }
    val mode = when (f.mode) {
        com.alijafari.red.astronomy.ar.core.HeadingFusion.Mode.FUSED -> if (isFa) "ژیروسکوپ + قطب‌نمای کنترل‌شده با WMM" else "Gyro + WMM-gated compass"
        com.alijafari.red.astronomy.ar.core.HeadingFusion.Mode.ROTATION_VECTOR -> if (isFa) "بردار چرخش اندروید" else "Android rotation vector"
        com.alijafari.red.astronomy.ar.core.HeadingFusion.Mode.GYRO_ONLY -> if (isFa) "فقط ژیروسکوپ" else "Gyro only"
        com.alijafari.red.astronomy.ar.core.HeadingFusion.Mode.ACCEL_MAG -> if (isFa) "شتاب‌سنج + قطب‌نما" else "Accelerometer + compass"
        com.alijafari.red.astronomy.ar.core.HeadingFusion.Mode.NONE -> if (isFa) "در انتظار داده" else "Waiting for data"
    }
    val lines = if (isFa) listOf(
        "• منبع جهت‌یابی: $mode",
        "• عدم قطعیت جهت: ±${n(f.headingSigmaDeg, 1)}°",
        "• انحراف مغناطیسی WMM2025: ${sgn(f.declinationDeg, 2)}° (±${n(f.declinationSigmaDeg, 2)}°)",
        "• میدان: ${n(f.fieldMeasuredUt, 1)} / ${n(f.fieldExpectedUt, 1)} µT • شیب: ${n(f.dipMeasuredDeg, 1)}° / ${n(f.dipExpectedDeg, 1)}°",
        "• فشار ${n(atmosphere.pressureHpa, 1)} hPa" + (if (atmosphere.pressureMeasured) " (فشارسنج)" else " (استاندارد)") +
            " • دما ${n(atmosphere.temperatureC, 0)}°C"
    ) else listOf(
        "• Attitude source: $mode",
        "• Heading uncertainty: ±${n(f.headingSigmaDeg, 1)}°",
        "• WMM2025 declination: ${sgn(f.declinationDeg, 2)}° (±${n(f.declinationSigmaDeg, 2)}°)",
        "• Field: ${n(f.fieldMeasuredUt, 1)} / ${n(f.fieldExpectedUt, 1)} µT • Dip: ${n(f.dipMeasuredDeg, 1)}° / ${n(f.dipExpectedDeg, 1)}°",
        "• Pressure ${n(atmosphere.pressureHpa, 1)} hPa" + (if (atmosphere.pressureMeasured) " (barometer)" else " (standard)") +
            " • Temp ${n(atmosphere.temperatureC, 0)}°C"
    )
    lines.forEach { line ->
        Text(text = line, style = RedTypographyTokens.badge, color = RedTheme.colors.textPrimary)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompassARScreen(
    uiState: MainUiState,
    viewModel: MainViewModel
) {
    val isFa = uiState.language == AppLanguage.PERSIAN
    // Text measured straight onto a Canvas never merges the theme's LocalTextStyle, so the locale
    // face is taken from the theme here and handed to each measure() call below.
    val canvasFontFamily = LocalAppFontFamily.current
    // ---- the chrome this screen wears -----------------------------------------------------------
    //
    // Everything floating over the sky is the app's chrome, resolved from the theme in force — which
    // is already the selected AppUiStyle's palette (the Spatial and Aether providers adapt the tokens)
    // and the selected ThemeMode. It is captured as plain values here because the overlay canvas, the
    // reticle and every pointer lambda need the accent and the inks, and none of those is composable.
    val chrome = chromeTokens()
    val accent = chrome.accent
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val textMeasurer = rememberTextMeasurer(cacheSize = 96)

    // Keep screen awake
    val hostView = LocalView.current
    val activity = remember(hostView) { hostView.context.findHostActivity() }
    DisposableEffect(Unit) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Sensor Fusion & Orientation Provider
    LaunchedEffect(context) {
        ARCalibrationManager.init(context)
    }
    val orientationProvider = remember { OrientationProvider(context) }
    val skyOrientation by orientationProvider.orientation.collectAsState()
    val calibrationState by orientationProvider.calibrationState.collectAsState()
    val magneticInterferenceDetected by orientationProvider.magneticInterference.collectAsState()
    val sensorStatus by orientationProvider.status.collectAsState()
    val atmosphereReading by orientationProvider.atmosphere.collectAsState()
    val arCalibrationOffsets by ARCalibrationManager.calibrationFlow.collectAsState()
    val autoPromptEnabled by ARCalibrationManager.autoPromptEnabledFlow.collectAsState()
    var isAlignmentMode by remember { mutableStateOf(false) }
    var autoPromptDismissedThisSession by remember { mutableStateOf(false) }
    var showManualSensorPrompt by remember { mutableStateOf(false) }
    var alignmentConfirmationDeg by remember { mutableStateOf<Float?>(null) }
    var alignmentRejected by remember { mutableStateOf(false) }
    var recalibrationPromptDismissedThisSession by remember { mutableStateOf(false) }
    var autoCalibrationWindowOpen by remember { mutableStateOf(false) }

    // Auto-dismiss the "Aligned: offset applied" confirmation pill
    LaunchedEffect(alignmentConfirmationDeg, alignmentRejected) {
        if (alignmentConfirmationDeg != null || alignmentRejected) {
            delay(3200L)
            alignmentConfirmationDeg = null
            alignmentRejected = false
        }
    }

    // Camera optics: the intrinsics of the camera CameraX actually bound (Camera2CameraInfo), plus a
    // documented typical-phone assumption until the camera is up.
    var cameraIntrinsics by remember { mutableStateOf(ArCameraIntrinsics.defaultAssumption()) }
    var boundCamera by remember { mutableStateOf<androidx.camera.core.Camera?>(null) }
    var previewViewInstance by remember { mutableStateOf<PreviewView?>(null) }
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    val displayRotationDegrees = remember(context) {
        try {
            val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            val rotation = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                context.display?.rotation ?: Surface.ROTATION_0
            } else {
                @Suppress("DEPRECATION")
                windowManager?.defaultDisplay?.rotation ?: Surface.ROTATION_0
            }
            when (rotation) {
                Surface.ROTATION_90 -> 90
                Surface.ROTATION_180 -> 180
                Surface.ROTATION_270 -> 270
                else -> 0
            }
        } catch (e: Exception) {
            0
        }
    }

    // Camera & Location State
    var isCameraEnabled by remember { mutableStateOf(!com.alijafari.red.astronomy.ui.demo.Showcase.active) }
    var isGpsActive by remember { mutableStateOf(!com.alijafari.red.astronomy.ui.demo.Showcase.active) }
    var gpsAccuracyMeters by remember { mutableStateOf<Float?>(null) }
    var lastFixTimestampMs by remember { mutableStateOf<Long?>(null) }
    var lastFixElapsedNanos by remember { mutableStateOf<Long?>(null) }
    var isSensorActive by remember { mutableStateOf(!com.alijafari.red.astronomy.ui.demo.Showcase.active) }
    var cameraStreaming by remember { mutableStateOf(false) }
    var cameraBindFailed by remember { mutableStateOf(false) }
    var userToggledCameraOff by remember { mutableStateOf(com.alijafari.red.astronomy.ui.demo.Showcase.active) }
    var arViewportSize by remember { mutableStateOf(IntSize.Zero) }
    val cameraPrefs = remember { context.getSharedPreferences("ar_camera_permission_prefs", Context.MODE_PRIVATE) }
    var cameraPermissionAsked by remember { mutableStateOf(cameraPrefs.getBoolean("camera_permission_asked", false)) }
    var cameraBannerDismissed by remember { mutableStateOf(false) }
    // Live observer from GPS (full rate); the app-wide location is only refreshed on real moves.
    var liveLat by remember { mutableStateOf<Double?>(null) }
    var liveLon by remember { mutableStateOf<Double?>(null) }
    var liveAltM by remember { mutableStateOf<Double?>(null) }
    var lastPushedLat by remember { mutableStateOf<Double?>(null) }
    var lastPushedLon by remember { mutableStateOf<Double?>(null) }
    val latestUserLocation by rememberUpdatedState(uiState.userLocation)

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }

    fun isCameraPermanentlyDenied(): Boolean {
        val activityContext = activity ?: return false
        return cameraPermissionAsked &&
                !hasCameraPermission &&
                !activityContext.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        cameraPermissionAsked = true
        cameraPrefs.edit().putBoolean("camera_permission_asked", true).apply()
        hasCameraPermission = isGranted
        if (isGranted) {
            isCameraEnabled = true
            userToggledCameraOff = false
            cameraBannerDismissed = false
        } else {
            cameraStreaming = false
        }
    }

    LaunchedEffect(hasCameraPermission, isCameraEnabled) {
        if (!hasCameraPermission || !isCameraEnabled) {
            cameraStreaming = false
            boundCamera = null
        } else {
            // A fresh attempt each time the camera is (re-)enabled or permission is granted.
            cameraBindFailed = false
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val cameraGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                hasCameraPermission = cameraGranted
                if (!cameraGranted) cameraStreaming = false
                hasLocationPermission =
                    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fine = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarse = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        val isGranted = fine || coarse
        hasLocationPermission = isGranted
        if (isGranted) {
            isGpsActive = true
        }
    }

    // Live GPS: the AR sky uses every fix at full precision. The app-wide location (and with it the
    // time zone, resolved by the view model from the offline city database) is only replaced when the
    // user has really moved (> 1 km), never with a hard-coded zone.
    fun acceptFix(location: Location) {
        val alt = if (Build.VERSION.SDK_INT >= 34 && location.hasMslAltitude()) {
            location.mslAltitudeMeters
        } else if (location.hasAltitude()) {
            location.altitude
        } else {
            null
        }
        liveLat = location.latitude
        liveLon = location.longitude
        if (alt != null) liveAltM = alt
        gpsAccuracyMeters = if (location.hasAccuracy()) location.accuracy else null
        lastFixTimestampMs = if (location.time > 0L) location.time else System.currentTimeMillis()
        lastFixElapsedNanos = location.elapsedRealtimeNanos
        val appLoc = latestUserLocation
        val farFromApp = ARCalibrationManager.haversineDistanceKm(
            appLoc.latitude, appLoc.longitude, location.latitude, location.longitude
        ) > 1.0
        val pLat = lastPushedLat
        val pLon = lastPushedLon
        val farFromLastPush = pLat == null || pLon == null ||
            ARCalibrationManager.haversineDistanceKm(pLat, pLon, location.latitude, location.longitude) > 1.0
        if (farFromApp && farFromLastPush) {
            lastPushedLat = location.latitude
            lastPushedLon = location.longitude
            viewModel.setGpsLocation(location.latitude, location.longitude, alt)
        }
    }

    DisposableEffect(isGpsActive, hasLocationPermission) {
        if (isGpsActive && hasLocationPermission) {
            val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val locationListener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    acceptFix(location)
                }

                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {
                    lastFixTimestampMs = null
                    lastFixElapsedNanos = null
                }
            }

            try {
                // Last known location for instant startup
                val lastGps = locationManager?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                    ?: locationManager?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                lastGps?.let { acceptFix(it) }

                if (locationManager?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true) {
                    locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 1.0f, locationListener)
                } else if (locationManager?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true) {
                    locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 1000L, 1.0f, locationListener)
                }
            } catch (e: SecurityException) {
                e.printStackTrace()
            } catch (e: Exception) {
                e.printStackTrace()
            }

            onDispose {
                try {
                    locationManager?.removeUpdates(locationListener)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        } else {
            onDispose { }
        }
    }

    // Observer used by every AR computation: live GPS when available, else the app location.
    val observerLat = liveLat ?: uiState.userLocation.latitude
    val observerLon = liveLon ?: uiState.userLocation.longitude
    val observerHeightM = liveAltM ?: uiState.userLocation.elevationMeters
    // ~1 km grid key for slow derived data (paths, rise/set) so GPS jitter does not recompute them.
    val observerGridKey = (observerLat * 100.0).roundToInt() * 100_000 + (observerLon * 100.0).roundToInt()

    // Manual Drag Fallback when sensors paused
    var manualAzimuthOffset by remember { mutableStateOf(0.0) }
    var manualPitchOffset by remember { mutableStateOf(20.0) }
    // Frame-rate state is read only inside the sky draw, never by the screen's composition.
    // During the demo the clock's UI state is published at 10 Hz rather than recomposing the
    // entire AR screen and triggering a fresh ephemeris calculation at display rate.
    val showcaseElapsed = remember { mutableDoubleStateOf(0.0) }
    val demoScene = com.alijafari.red.astronomy.ui.demo.Showcase.scene
    val demoPlaying = com.alijafari.red.astronomy.ui.demo.Showcase.playing
    var demoStartMs by remember { mutableLongStateOf(0L) }
    var demoReverse by remember { mutableStateOf(false) }
    LaunchedEffect(demoScene, demoPlaying) {
        if (demoScene == com.alijafari.red.astronomy.ui.demo.ShowcaseScene.TIME && demoPlaying) {
            var start = 0L
            var lastPublished = 0L
            while (true) {
                withFrameNanos { now ->
                    if (start == 0L) start = now
                    val elapsed = (now - start) / 1_000_000_000.0
                    showcaseElapsed.doubleValue = elapsed
                    if (lastPublished == 0L || now - lastPublished >= 100_000_000L) {
                        val delta = com.alijafari.red.astronomy.ui.demo.ArDemoMotion.simulatedDeltaMs(elapsed, demoReverse, demoStartMs)
                        val simulated = demoStartMs + delta.toLong()
                        viewModel.setSimulatedTime(simulated)
                        lastPublished = now
                    }
                }
            }
        }
    }

    val currentAzimuth = if (isSensorActive) skyOrientation.azimuth.toDouble() else manualAzimuthOffset
    val currentAltitude = if (isSensorActive) skyOrientation.pitch.toDouble() else manualPitchOffset

    // Automatic calibration window: opens only when poor compass accuracy persists for 2 s (Android
    // reports transient low accuracy right after start-up), then stays open until the user closes it.
    val needsCalibration = isSensorActive &&
        (calibrationState == CalibrationState.NEEDS_CALIBRATION || calibrationState == CalibrationState.POOR)
    LaunchedEffect(needsCalibration, autoPromptEnabled, autoPromptDismissedThisSession, isAlignmentMode) {
        if (needsCalibration && autoPromptEnabled && !autoPromptDismissedThisSession && !isAlignmentMode && !autoCalibrationWindowOpen) {
            delay(2000L)
            autoCalibrationWindowOpen = true
        }
    }

    // Sensors start/stop only with the user's toggle and the screen's lifetime; a GPS fix merely
    // updates the geomagnetic model (no restart, so the fusion and interference state survive).
    DisposableEffect(isSensorActive) {
        if (isSensorActive) orientationProvider.start() else orientationProvider.stop()
        onDispose { orientationProvider.stop() }
    }
    LaunchedEffect(observerLat, observerLon, observerHeightM) {
        orientationProvider.updateLocation(observerLat, observerLon, observerHeightM)
    }

    // Time Machine State & Ticking Handlers
    val timeMachineState = uiState.timeMachineState
    val coroutineScope = rememberCoroutineScope()
    val latestTimeMachineState by rememberUpdatedState(timeMachineState)

    // Smooth playback: advances from the latest state every frame, so a jump made while playing
    // (date picker, event shortcut) is adopted instead of being overwritten by a stale local clock.
    LaunchedEffect(timeMachineState.mode, timeMachineState.isPlaying, timeMachineState.speed, timeMachineState.isReverse, demoScene) {
        if (demoScene != com.alijafari.red.astronomy.ui.demo.ShowcaseScene.TIME &&
            timeMachineState.mode == TimeMachineMode.SIMULATION && timeMachineState.isPlaying) {
            var lastFrameNanos = 0L
            var carryMs = 0.0
            var currentSimMs = timeMachineState.simulationTimeMs
            var lastSeenStateMs = currentSimMs
            val recentWrites = ArrayDeque<Long>()
            while (true) {
                withFrameNanos { frameTimeNanos ->
                    val st = latestTimeMachineState
                    // A value we did not write ourselves is an external jump (date picker, event
                    // shortcut, slider) made while playing: continue from there.
                    if (st.simulationTimeMs != lastSeenStateMs && st.simulationTimeMs !in recentWrites) {
                        currentSimMs = st.simulationTimeMs
                        carryMs = 0.0
                    }
                    lastSeenStateMs = st.simulationTimeMs
                    if (lastFrameNanos == 0L) {
                        lastFrameNanos = frameTimeNanos
                    } else {
                        val deltaRealSec = (frameTimeNanos - lastFrameNanos) / 1_000_000_000.0
                        lastFrameNanos = frameTimeNanos
                        val direction = if (st.isReverse) -1.0 else 1.0
                        carryMs += deltaRealSec * st.speed.multiplier * direction * 1000.0
                        val whole = carryMs.toLong()
                        if (whole != 0L) {
                            carryMs -= whole
                            currentSimMs = (currentSimMs + whole).coerceIn(
                                TimeMachineState.MIN_TIMESTAMP_MS,
                                TimeMachineState.MAX_TIMESTAMP_MS
                            )
                            recentWrites.addLast(currentSimMs)
                            while (recentWrites.size > 16) recentWrites.removeFirst()
                            viewModel.setSimulatedTime(currentSimMs, st.eventName, st.isBirthdayMode)
                        }
                    }
                }
            }
        }
    }

    // Ticking loop when in LIVE mode to keep real-time sky moving
    var liveTimeMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(timeMachineState.mode) {
        if (timeMachineState.mode == TimeMachineMode.LIVE) {
            while (true) {
                liveTimeMs = System.currentTimeMillis()
                delay(1000L)
            }
        }
    }

    // Coroutine for smooth ~1s animated transition back to LIVE mode
    val handleReturnToLive = {
        coroutineScope.launch {
            val startSimMs = timeMachineState.simulationTimeMs
            val targetLiveMs = System.currentTimeMillis()
            val animDurationMs = 1000L
            val startTime = System.currentTimeMillis()

            while (true) {
                val elapsed = System.currentTimeMillis() - startTime
                if (elapsed >= animDurationMs) {
                    viewModel.returnToLiveTime()
                    break
                }
                val fraction = elapsed.toFloat() / animDurationMs.toFloat()
                val easedFraction = (1.0 - cos(fraction * PI)) / 2.0
                val currentSim = (startSimMs + (targetLiveMs - startSimMs) * easedFraction).toLong()
                viewModel.setSimulatedTime(currentSim, timeMachineState.eventName, timeMachineState.isBirthdayMode)
                delay(16L)
            }
        }
    }

    val activeTimeMs = if (timeMachineState.mode == TimeMachineMode.LIVE) liveTimeMs else timeMachineState.simulationTimeMs
    val jd = remember(activeTimeMs) { TimeEngine.getJulianDate(activeTimeMs) }

    // Live TLE background fetch for ISS & Starlink disk-cache / 2h-gated multi-feed sync
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            runCatching {
                val repo = com.alijafari.red.astronomy.data.repository.TleRepository.getInstance(context.applicationContext)
                repo.ensureStarlinkDiskCacheLoaded()
                repo.refreshTles()
            }
            ISSEngine.fetchLatestTLE()
        }
    }

    // ---------------------------------------------------------------------------------------------
    // The AR sky model: apparent places of date for the observer, computed off the UI thread.
    // ---------------------------------------------------------------------------------------------
    val allCatalog = remember { ArScreenSupport.arCatalogue() }
    val staticTargets = remember(allCatalog) { ArScreenSupport.staticTargets(allCatalog) }
    var starCatalog by remember { mutableStateOf<ArStarCatalog?>(null) }
    var constellationFigures by remember { mutableStateOf<List<ArConstellation>>(emptyList()) }
    var starCatalogLoaded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) {
            arBackground("Loading the star catalogue") { ArAssets.stars(context) to ArAssets.constellations(context) }
        }
        if (loaded != null) {
            starCatalog = loaded.first
            constellationFigures = loaded.second
        }
        starCatalogLoaded = true
    }
    val glyphCache = remember { ArGlyphCache(context) }
    DisposableEffect(glyphCache) { onDispose { glyphCache.release() } }
    val overlayState = remember { ArOverlayState() }

    var skySnapshot by remember { mutableStateOf<ArSkySnapshot?>(null) }
    var skyLighting by remember { mutableStateOf<ArSkyLighting?>(null) }
    var arSatellites by remember { mutableStateOf<List<ArSatelliteInfo>>(emptyList()) }
    // Frozen only for the short promotional demo; normal AR always uses the live worker.
    var demoSnapshot by remember { mutableStateOf<ArSkySnapshot?>(null) }
    var demoLighting by remember { mutableStateOf<ArSkyLighting?>(null) }
    var demoSatellites by remember { mutableStateOf<List<ArSatelliteInfo>>(emptyList()) }
    var demoAttitude by remember { mutableStateOf<DoubleArray?>(null) }
    // Declared with the sky model: a satellite picked in AR search must be fed back into the next
    // sky computation so it has a live place for the finder, even when it is not overhead.
    var selectedTarget by remember { mutableStateOf<CelestialObject?>(null) }
    val observerForSky = ArObserver(
        latitudeDeg = observerLat,
        longitudeDeg = observerLon,
        heightM = observerHeightM,
        // Quantised so that barometer noise does not trigger recomputation (0.5 hPa ≈ 0.05 % of refraction).
        pressureHpa = (atmosphereReading.pressureHpa * 2.0).roundToInt() / 2.0,
        temperatureC = (atmosphereReading.temperatureC * 2.0).roundToInt() / 2.0
    )
    val isSatelliteTarget = selectedTarget?.type == ObjectType.SATELLITE ||
        selectedTarget?.id?.startsWith("sat_") == true ||
        selectedTarget?.id?.startsWith("norad_") == true
    val focusedSatelliteId = if (isSatelliteTarget) selectedTarget?.id else uiState.selectedTargetObject?.id
    val latestSkyInputs by rememberUpdatedState(
        ArSkyInputs(activeTimeMs, observerForSky, starCatalog, constellationFigures, uiState.bortleClass,
            focusedSatelliteId)
    )
    // One long-lived worker computes the sky from the latest inputs whenever they change. In-flight
    // work is never cancelled, so fast time-machine playback still advances the sky continuously.
    LaunchedEffect(Unit) {
        var last: ArSkyInputs? = null
        while (true) {
            if (demoSnapshot != null) {
                delay(100L)
                continue
            }
            val inputs = latestSkyInputs
            if (inputs == last) {
                delay(16L)
                continue
            }
            last = inputs
            val result = withContext(Dispatchers.Default) {
                arBackground("AR sky computation") {
                    val obs = inputs.observer
                    val sats = ArScreenSupport.satellites(inputs.timeMs, obs.latitudeDeg, obs.longitudeDeg, obs.heightM, inputs.focusedSatelliteId)
                    val satMap = HashMap<String, Pair<Double, Double>>()
                    val satPrev10sMap = HashMap<String, Pair<Double, Double>>()
                    sats.forEach { s ->
                        satMap[s.id] = s.azimuthDeg to s.altitudeDeg
                        s.trail.firstOrNull()?.let { satPrev10sMap[s.id] = it }
                    }
                    val builder = ArAssets.lightingBuilder()
                    synchronized(builder) {
                        val snap = ArSkySceneComputer.compute(
                            inputs.timeMs, obs, inputs.stars, inputs.figures, staticTargets, satMap, builder.atmosphereModel, satPrev10sMap
                        )
                        val light = builder.build(
                            snap.sun.placed.enu, snap.moon.placed.enu,
                            snap.moon.glyph?.phaseAngleDeg ?: 90.0, obs.heightM, inputs.bortle
                        )
                        Triple(snap, light, sats)
                    }
                }
            }
            if (result != null) {
                skySnapshot = result.first
                skyLighting = result.second
                arSatellites = result.third
            }
        }
    }

    fun placementOf(obj: CelestialObject): ArPlaced? {
        val snap = skySnapshot ?: return null
        val isLive = timeMachineState.mode == TimeMachineMode.LIVE
        if (obj.type == ObjectType.SATELLITE || obj.id.startsWith("sat_")) {
            val satId = snap.placementOf(obj.id)?.let { obj.id }
                ?: arSatellites.firstOrNull { s -> ArScreenSupport.satelliteIdsFor(s).contains(obj.id) }?.id
            if (satId != null) {
                return if (isLive) {
                    ArSkySceneComputer.extrapolateSatellitePlaced(snap, satId, System.currentTimeMillis())
                } else {
                    snap.placementOf(satId)
                }
            }
        }
        snap.placementOf(obj.id)?.let { return it }
        snap.placementOf(com.alijafari.red.astronomy.data.catalog.CanonicalAstroCatalog.resolveCanonicalId(obj.id))?.let { return it }
        return null
    }

    val gpsFixAgeMs = lastFixElapsedNanos?.let { ((SystemClock.elapsedRealtimeNanos() - it) / 1_000_000L).coerceAtLeast(0L) }
        ?: lastFixTimestampMs?.let { (System.currentTimeMillis() - it).coerceAtLeast(0L) }
    val gpsHealth = remember(isGpsActive, hasLocationPermission, gpsAccuracyMeters, gpsFixAgeMs?.div(1000L)) {
        val acc = gpsAccuracyMeters
        val age = gpsFixAgeMs
        when {
            !isGpsActive || !hasLocationPermission || acc == null || age == null -> ArSubsystemHealth(
                ArHealthLevel.RED,
                "GPS unavailable",
                "GPS در دسترس نیست",
                "No live location fix",
                "موقعیت زنده دریافت نشده است"
            )
            acc < 10f && age < 30_000L -> ArSubsystemHealth(
                ArHealthLevel.GREEN,
                "GPS precise",
                "GPS دقیق",
                "${String.format(Locale.US, "%.0f", acc)} m • ${age / 1000}s ago",
                "${TimeEngine.formatPersianNumbers(String.format(Locale.US, "%.0f", acc))} متر • ${TimeEngine.formatPersianNumbers("${age / 1000}")} ثانیه پیش"
            )
            acc <= 50f && age <= 120_000L -> ArSubsystemHealth(
                ArHealthLevel.AMBER,
                "GPS reduced accuracy",
                "دقت GPS متوسط",
                "${String.format(Locale.US, "%.0f", acc)} m • ${age / 1000}s ago",
                "${TimeEngine.formatPersianNumbers(String.format(Locale.US, "%.0f", acc))} متر • ${TimeEngine.formatPersianNumbers("${age / 1000}")} ثانیه پیش"
            )
            else -> ArSubsystemHealth(
                ArHealthLevel.RED,
                "GPS signal weak",
                "سیگنال GPS ضعیف",
                "${String.format(Locale.US, "%.0f", acc)} m • stale ${age / 1000}s",
                "${TimeEngine.formatPersianNumbers(String.format(Locale.US, "%.0f", acc))} متر • کهنه ${TimeEngine.formatPersianNumbers("${age / 1000}")} ثانیه"
            )
        }
    }

    val sensorHealth = remember(isSensorActive, calibrationState, sensorStatus.fusion.headingSigmaDeg.toInt()) {
        val sigma = sensorStatus.fusion.headingSigmaDeg
        val sigmaEn = if (sigma.isFinite()) "±${String.format(Locale.US, "%.1f", sigma)}° heading" else calibrationLabel(calibrationState, false)
        val sigmaFa = if (sigma.isFinite()) "جهت ±${TimeEngine.formatPersianNumbers(String.format(Locale.US, "%.1f", sigma))}°" else calibrationLabel(calibrationState, true)
        if (!isSensorActive) {
            ArSubsystemHealth(ArHealthLevel.GRAY, "Sensors off", "حسگرها خاموش", "Manual pointing mode", "حالت نشانه‌روی دستی")
        } else {
            when (calibrationState) {
                CalibrationState.EXCELLENT, CalibrationState.GOOD -> ArSubsystemHealth(ArHealthLevel.GREEN, "Sensors calibrated", "حسگرها کالیبره", sigmaEn, sigmaFa)
                CalibrationState.POOR -> ArSubsystemHealth(ArHealthLevel.AMBER, "Sensor accuracy low", "دقت حسگر متوسط", sigmaEn, sigmaFa)
                CalibrationState.NEEDS_CALIBRATION, CalibrationState.UNCALIBRATED -> ArSubsystemHealth(ArHealthLevel.RED, "Sensors need calibration", "حسگرها نیازمند کالیبراسیون", sigmaEn, sigmaFa)
            }
        }
    }

    val cameraHealth = remember(hasCameraPermission, isCameraEnabled, cameraStreaming, cameraBindFailed, userToggledCameraOff) {
        when {
            userToggledCameraOff && !isCameraEnabled -> ArSubsystemHealth(ArHealthLevel.GRAY, "Camera off", "دوربین خاموش", "Simulated sky", "آسمان شبیه‌سازی‌شده")
            !hasCameraPermission -> ArSubsystemHealth(ArHealthLevel.RED, "Camera permission denied", "مجوز دوربین رد شده", "Showing the simulated sky", "نمایش آسمان شبیه‌سازی‌شده")
            cameraBindFailed -> ArSubsystemHealth(ArHealthLevel.RED, "Camera failed", "خطای دوربین", "CameraX binding failed", "اتصال CameraX ناموفق بود")
            cameraStreaming -> ArSubsystemHealth(ArHealthLevel.GREEN, "Camera streaming", "دوربین فعال", "Live preview active", "نمای زنده فعال است")
            else -> ArSubsystemHealth(ArHealthLevel.AMBER, "Camera starting", "دوربین در حال راه‌اندازی", "Waiting for preview stream", "در انتظار جریان تصویر")
        }
    }

    val overallHealth = remember(gpsHealth, sensorHealth, cameraHealth) {
        val level = worstHealthLevel(listOf(gpsHealth.level, sensorHealth.level, cameraHealth.level))
        val problematic = listOf(gpsHealth, sensorHealth, cameraHealth).filter { it.level == level && level != ArHealthLevel.GREEN }
        val en = if (problematic.isEmpty()) "All systems operational" else problematic.joinToString(" • ") { it.titleEn }
        val fa = if (problematic.isEmpty()) "تمام سامانه‌ها آماده‌اند" else problematic.joinToString(" • ") { it.titleFa }
        ArSubsystemHealth(level, en, fa, en, fa)
    }

    val recalibrationDecision = remember(arCalibrationOffsets, observerLat, observerLon, lastFixTimestampMs) {
        ARCalibrationManager.shouldSuggestRecalibration(
            currentTimeMs = System.currentTimeMillis(),
            currentLatitude = observerLat,
            currentLongitude = observerLon
        )
    }

    // Guided 1-Point Reference Alignment: bright targets at their live apparent places.
    val alignmentTargets = remember(skySnapshot) {
        skySnapshot?.let { ArScreenSupport.alignmentTargets(it, allCatalog) } ?: emptyList()
    }
    var selectedAlignmentTargetId by remember { mutableStateOf<String?>(null) }
    val selectedAlignmentTarget = remember(alignmentTargets, selectedAlignmentTargetId) {
        alignmentTargets.firstOrNull { it.id == selectedAlignmentTargetId }
            ?: alignmentTargets.firstOrNull()
    }
    var alignmentArrowsVisible by remember { mutableStateOf(false) }
    val alignmentGuidance = remember(selectedAlignmentTarget, skySnapshot, currentAzimuth, currentAltitude, alignmentArrowsVisible) {
        selectedAlignmentTarget?.let { target ->
            val placed = skySnapshot?.placementOf(target.id)
            ARCalibrationManager.computeGuidance(
                targetAzimuthDeg = placed?.azDeg ?: target.azimuthDeg,
                targetAltitudeDeg = placed?.altDeg ?: target.altitudeDeg,
                phoneAzimuthDeg = currentAzimuth,
                phoneAltitudeDeg = currentAltitude,
                arrowsCurrentlyVisible = alignmentArrowsVisible
            )
        }
    }
    // Sync arrow-visibility hysteresis state (converges immediately, no loop)
    LaunchedEffect(alignmentGuidance?.arrowsVisible) {
        alignmentGuidance?.let { alignmentArrowsVisible = it.arrowsVisible }
    }

    // Short haptic tick for alignment confirmation
    fun triggerAlignmentHaptic(milliseconds: Long = 120L) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vibratorManager?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(milliseconds, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                @Suppress("DEPRECATION")
                vibrator?.vibrate(milliseconds)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // Search and Finder State
    var searchQuery by remember { mutableStateOf("") }
    var isSearchFocused by remember { mutableStateOf(false) }
    var hasVibratedForArrival by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.selectedTargetObject) {
        uiState.selectedTargetObject?.let { target ->
            // A "locate in AR" hand-off from another screen must not reintroduce an object that the
            // AR sky deliberately does not render (Earth is the observer, not a sky object).
            if (!ARSkyCatalog.isExcludedFromArSky(target)) {
                selectedTarget = target
                hasVibratedForArrival = false
            }
        }
    }

    var searchResults by remember { mutableStateOf<List<SearchResult>>(emptyList()) }
    // Keyed on a minute bucket, not on `jd` itself: the live clock changes `jd` every second, which
    // would restart (and re-run) an expensive search once per keystroke-free second.
    LaunchedEffect(searchQuery, observerLat, observerLon, arSatellites.isNotEmpty(),
        if (demoScene == com.alijafari.red.astronomy.ui.demo.ShowcaseScene.TIME) 0L else activeTimeMs / 60_000L, demoScene) {
        if (demoScene == com.alijafari.red.astronomy.ui.demo.ShowcaseScene.TIME) return@LaunchedEffect
        val query = searchQuery.trim()
        if (query.isEmpty()) {
            searchResults = emptyList()
            return@LaunchedEffect
        }
        // Search walks the whole canonical catalogue and SGP4-propagates satellite candidates;
        // debounce keystrokes and do that work off the UI thread so typing never stutters the sky.
        delay(120L)
        val results = withContext(Dispatchers.Default) {
            arBackground("AR search") {
                val base = CelestialSearchEngine.search(query, observerLat, observerLon, jd)
                val tokens = query.lowercase(Locale.US).split(Regex("\\s+")).filter { it.isNotBlank() }
                val liveSatellites = arSatellites.mapNotNull { info ->
                    val obj = info.dynamicCelestialObject ?: return@mapNotNull null
                    val starlink = info.family == ArSatelliteFamily.STARLINK || info.isTrainPearl
                    val haystack = listOfNotNull(
                        obj.nameEn, obj.nameFa, info.noradId.toString(),
                        info.satelliteItem?.category?.labelEn, info.satelliteItem?.category?.labelFa,
                        "starlink".takeIf { starlink }, "استارلینک".takeIf { starlink }
                    )
                    if (!tokens.all { token -> haystack.any { it.contains(token, ignoreCase = true) } }) {
                        return@mapNotNull null
                    }
                    val above = info.altitudeDeg > 0.0
                    val alt = String.format(Locale.US, "%.0f°", info.altitudeDeg)
                    SearchResult(
                        celestialObject = obj,
                        altitudeDeg = info.altitudeDeg,
                        azimuthDeg = info.azimuthDeg,
                        // A green chip means "above the horizon"; sunlight is said in the label.
                        isVisibleNow = above,
                        statusFa = if (!above) "زیر افق" else if (info.sunlit) "بالای افق · روشن ($alt)" else "بالای افق · در سایه ($alt)",
                        statusEn = if (!above) "Below horizon" else if (info.sunlit) "Above horizon · sunlit ($alt)" else "Above horizon · shadowed ($alt)",
                        matchScore = if (info.autoLabelInSky) 95 else 70
                    )
                }.take(8)
                val existingIds = (base + liveSatellites).map { it.celestialObject.id }.toHashSet()
                val knownNorads = existingIds.mapNotNull {
                    Regex("""sat_(\d+)""").find(it)?.groupValues?.get(1)?.toIntOrNull()
                }.toSet()
                // Everything else the Satellites screen tracks (cached Starlinks, not just the ones
                // overhead right now), each with its own live topocentric position.
                val extra = ArScreenSupport.satelliteSearchResults(
                    query, activeTimeMs, observerLat, observerLon, observerHeightM, knownNorads
                ).filter { it.celestialObject.id !in existingIds }
                (base + liveSatellites + extra)
                    .sortedWith(
                        compareByDescending<SearchResult> { it.matchScore }
                            .thenByDescending { it.isVisibleNow }
                            .thenBy { it.celestialObject.nameEn }
                    )
                    .take(20)
            }
        }
        if (results != null) searchResults = results
    }

    // AR Sky Zoom State: physical camera zoom while the camera is live, virtual zoom otherwise.
    var zoomFactor by remember { mutableFloatStateOf(1.0f) }
    var showZoomIndicator by remember { mutableStateOf(false) }
    var previousZoomFactor by remember { mutableFloatStateOf(zoomFactor) }
    var lastZoomChangeMs by remember { mutableLongStateOf(0L) }
    val cameraLive = hasCameraPermission && isCameraEnabled && cameraStreaming

    LaunchedEffect(zoomFactor, boundCamera) {
        val cam = boundCamera
        if (cam != null) {
            val zs = cam.cameraInfo.zoomState.value
            val target = if (zs != null) zoomFactor.coerceIn(zs.minZoomRatio, zs.maxZoomRatio) else zoomFactor
            try {
                cam.cameraControl.setZoomRatio(target)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
    LaunchedEffect(zoomFactor) {
        if (zoomFactor != previousZoomFactor) {
            previousZoomFactor = zoomFactor
            lastZoomChangeMs = System.currentTimeMillis()
        }
    }
    LaunchedEffect(lastZoomChangeMs) {
        if (lastZoomChangeMs == 0L) return@LaunchedEffect
        showZoomIndicator = true
        delay(1500L)
        showZoomIndicator = false
    }

    // Night vision (deep red, preserves dark adaptation); local to the AR screen.
    val arPrefs = remember { context.getSharedPreferences("ar_filters_prefs", Context.MODE_PRIVATE) }
    var nightVision by remember { mutableStateOf(arPrefs.getBoolean("ar_night_vision", false)) }

    // Camera model of the current frame (exact CameraX/Camera2 pipeline, or the virtual camera).
    fun currentAttitude(showcaseMotion: Boolean = false): DoubleArray {
        if (cameraLive && isSensorActive) {
            val delayed = orientationProvider.attitudeAt(
                android.os.SystemClock.elapsedRealtimeNanos() -
                    com.alijafari.red.astronomy.ar.core.AttitudeHistory.CAMERA_PREVIEW_LATENCY_MS * 1_000_000L
            )
            if (delayed != null) return delayed
        }
        val m = skyOrientation.rotationMatrix
        return if (isSensorActive && ArScreenSupport.isValidRotation(m)) ArScreenSupport.toDouble(m)
        else {
            ArScreenSupport.manualAttitude(manualAzimuthOffset, manualPitchOffset)
        }
    }

    fun buildCameraModel(width: Float, height: Float, showcaseMotion: Boolean = false): ArCameraModel {
        val model = if (cameraLive) {
            val values = previewViewInstance?.sensorToViewTransform?.let { mtx ->
                FloatArray(9).also { mtx.getValues(it) }
            }
            val ratio = boundCamera?.cameraInfo?.zoomState?.value?.zoomRatio?.toDouble() ?: zoomFactor.toDouble()
            ArCameraModel.camera(width, height, displayRotationDegrees, cameraIntrinsics, values, ratio)
        } else {
            val vfov = ArCameraModel.cameraVerticalFovDeg(width, height, displayRotationDegrees, cameraIntrinsics).coerceIn(45.0, 80.0)
            ArCameraModel.virtual(width, height, displayRotationDegrees, vfov, zoomFactor.toDouble().coerceIn(0.5, 12.0))
        }
        val frozen = demoSnapshot
        val frozenAttitude = demoAttitude
        val attitude = if (showcaseMotion && frozen != null && frozenAttitude != null &&
            demoScene == com.alijafari.red.astronomy.ui.demo.ShowcaseScene.TIME) {
            val delta = com.alijafari.red.astronomy.ui.demo.ArDemoMotion.simulatedDeltaMs(
                showcaseElapsed.doubleValue, demoReverse, demoStartMs
            )
            com.alijafari.red.astronomy.ui.demo.ArDemoMotion.cameraInSnapshotFrame(
                frozen.frame.enuFromTod, frozenAttitude, delta
            )
        } else if (frozen != null && frozenAttitude != null &&
            demoScene == com.alijafari.red.astronomy.ui.demo.ShowcaseScene.TIME) frozenAttitude
        else currentAttitude(showcaseMotion)
        model.setAttitude(attitude)
        return model
    }

    val composeCameraModel = if (arViewportSize.width > 0 && arViewportSize.height > 0) {
        buildCameraModel(arViewportSize.width.toFloat(), arViewportSize.height.toFloat())
    } else null
    val latestPixelsPerDegree by rememberUpdatedState(composeCameraModel?.pixelsPerDegree() ?: 30.0)

    // Finder: live apparent place of the target, guidance through the projection (roll-correct).
    var finderArrived by remember { mutableStateOf(false) }
    val finderData = run {
        val target = selectedTarget ?: return@run null
        val cam = composeCameraModel ?: return@run null
        val placed = placementOf(target) ?: return@run null
        ArScreenSupport.finder(target, placed, cam, finderArrived)
    }
    LaunchedEffect(finderData?.isArrived) {
        val arrived = finderData?.isArrived == true
        finderArrived = arrived
        if (arrived && !hasVibratedForArrival) {
            hasVibratedForArrival = true
            triggerAlignmentHaptic(300L)
        } else if (!arrived) {
            hasVibratedForArrival = false
        }
    }

    // Focus Mode Smart Panel State
    var activeExpandedPanel by remember { mutableStateOf<ArExpandedPanel?>(null) }
    // AR Object Visibility Filters Persistence
    val prefs = arPrefs
    var filterStars by remember { mutableStateOf(prefs.getBoolean("filter_stars", true)) }
    var filterUnnamedStars by remember { mutableStateOf(prefs.getBoolean("filter_unnamed_stars", true)) }
    var filterConstellations by remember { mutableStateOf(prefs.getBoolean("filter_constellations", true)) }
    var filterPlanets by remember { mutableStateOf(prefs.getBoolean("filter_planets", true)) }
    var filterMoons by remember { mutableStateOf(prefs.getBoolean("filter_moons", true)) }
    var filterSun by remember { mutableStateOf(prefs.getBoolean("filter_sun", true)) }
    var filterDeepSky by remember { mutableStateOf(prefs.getBoolean("filter_deepsky", true)) }
    var filterSatellites by remember { mutableStateOf(prefs.getBoolean("filter_satellites", true)) }
    var filterMeteorShowers by remember { mutableStateOf(prefs.getBoolean("filter_meteor_showers", true)) }
    var filterObjectNames by remember { mutableStateOf(prefs.getBoolean("filter_object_names", false)) }
    // Satellite sub-filters mirror the Satellites screen's globe layers; the master satellites chip
    // above still gates all of them at once.
    var arSatelliteFamilies by remember {
        mutableStateOf(
            prefs.getStringSet("filter_sat_families", null)
                ?.mapNotNull { runCatching { ArSatelliteFamily.valueOf(it) }.getOrNull() }
                ?.toSet()
                ?.takeIf { it.isNotEmpty() }
                ?: ArSatelliteFamily.ALL
        )
    }

    fun updateFilter(key: String, value: Boolean, setter: (Boolean) -> Unit) {
        setter(value)
        prefs.edit().putBoolean(key, value).apply()
    }

    fun toggleSatelliteFamily(family: ArSatelliteFamily) {
        arSatelliteFamilies = if (family in arSatelliteFamilies) arSatelliteFamilies - family else arSatelliteFamilies + family
        prefs.edit().putStringSet("filter_sat_families", arSatelliteFamilies.map { it.name }.toSet()).apply()
    }

    fun setAllFilters(value: Boolean) {
        filterStars = value
        filterUnnamedStars = value
        filterConstellations = value
        filterPlanets = value
        filterMoons = value
        filterSun = value
        filterDeepSky = value
        filterSatellites = value
        filterMeteorShowers = value
        filterObjectNames = value
        if (value) arSatelliteFamilies = ArSatelliteFamily.ALL
        prefs.edit()
            .putBoolean("filter_stars", value)
            .putBoolean("filter_unnamed_stars", value)
            .putBoolean("filter_constellations", value)
            .putBoolean("filter_planets", value)
            .putBoolean("filter_moons", value)
            .putBoolean("filter_sun", value)
            .putBoolean("filter_deepsky", value)
            .putBoolean("filter_satellites", value)
            .putBoolean("filter_meteor_showers", value)
            .putBoolean("filter_object_names", value)
            .putStringSet("filter_sat_families", arSatelliteFamilies.map { it.name }.toSet())
            .apply()
    }

    val currentDensity = LocalDensity.current.density
    val isAlignmentModeState by rememberUpdatedState(isAlignmentMode)

    // AR Info Card Object State & Auto-Dismiss Timer
    var tappedObject by remember { mutableStateOf<CelestialObject?>(null) }
    var expandedLabelCluster by remember { mutableStateOf<List<CelestialObject>>(emptyList()) }

    LaunchedEffect(tappedObject) {
        if (tappedObject != null) {
            delay(8000L)
            tappedObject = null
        }
    }

    // Active Orbit Object (Target or tapped object)
    val activeOrbitObject = selectedTarget ?: tappedObject

    // Path of the active object (apparent, for this observer), computed in the background.
    var orbitPaths by remember { mutableStateOf(Pair(emptyList<CoordinateEngine.Horizontal>(), emptyList<CoordinateEngine.Horizontal>())) }
    LaunchedEffect(activeOrbitObject?.id,
        if (demoScene == com.alijafari.red.astronomy.ui.demo.ShowcaseScene.TIME) 0L else activeTimeMs / 60_000L,
        observerGridKey, demoScene) {
        if (demoScene == com.alijafari.red.astronomy.ui.demo.ShowcaseScene.TIME) return@LaunchedEffect
        val target = activeOrbitObject
        if (target == null) {
            orbitPaths = Pair(emptyList(), emptyList())
        } else {
            val obs = observerForSky
            val t = activeTimeMs
            val stars = starCatalog
            orbitPaths = withContext(Dispatchers.Default) {
                arBackground("Path of ${target.id}") { ArScreenSupport.path(target, t, obs, stars) }
            } ?: Pair(emptyList(), emptyList())
        }
    }
    val (orbitPastPoints, orbitFuturePoints) = orbitPaths

    // Auto-Hide AR UI State & 5-second Inactivity Timer
    var isControlsVisible by remember { mutableStateOf(true) }
    var lastInteractionTimeMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val resetControlsTimer = remember {
        {
            lastInteractionTimeMs = System.currentTimeMillis()
            if (!isControlsVisible) {
                isControlsVisible = true
            }
        }
    }

    LaunchedEffect(lastInteractionTimeMs, activeExpandedPanel, isSearchFocused, selectedTarget, tappedObject, isAlignmentMode) {
        // A typed query that the user has collapsed must not keep the HUD awake forever; only an
        // actually focused search field (keyboard open) should hold it visible.
        if (activeExpandedPanel != null || isSearchFocused || tappedObject != null || isAlignmentMode) {
            isControlsVisible = true
            return@LaunchedEffect
        }
        delay(5000L)
        isControlsVisible = false
    }

    val controlsAlpha by animateFloatAsState(
        targetValue = if (isControlsVisible) 1.0f else 0.0f,
        animationSpec = tween(durationMillis = 400),
        label = "ControlsAlpha"
    )

    // The GL sky (camera off) and its availability.
    var glSkyReady by remember { mutableStateOf(false) }
    var glSkyFailed by remember { mutableStateOf(false) }
    var glSkyView by remember { mutableStateOf<ArSkyGlView?>(null) }
    val showSimulatedSky = !cameraLive

    // The demo uses the already-selected observer and a stable virtual camera. Wait for the star
    // catalogue, one coherent sky snapshot and the GL sky (or its fallback) before playback.
    LaunchedEffect(demoScene) {
        if (demoScene == com.alijafari.red.astronomy.ui.demo.ShowcaseScene.TIME) {
            val previousPanel = activeExpandedPanel
            val previousCamera = isCameraEnabled
            val previousAlignment = isAlignmentMode
            try {
                isAlignmentMode = false
                demoAttitude = currentAttitude().copyOf()
                demoReverse = timeMachineState.isReverse
                isCameraEnabled = false
                activeExpandedPanel = ArExpandedPanel.TIME_MACHINE
                snapshotFlow {
                    starCatalogLoaded && skySnapshot != null && skyLighting != null &&
                        (starCatalog == null || skySnapshot?.stars === starCatalog) &&
                        !isCameraEnabled && (glSkyReady || glSkyFailed)
                }.first { it }
                val snapshot = skySnapshot ?: return@LaunchedEffect
                demoSnapshot = snapshot
                demoLighting = skyLighting
                demoSatellites = arSatellites
                demoStartMs = snapshot.timeMs
                showcaseElapsed.doubleValue = 0.0
                withFrameNanos { }
                com.alijafari.red.astronomy.ui.demo.Showcase.ready = true
                kotlinx.coroutines.awaitCancellation()
            } finally {
                demoSnapshot = null
                demoLighting = null
                demoSatellites = emptyList()
                demoAttitude = null
                isCameraEnabled = previousCamera
                isAlignmentMode = previousAlignment
                activeExpandedPanel = previousPanel
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { arViewportSize = it }
            .drawWithContent {
                drawContent()
                if (nightVision) {
                    // Night vision: everything (camera included) through a deep red filter. This is
                    // the one literal left on the screen on purpose — it is a photographic filter over
                    // the sensor image, not a piece of chrome, so it must not follow the theme.
                    drawRect(color = Color(0xFFFF1E1E), blendMode = BlendMode.Multiply)
                }
            }
            .pointerInput(cameraLive) {
                detectTransformGestures { _, _, zoom, _ ->
                    if (zoom != 1.0f) {
                        val range = if (cameraLive) {
                            boundCamera?.cameraInfo?.zoomState?.value?.let { it.minZoomRatio to it.maxZoomRatio } ?: (1f to 4f)
                        } else {
                            0.5f to 12f
                        }
                        zoomFactor = (zoomFactor * zoom).coerceIn(range.first, range.second)
                    }
                }
            }
            .pointerInput(isSensorActive) {
                if (!isSensorActive) {
                    // "Grab the sky": the drag moves the sky by exactly the angle under the finger.
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val ppd = latestPixelsPerDegree.coerceAtLeast(1.0)
                        val cosAlt = cos(Math.toRadians(manualPitchOffset)).coerceAtLeast(0.2)
                        manualAzimuthOffset = (manualAzimuthOffset - dragAmount.x / ppd / cosAlt) % 360.0
                        if (manualAzimuthOffset < 0) manualAzimuthOffset += 360.0
                        manualPitchOffset = (manualPitchOffset + dragAmount.y / ppd).coerceIn(-89.0, 89.0)
                    }
                }
            }
            .testTag("compass_ar_screen")
    ) {
        // Layer 0: simulated sky when the camera feed is not showing (physically based GL sky with the
        // Milky Way; a Canvas gradient from the same model if GL is unavailable).
        if (showSimulatedSky) {
            val lighting = skyLighting
            if (lighting != null && (!glSkyReady || glSkyFailed)) {
                SimulatedSkyFallback(lighting = lighting, cameraModel = composeCameraModel)
            }
            if (!glSkyFailed) {
                AndroidView(
                    factory = { ctx ->
                        ArSkyGlView(ctx).also { view ->
                            view.onStatusChanged = { ok ->
                                if (ok) glSkyReady = true else glSkyFailed = true
                            }
                            glSkyView = view
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                    onRelease = { view ->
                        view.release()
                        if (glSkyView === view) glSkyView = null
                        glSkyReady = false
                    }
                )
            }
        }

        // Layer 1: Live Camera Feed (removed after a bind failure so the simulated sky shows instead of
        // a black preview; switching the camera off and on retries).
        if (hasCameraPermission && isCameraEnabled && !cameraBindFailed) {
            AndroidView(
                factory = { ctx ->
                    val previewView = PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        // TextureView-backed so that the night-vision filter also tints the preview.
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                        // Transparent until the first camera frame: the simulated sky stays visible.
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    }
                    previewViewInstance = previewView
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener({
                        // The view may already have left the composition (fast camera toggle).
                        if (previewView.getTag(R.id.ar_camera_released_tag) == true) return@addListener
                        try {
                            val cameraProvider = cameraProviderFuture.get()
                            val bound = ArCameraBinder.bind(cameraProvider, lifecycleOwner, previewView)
                            cameraProviderRef = cameraProvider
                            cameraIntrinsics = bound.intrinsics
                            boundCamera = bound.camera
                            cameraBindFailed = false
                            cameraStreaming = true
                        } catch (e: Exception) {
                            cameraBindFailed = true
                            cameraStreaming = false
                            boundCamera = null
                            e.printStackTrace()
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    previewView
                },
                modifier = Modifier.fillMaxSize(),
                onRelease = { view ->
                    // Close the camera when the feed is switched off or the screen is left.
                    view.setTag(R.id.ar_camera_released_tag, true)
                    try {
                        cameraProviderRef?.unbindAll()
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                    cameraProviderRef = null
                    boundCamera = null
                    cameraStreaming = false
                    if (previewViewInstance === view) previewViewInstance = null
                }
            )
        }

        // Layer 2: AR Celestial Overlay Canvas
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            resetControlsTimer()
                            tryAwaitRelease()
                        },
                        onTap = alignmentTap@{ touchOffset ->
                            resetControlsTimer()
                            // In AlignmentMode the sky is hidden: taps must not select objects
                            if (isAlignmentModeState) return@alignmentTap
                            if (activeExpandedPanel != null) {
                                activeExpandedPanel = null
                            }
                            // Hit-test exactly what was drawn in the last frame.
                            val items = overlayState.items.toList()
                            val tapRadius = 28f * currentDensity
                            var best: ArDrawnItem? = null
                            var bestScore = Double.MAX_VALUE
                            for (item in items) {
                                val d = hypot((touchOffset.x - item.x).toDouble(), (touchOffset.y - item.y).toDouble())
                                if (d > tapRadius + item.radiusPx) continue
                                val score = d + item.priority * 1.5
                                if (score < bestScore) { bestScore = score; best = item }
                            }
                            val crowd = items.filter {
                                hypot((touchOffset.x - it.x).toDouble(), (touchOffset.y - it.y).toDouble()) <= tapRadius
                            }
                            if (crowd.size >= 3 && best != null && best.radiusPx < tapRadius) {
                                expandedLabelCluster = crowd.sortedBy { it.priority }.map { it.obj }.distinctBy { it.id }
                                tappedObject = null
                            } else {
                                tappedObject = best?.obj
                            }
                        }
                    )
                }
        ) {
            val canvasWidth = size.width
            val canvasHeight = size.height
            if (canvasWidth <= 0f || canvasHeight <= 0f) return@Canvas

            val centerX = canvasWidth / 2f
            val centerY = canvasHeight / 2f

            // Guided 1-Point Alignment: clear sightline — hide all projected sky graphics.
            if (isAlignmentMode) return@Canvas

            val snap = demoSnapshot ?: skySnapshot
            val frameLighting = if (demoSnapshot != null) demoLighting else skyLighting
            val frameSatellites = if (demoSnapshot != null) demoSatellites else arSatellites
            val cam = buildCameraModel(canvasWidth, canvasHeight, showcaseMotion = true)
            val horizonCam = if (demoSnapshot != null) buildCameraModel(canvasWidth, canvasHeight) else cam

            // Feed the GL sky with exactly the same virtual camera.
            val glView = glSkyView
            if (showSimulatedSky && glView != null && snap != null) {
                val lighting = frameLighting
                if (lighting != null) glView.updateLighting(lighting)
                val c2e = horizonCam.cameraToEnuMatrix()
                val snapshotToGcrs = M3.transpose(snap.frame.enuFromGcrs)
                val e2g = if (demoSnapshot != null) {
                    val delta = com.alijafari.red.astronomy.ui.demo.ArDemoMotion.simulatedDeltaMs(
                        showcaseElapsed.doubleValue, demoReverse, demoStartMs
                    )
                    val inverseRotation = com.alijafari.red.astronomy.ui.demo.ArDemoMotion.inverseSkyRotation(
                        snap.frame.enuFromTod, delta
                    )
                    M3.mul(snapshotToGcrs, inverseRotation)
                } else snapshotToGcrs
                glView.updateFrame(
                    ArSkyGlFrame(
                        camToEnu = FloatArray(9) { c2e[it].toFloat() },
                        enuToGcrs = FloatArray(9) { e2g[it].toFloat() },
                        focalPx = cam.focalLengthViewPx().toFloat(),
                        viewWidth = canvasWidth.toInt(),
                        viewHeight = canvasHeight.toInt(),
                        refractionScale = ArScreenSupport.refractionScale(snap.frame.observer)
                    )
                )
            }

            if (snap != null) {
                ArSkyOverlay.draw(
                    scope = this,
                    state = overlayState,
                    snapshot = snap,
                    lighting = frameLighting,
                    camera = cam,
                    catalogue = allCatalog,
                    satellites = frameSatellites,
                    glyphs = glyphCache,
                    opts = ArOverlayOptions(
                        cameraMode = cameraLive,
                        zoom = if (cameraLive) (boundCamera?.cameraInfo?.zoomState?.value?.zoomRatio?.toDouble() ?: 1.0) else zoomFactor.toDouble(),
                        density = density,
                        showStars = filterStars,
                        showUnnamedStars = filterUnnamedStars,
                        showConstellations = filterConstellations,
                        showPlanets = filterPlanets,
                        showMoon = filterMoons,
                        showSun = filterSun,
                        showDeepSky = filterDeepSky,
                        showSatellites = filterSatellites,
                        satelliteFamilies = arSatelliteFamilies,
                        showMeteors = filterMeteorShowers,
                        showNames = filterObjectNames,
                        isFa = isFa,
                        timeMs = System.currentTimeMillis(),
                        selectedId = selectedTarget?.id,
                        accent = accent,
                        isLiveTime = (timeMachineState.mode == TimeMachineMode.LIVE)
                    ),
                    textMeasurer = textMeasurer,
                    fontFamily = canvasFontFamily,
                    aimRadiusPx = 24f * density,
                    horizonCamera = horizonCam
                )

                // Path of the active object: solid = past, dashed = future.
                if (activeOrbitObject != null) {
                    fun pathOf(points: List<CoordinateEngine.Horizontal>): Path? {
                        val path = Path()
                        var first = true
                        val p = FloatArray(2)
                        for (pt in points) {
                            val e = ArSkyFrame.enuFromAltAz(pt.altitudeDeg, pt.azimuthDeg)
                            if (!cam.project(e[0], e[1], e[2], p)) { first = true; continue }
                            if (p[0] !in -600f..(canvasWidth + 600f) || p[1] !in -600f..(canvasHeight + 600f)) { first = true; continue }
                            if (first) { path.moveTo(p[0], p[1]); first = false } else path.lineTo(p[0], p[1])
                        }
                        return path
                    }
                    pathOf(orbitPastPoints)?.let {
                        drawPath(path = it, color = accent.copy(alpha = 0.8f), style = Stroke(width = 2.2f * density))
                    }
                    pathOf(orbitFuturePoints)?.let {
                        drawPath(
                            path = it,
                            color = accent.copy(alpha = 0.8f),
                            style = Stroke(width = 2.2f * density, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f * density, 8f * density), 0f))
                        )
                    }
                }
            }

            // Centre reticle (its inner ring is also the aim radius used above).
            val ring = 24f * density
            drawCircle(color = accent, radius = ring, center = Offset(centerX, centerY), style = Stroke(width = 1.8f * density))
            drawCircle(color = Color.White.copy(alpha = 0.3f), radius = ring * 1.7f, center = Offset(centerX, centerY), style = Stroke(width = 1f * density))
            val t0 = ring * 1.25f
            val t1 = ring * 0.72f
            drawLine(Color.White.copy(alpha = 0.85f), Offset(centerX - t0, centerY), Offset(centerX - t1, centerY), strokeWidth = 1.4f * density)
            drawLine(Color.White.copy(alpha = 0.85f), Offset(centerX + t1, centerY), Offset(centerX + t0, centerY), strokeWidth = 1.4f * density)
            drawLine(Color.White.copy(alpha = 0.85f), Offset(centerX, centerY - t0), Offset(centerX, centerY - t1), strokeWidth = 1.4f * density)
            drawLine(Color.White.copy(alpha = 0.85f), Offset(centerX, centerY + t1), Offset(centerX, centerY + t0), strokeWidth = 1.4f * density)
        }

        // No GPS status is overlaid on the canvas any more: locator accuracy / staleness belongs to
        // the Sensors & Telemetry page (the sensors pill), where the user can read it in context.

        if (isCameraPermanentlyDenied() && !userToggledCameraOff && !cameraBannerDismissed && !isAlignmentMode) {
            PermissionBlockedBanner(
                text = stringResource(R.string.ar_camera_unavailable_banner),
                actionText = stringResource(R.string.ar_open_settings),
                onDismiss = { cameraBannerDismissed = true },
                onOpenSettings = {
                    val uri = Uri.fromParts("package", context.packageName, null)
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri)
                    context.startActivity(intent)
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsAndCutoutPadding()
                    .padding(top = 136.dp, start = 16.dp, end = 16.dp)
            )
        }

        if (magneticInterferenceDetected && !isAlignmentMode) {
            MagneticInterferenceBanner(
                text = stringResource(R.string.ar_magnetic_interference),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsAndCutoutPadding()
                    .padding(top = if (isCameraPermanentlyDenied() && !cameraBannerDismissed) 206.dp else 136.dp, start = 16.dp, end = 16.dp)
            )
        }

        if (recalibrationDecision.shouldPrompt && !recalibrationPromptDismissedThisSession && !isAlignmentMode) {
            RecalibrationSuggestionBanner(
                title = stringResource(R.string.ar_recalibration_title),
                body = stringResource(R.string.ar_recalibration_body),
                action = stringResource(R.string.ar_recalibrate_action),
                onDismiss = { recalibrationPromptDismissedThisSession = true },
                onAction = {
                    recalibrationPromptDismissedThisSession = true
                    isAlignmentMode = true
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsAndCutoutPadding()
                    .padding(top = 176.dp, start = 16.dp, end = 16.dp)
            )
        }

        // Auto-Hide Restoration Pill
        AnimatedVisibility(
            visible = !isControlsVisible && !isAlignmentMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsAndCutoutPadding()
                .padding(top = 12.dp)
        ) {
            RedSurface(
                onClick = { resetControlsTimer() },
                shape = CircleShape,
                color = chrome.fill,
                border = BorderStroke(1.dp, chrome.accent.copy(alpha = 0.45f)),
                elevation = RedElevation.popover
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.TouchApp,
                        contentDescription = null,
                        tint = chrome.accent,
                        modifier = Modifier.size(RedIconSize.xs)
                    )
                    Text(
                        text = if (isFa) "لمس کنید تا ابزارها ظاهر شوند" else "Tap screen to show controls",
                        style = RedTypographyTokens.badge,
                        color = chrome.textPrimary
                    )
                }
            }
        }

        // Layer 3: Arrow-Guided Finder Overlay (When an object is selected, remains visible during auto-hide)
        (if (isAlignmentMode || demoSnapshot != null) null else finderData)?.let { finder ->
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(260.dp)
            ) {
                // Direction Arrow Canvas
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .rotate((finder.arrowAngleRad * 180f / PI.toFloat()))
                ) {
                    val w = size.width
                    val h = size.height
                    val cX = w / 2f
                    val cY = h / 2f

                    // Outer guidance progress ring
                    drawCircle(
                        color = accent.copy(alpha = 0.25f),
                        radius = 110f,
                        center = Offset(cX, cY),
                        style = Stroke(width = 6f)
                    )
                    drawArc(
                        color = accent,
                        startAngle = -90f,
                        sweepAngle = finder.proximityFraction * 360f,
                        useCenter = false,
                        topLeft = Offset(cX - 110f, cY - 110f),
                        size = Size(220f, 220f),
                        style = Stroke(width = 8f)
                    )

                    // Pointing Arrow Path
                    val arrowPath = Path().apply {
                        moveTo(cX, cY - 95f)
                        lineTo(cX + 20f, cY - 65f)
                        lineTo(cX + 8f, cY - 68f)
                        lineTo(cX + 8f, cY - 45f)
                        lineTo(cX - 8f, cY - 45f)
                        lineTo(cX - 8f, cY - 68f)
                        lineTo(cX - 20f, cY - 65f)
                        close()
                    }
                    drawPath(path = arrowPath, color = accent)
                }

                // Instruction & Distance Card floating below arrow
                RedSurface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = 60.dp),
                    shape = squircleShape(RedCornerRadius.window),
                    color = chrome.fill,
                    border = BorderStroke(1.dp, chrome.stroke),
                    elevation = RedElevation.popover
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isFa) finder.instructionFa else finder.instructionEn,
                            style = RedTypographyTokens.bodySecondary,
                            fontWeight = FontWeight.Bold,
                            color = RedTheme.colors.textPrimary
                        )
                        val distStr = String.format(Locale.US, "%.1f°", finder.totalAngularDistanceDeg)
                        Text(
                            text = if (isFa) "فاصله تا هدف: ${TimeEngine.formatPersianNumbers(distStr)}" else "Distance: $distStr",
                            style = RedTypographyTokens.badge,
                            color = RedTheme.colors.accentRed
                        )
                    }
                }
            }
        }

        // Layer 3.5: Floating Cancel Target Button (visible whenever a target is active at bottom-start, safely above the nav bar)
        if (selectedTarget != null && !isAlignmentMode) {
            RedSurface(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = 16.dp, bottom = 88.dp)
                    .testTag("ar_cancel_target_button"),
                onClick = {
                    selectedTarget = null
                    viewModel.clearTargetObject()
                },
                shape = squircleShape(RedCornerRadius.window),
                color = chrome.fill,
                border = BorderStroke(1.dp, chrome.danger.copy(alpha = 0.55f)),
                elevation = RedElevation.floating
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = if (isFa) "انصراف از ردیابی" else "Cancel Target",
                        tint = chrome.danger,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isFa) "انصراف از ردیابی" else "Cancel Target",
                        style = RedTypographyTokens.caption,
                        fontWeight = FontWeight.Bold,
                        color = chrome.textPrimary
                    )
                }
            }
        }

        if (timeMachineState.mode == TimeMachineMode.SIMULATION && !isAlignmentMode) {
            TimeMachineWatermark(
                label = stringResource(R.string.ar_time_machine_label),
                dateTime = TimeEngine.formatDateTime24h(
                    activeTimeMs,
                    uiState.calendarSystem,
                    isFa,
                    java.util.TimeZone.getTimeZone(uiState.userLocation.timezoneId)
                ),
                modifier = Modifier
                    .align(if (selectedTarget == null) Alignment.BottomStart else Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = if (selectedTarget == null) 88.dp else 128.dp
                    )
            )
        }

        // Layer 4: Floating Top Header Pill & Focus Mode Smart Pills
        // Hidden during Guided 1-Point Alignment (clear sightline, no touch interception).
        if (!isAlignmentMode) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsAndCutoutPadding()
                .padding(top = RedSpacing.xs, start = RedSpacing.md, end = RedSpacing.md)
                .fillMaxWidth()
                .graphicsLayer { alpha = controlsAlpha }
        ) {
            // FLOATING TOP HEADER PILL
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = RedSpacing.xs),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left Floating Pill: Back Button + AR Sky Title
                RedSurface(
                    shape = CircleShape,
                    color = chrome.fill,
                    border = BorderStroke(1.dp, chrome.stroke),
                    elevation = RedElevation.floating
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ChromeIconDisc(
                            icon = if (isFa) Icons.AutoMirrored.Filled.ArrowForward else Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (isFa) "بازگشت" else "Back",
                            onClick = { viewModel.selectTab(4) },
                            size = 34.dp,
                            testTag = "ar_back_button"
                        )
                        Text(
                            text = if (isFa) "آسمان AR" else "AR Sky",
                            style = RedTypographyTokens.bodyPrimary.copy(fontWeight = FontWeight.SemiBold),
                            color = chrome.textPrimary,
                            modifier = Modifier.padding(end = 10.dp)
                        )
                    }
                }

                // Right Floating Pill: Quick Tools (Night Vision + Calibrate)
                val isNightVision = nightVision
                RedSurface(
                    shape = CircleShape,
                    color = chrome.fill,
                    border = BorderStroke(1.dp, chrome.stroke),
                    elevation = RedElevation.floating
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        ChromeIconDisc(
                            icon = Icons.Default.NightsStay,
                            contentDescription = if (isFa) "دید در شب" else "Night vision",
                            onClick = {
                                // AR-local red night vision (the app-wide theme is left untouched).
                                nightVision = !nightVision
                                arPrefs.edit().putBoolean("ar_night_vision", nightVision).apply()
                            },
                            active = isNightVision,
                            size = 34.dp
                        )

                        ChromeIconDisc(
                            icon = Icons.Default.GpsFixed,
                            contentDescription = if (isFa) "هم‌ترازی" else "Align",
                            onClick = { isAlignmentMode = true },
                            size = 34.dp,
                            testTag = "open_alignment_mode_btn"
                        )
                    }
                }
            }

            // SMART FLOATING PILLS ROW
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Pill 1: Search
                ArSmartPill(
                    icon = Icons.Default.Search,
                    label = if (isFa) "جستجو" else "Search",
                    isActive = activeExpandedPanel == ArExpandedPanel.SEARCH,
                    isHighlighted = selectedTarget != null,
                    testTag = "ar_pill_search",
                    onClick = {
                        activeExpandedPanel = if (activeExpandedPanel == ArExpandedPanel.SEARCH) null else ArExpandedPanel.SEARCH
                    }
                )

                // Pill 2: Time Machine
                ArSmartPill(
                    icon = Icons.Default.Schedule,
                    label = if (isFa) "زمان" else "Time",
                    isActive = activeExpandedPanel == ArExpandedPanel.TIME_MACHINE,
                    isHighlighted = timeMachineState.mode == TimeMachineMode.SIMULATION,
                    testTag = "ar_pill_time",
                    onClick = {
                        activeExpandedPanel = if (activeExpandedPanel == ArExpandedPanel.TIME_MACHINE) null else ArExpandedPanel.TIME_MACHINE
                    }
                )

                // Pill 3: Object Filters
                ArSmartPill(
                    icon = Icons.Default.FilterList,
                    label = if (isFa) "فیلترها" else "Filters",
                    isActive = activeExpandedPanel == ArExpandedPanel.FILTERS,
                    isHighlighted = !(filterStars && filterUnnamedStars && filterConstellations && filterPlanets && filterMoons && filterSun && filterDeepSky && filterSatellites && filterMeteorShowers && filterObjectNames) || arSatelliteFamilies != ArSatelliteFamily.ALL,
                    testTag = "ar_pill_filters",
                    onClick = {
                        activeExpandedPanel = if (activeExpandedPanel == ArExpandedPanel.FILTERS) null else ArExpandedPanel.FILTERS
                    }
                )

                // Pill 4: Sensors / GPS
                ArSmartPill(
                    icon = Icons.Default.Sensors,
                    label = if (isFa) "حسگرها" else "Sensors",
                    isActive = activeExpandedPanel == ArExpandedPanel.SENSORS,
                    isHighlighted = !(isGpsActive && isSensorActive),
                    testTag = "ar_pill_sensors",
                    onClick = {
                        activeExpandedPanel = if (activeExpandedPanel == ArExpandedPanel.SENSORS) null else ArExpandedPanel.SENSORS
                    }
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // EXPANDED PANEL CONTAINER (Renders only ONE expanded panel at a time)
            AnimatedVisibility(
                visible = activeExpandedPanel != null,
                // The panel drops out of the pill row it belongs to: the height expands on the app's
                // curve and the content fades in behind it, so the row never jumps open.
                enter = fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                    expandVertically(
                        animationSpec = tween(300, easing = FastOutSlowInEasing),
                        expandFrom = Alignment.Top
                    ),
                exit = fadeOut(tween(140, easing = FastOutSlowInEasing)) +
                    shrinkVertically(
                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                        shrinkTowards = Alignment.Top
                    )
            ) {
                RedSurface(
                    shape = squircleShape(RedCornerRadius.xl),
                    color = chrome.fillStrong,
                    border = BorderStroke(1.dp, chrome.stroke),
                    elevation = RedElevation.floating,
                    modifier = Modifier
                        .fillMaxWidth()
                        // Keep the result list above the soft keyboard while typing a target name.
                        .then(if (activeExpandedPanel == ArExpandedPanel.SEARCH) Modifier.imePadding() else Modifier)
                ) {
                    when (activeExpandedPanel) {
                        ArExpandedPanel.SEARCH -> {
                            // Search Panel Content
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = "Search",
                                        tint = RedTheme.colors.accentRed,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    TextField(
                                        textStyle = TextStyle(fontFamily = LocalAppFontFamily.current),
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        placeholder = {
                                            Text(
                                                text = if (isFa) "جرم، ماهواره یا شماره NORAD (ماه، استارلینک، 25544...)" else "Target, satellite or NORAD (Moon, Starlink, 25544...)",
                                                style = RedTypographyTokens.bodyPrimary,
                                                color = RedTheme.colors.textSecondary
                                            )
                                        },
                                        singleLine = true,
                                        colors = TextFieldDefaults.colors(
                                            focusedContainerColor = Color.Transparent,
                                            unfocusedContainerColor = Color.Transparent,
                                            focusedIndicatorColor = Color.Transparent,
                                            unfocusedIndicatorColor = Color.Transparent,
                                            focusedTextColor = RedTheme.colors.textPrimary,
                                            unfocusedTextColor = RedTheme.colors.textPrimary
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .onFocusChanged { isSearchFocused = it.isFocused }
                                            .testTag("ar_search_input")
                                    )
                                    if (searchQuery.isNotEmpty()) {
                                        ChromeIconDisc(
                                            icon = Icons.Default.Clear,
                                            contentDescription = if (isFa) "پاک کردن" else "Clear",
                                            onClick = { searchQuery = "" },
                                            size = 30.dp,
                                            iconSize = RedIconSize.xs
                                        )
                                    }
                                }

                                // Active Target Chip Banner
                                selectedTarget?.let { target ->
                                    HorizontalDivider(color = chrome.stroke, thickness = 1.dp, modifier = Modifier.padding(vertical = 6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.GpsFixed,
                                                contentDescription = "Target",
                                                tint = accent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = if (isFa) "هدف قفل‌شده: ${target.nameFa}" else "Locked Target: ${target.nameEn}",
                                                style = RedTypographyTokens.bodySecondary,
                                                fontWeight = FontWeight.Bold,
                                                color = accent
                                            )
                                        }
                                        ChromeTextAction(
                                            text = if (isFa) "حذف هدف" else "Clear Target",
                                            onClick = { selectedTarget = null },
                                            tint = chrome.textSecondary
                                        )
                                    }
                                }

                                // Search Results or Quick Suggestions
                                if (searchResults.isNotEmpty()) {
                                    ChromeDivider(modifier = Modifier.padding(vertical = 6.dp))
                                    LazyColumn(modifier = Modifier.heightIn(max = 200.dp).fillMaxWidth()) {
                                        items(searchResults) { result ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("ar_search_result_${result.celestialObject.id}")
                                                    .clickable {
                                                        selectedTarget = result.celestialObject
                                                        hasVibratedForArrival = false
                                                        searchQuery = ""
                                                        activeExpandedPanel = null // Collapse panel on target select
                                                    }
                                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column {
                                                    Text(
                                                        text = if (isFa) result.celestialObject.nameFa else result.celestialObject.nameEn,
                                                        style = RedTypographyTokens.bodyPrimary,
                                                        fontWeight = FontWeight.Bold,
                                                        color = RedTheme.colors.textPrimary
                                                    )
                                                    Text(
                                                        text = if (isFa) result.celestialObject.constellationFa else result.celestialObject.constellationEn,
                                                        style = RedTypographyTokens.badge,
                                                        color = RedTheme.colors.textSecondary
                                                    )
                                                }
                                                RedSurface(
                                                    shape = squircleShape(RedCornerRadius.sm),
                                                    color = if (result.isVisibleNow) chrome.success.copy(alpha = 0.18f) else RedTheme.colors.surfaceGrouped,
                                                    border = BorderStroke(1.dp, if (result.isVisibleNow) chrome.success.copy(alpha = 0.7f) else chrome.stroke),
                                                    elevation = RedElevation.none
                                                ) {
                                                    Text(
                                                        text = if (isFa) result.statusFa else result.statusEn,
                                                        style = RedTypographyTokens.badge,
                                                        color = if (result.isVisibleNow) chrome.success else chrome.textSecondary,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    ChromeDivider(modifier = Modifier.padding(vertical = 6.dp))
                                    Text(
                                        text = if (isFa) "پیشنهادهای سریع:" else "Quick Suggestions:",
                                        style = RedTypographyTokens.badge,
                                        color = RedTheme.colors.textSecondary,
                                        modifier = Modifier.padding(bottom = 6.dp)
                                    )
                                    val quickSuggestions = listOf(
                                        stringResource(R.string.ar_quick_moon),
                                        stringResource(R.string.ar_quick_sun),
                                        stringResource(R.string.ar_quick_mars),
                                        stringResource(R.string.ar_quick_venus),
                                        stringResource(R.string.ar_quick_jupiter),
                                        stringResource(R.string.ar_quick_saturn),
                                        stringResource(R.string.ar_quick_sirius),
                                        stringResource(R.string.ar_quick_andromeda),
                                        stringResource(R.string.ar_quick_orion),
                                        stringResource(R.string.ar_quick_iss)
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(quickSuggestions) { sug ->
                                            ChromeToggleChip(
                                                label = sug,
                                                selected = false,
                                                onClick = { searchQuery = sug }
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (isFa) "ماهواره‌ها:" else "Satellites:",
                                        style = RedTypographyTokens.badge,
                                        color = RedTheme.colors.textSecondary,
                                        modifier = Modifier.padding(top = 6.dp, bottom = 6.dp)
                                    )
                                    val satelliteSuggestions = if (isFa) {
                                        listOf("استارلینک", "هابل", "تیانگونگ", "ایستگاه فضایی", "25544")
                                    } else {
                                        listOf("Starlink", "Hubble", "Tiangong", "ISS", "25544")
                                    }
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.testTag("ar_satellite_suggestions")
                                    ) {
                                        items(satelliteSuggestions) { sug ->
                                            ChromeToggleChip(
                                                label = sug,
                                                selected = false,
                                                onClick = { searchQuery = sug }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        ArExpandedPanel.TIME_MACHINE -> {
                            // Time Machine Controls Panel Content
                            TimeMachineControlBar(
                                state = timeMachineState,
                                isFa = isFa,
                                calendarSystem = uiState.calendarSystem,
                                userOccasions = uiState.userOccasions,
                                onSaveOccasion = { id, title, timestampMs, cb ->
                                    viewModel.saveUserOccasion(id, title, timestampMs, cb)
                                },
                                onDeleteOccasion = { id ->
                                    viewModel.deleteUserOccasion(id)
                                },
                                onSimulatedTimeChange = { timeMs, eventName, isBirthday ->
                                    viewModel.setSimulatedTime(timeMs, eventName, isBirthday)
                                },
                                onModeChange = { mode -> viewModel.setTimeMachineMode(mode) },
                                onTogglePlay = { viewModel.toggleTimeMachinePlaying() },
                                onSpeedChange = { speed -> viewModel.setTimeMachineSpeed(speed) },
                                onToggleReverse = { viewModel.toggleTimeMachineReverse() },
                                onToggleExpanded = { viewModel.toggleTimeMachineExpanded() },
                                onReturnToLive = { handleReturnToLive() }
                            )
                        }

                        ArExpandedPanel.FILTERS -> {
                            // Sky Object Visibility Filters Panel Content
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isFa) "فیلترهای نمایش اجرام آسمان" else "Sky Object Visibility",
                                        style = RedTypographyTokens.sectionTitle,
                                        fontWeight = FontWeight.Bold,
                                        color = RedTheme.colors.textPrimary
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        ChromeTextAction(
                                            text = if (isFa) "نمایش همه" else "Show All",
                                            onClick = { setAllFilters(true) }
                                        )
                                        ChromeTextAction(
                                            text = if (isFa) "پنهان همه" else "Hide All",
                                            onClick = { setAllFilters(false) },
                                            tint = chrome.textSecondary
                                        )
                                    }
                                }

                                ChromeDivider()

                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    item {
                                        ChromeToggleChip(
                                            label = if (isFa) "نام اجرام" else "Object Names",
                                            selected = filterObjectNames,
                                            onClick = { updateFilter("filter_object_names", !filterObjectNames) { filterObjectNames = it } }
                                        )
                                    }
                                    item {
                                        ChromeToggleChip(
                                            label = if (isFa) "ستارگان" else "Stars",
                                            selected = filterStars,
                                            onClick = { updateFilter("filter_stars", !filterStars) { filterStars = it } }
                                        )
                                    }
                                    item {
                                        ChromeToggleChip(
                                            label = if (isFa) "✦ ستارگان بی‌نام" else "✦ Unnamed Stars",
                                            selected = filterUnnamedStars,
                                            onClick = { updateFilter("filter_unnamed_stars", !filterUnnamedStars) { filterUnnamedStars = it } }
                                        )
                                    }
                                    item {
                                        ChromeToggleChip(
                                            label = if (isFa) "صور فلکی" else "Constellations",
                                            selected = filterConstellations,
                                            onClick = { updateFilter("filter_constellations", !filterConstellations) { filterConstellations = it } }
                                        )
                                    }
                                    item {
                                        ChromeToggleChip(
                                            label = if (isFa) "سیارات" else "Planets",
                                            selected = filterPlanets,
                                            onClick = { updateFilter("filter_planets", !filterPlanets) { filterPlanets = it } }
                                        )
                                    }
                                    item {
                                        ChromeToggleChip(
                                            label = if (isFa) "ماه" else "Moon",
                                            selected = filterMoons,
                                            onClick = { updateFilter("filter_moons", !filterMoons) { filterMoons = it } }
                                        )
                                    }
                                    item {
                                        ChromeToggleChip(
                                            label = if (isFa) "خورشید" else "Sun",
                                            selected = filterSun,
                                            onClick = { updateFilter("filter_sun", !filterSun) { filterSun = it } }
                                        )
                                    }
                                    item {
                                        ChromeToggleChip(
                                            label = if (isFa) "اعماق فضا" else "Deep Sky",
                                            selected = filterDeepSky,
                                            onClick = { updateFilter("filter_deepsky", !filterDeepSky) { filterDeepSky = it } }
                                        )
                                    }
                                    item {
                                        ChromeToggleChip(
                                            label = if (isFa) "ماهواره‌ها" else "Satellites",
                                            selected = filterSatellites,
                                            onClick = { updateFilter("filter_satellites", !filterSatellites) { filterSatellites = it } }
                                        )
                                    }
                                    item {
                                        ChromeToggleChip(
                                            label = if (isFa) "بارش‌های شهابی" else "Meteor Showers",
                                            selected = filterMeteorShowers,
                                            onClick = { updateFilter("filter_meteor_showers", !filterMeteorShowers) { filterMeteorShowers = it } }
                                        )
                                    }
                                }

                                ChromeDivider()

                                Text(
                                    text = if (isFa) "گروه‌های ماهواره" else "Satellite groups",
                                    style = RedTypographyTokens.badge,
                                    color = RedTheme.colors.textSecondary
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("ar_satellite_family_filters")
                                ) {
                                    items(ArSatelliteFamily.entries) { family ->
                                        ChromeToggleChip(
                                            label = if (isFa) family.labelFa else family.labelEn,
                                            selected = family in arSatelliteFamilies,
                                            onClick = { toggleSatelliteFamily(family) }
                                        )
                                    }
                                }

                            }
                        }

                        ArExpandedPanel.SENSORS -> {
                            // Sensors & GPS Control Panel Content
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = if (isFa) "مدیریت حسگرها و موقعیت‌یاب" else "Sensors & Telemetry Control",
                                    style = RedTypographyTokens.sectionTitle,
                                    fontWeight = FontWeight.Bold,
                                    color = RedTheme.colors.textPrimary
                                )

                                // Sensor Toggles Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // GPS Toggle
                                    ChromeToggleChip(
                                        label = if (isFa) "GPS دائم" else "Live GPS",
                                        selected = isGpsActive,
                                        icon = if (isGpsActive) Icons.Default.GpsFixed else Icons.Default.GpsOff,
                                        onClick = {
                                            if (!hasLocationPermission) {
                                                locationPermissionLauncher.launch(
                                                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                                                )
                                            } else {
                                                isGpsActive = !isGpsActive
                                            }
                                        }
                                    )

                                    // Sensors Toggle
                                    ChromeToggleChip(
                                        label = if (isFa) "ژیروسکوپ / قطب‌نما" else "Sensor Fusion",
                                        selected = isSensorActive,
                                        icon = if (isSensorActive) Icons.Default.Sensors else Icons.Default.SensorsOff,
                                        onClick = { isSensorActive = !isSensorActive }
                                    )

                                    // Camera Toggle
                                    ChromeToggleChip(
                                        label = if (isFa) "دوربین AR" else "Camera Feed",
                                        selected = isCameraEnabled,
                                        icon = if (isCameraEnabled) Icons.Default.Videocam else Icons.Default.VideocamOff,
                                        onClick = {
                                            if (!hasCameraPermission) {
                                                permissionLauncher.launch(Manifest.permission.CAMERA)
                                            } else {
                                                val turningOff = isCameraEnabled
                                                isCameraEnabled = !isCameraEnabled
                                                userToggledCameraOff = turningOff
                                                if (turningOff) cameraStreaming = false
                                            }
                                        }
                                    )
                                }

                                // Operational Status Summary Card
                                var showDetailsAccordion by remember { mutableStateOf(false) }
                                val overallColor = arHealthColor(overallHealth.level, chrome)

                                RedSurface(
                                    shape = squircleShape(RedCornerRadius.window),
                                    color = overallColor.copy(alpha = if (chrome.isDark) 0.14f else 0.10f),
                                    border = BorderStroke(1.dp, overallColor.copy(alpha = 0.40f)),
                                    modifier = Modifier.fillMaxWidth(),
                                    elevation = RedElevation.none,
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(
                                                    imageVector = when (overallHealth.level) {
                                                        ArHealthLevel.GREEN -> Icons.Default.VerifiedUser
                                                        ArHealthLevel.AMBER -> Icons.Default.WarningAmber
                                                        ArHealthLevel.RED -> Icons.Default.ErrorOutline
                                                        ArHealthLevel.GRAY -> Icons.Default.PowerSettingsNew
                                                    },
                                                    contentDescription = "Status",
                                                    tint = overallColor,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Column {
                                                    Text(
                                                        text = if (isFa) overallHealth.titleFa else overallHealth.titleEn,
                                                        style = RedTypographyTokens.bodyPrimary,
                                                        fontWeight = FontWeight.Bold,
                                                        color = overallColor
                                                    )
                                                    Text(
                                                        text = if (isFa) {
                                                            "GPS: ${gpsHealth.titleFa} • سنسور: ${sensorHealth.titleFa} • دوربین: ${cameraHealth.titleFa}"
                                                        } else {
                                                            "GPS: ${gpsHealth.titleEn} • Sensors: ${sensorHealth.titleEn} • Camera: ${cameraHealth.titleEn}"
                                                        },
                                                        style = RedTypographyTokens.badge,
                                                        color = RedTheme.colors.textSecondary
                                                    )
                                                }
                                            }

                                            ChromeTextAction(
                                                text = if (showDetailsAccordion) (if (isFa) "بستن جزئیات" else "Hide Details")
                                                else (if (isFa) "جزئیات تلمتری" else "Telemetry"),
                                                onClick = { showDetailsAccordion = !showDetailsAccordion }
                                            )
                                        }

                                        // Locator status is read here, not on the canvas. It stays outside the telemetry
                                        // accordion because a missing live fix changes how the whole panel should be
                                        // interpreted, and it is the one health item people actually act on.
                                        TelemetryDetailRow(if (isFa) "موقعیت‌یاب" else "GPS", gpsHealth, isFa)

                                        if (showDetailsAccordion) {
                                            HorizontalDivider(color = overallColor.copy(alpha = 0.3f), thickness = 0.5.dp)
                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                TelemetryDetailRow(if (isFa) "حسگر" else "Sensors", sensorHealth, isFa)
                                                TelemetryDetailRow(if (isFa) "دوربین" else "Camera", cameraHealth, isFa)
                                                Text(
                                                    text = if (isFa) "• موقعیت: ${TimeEngine.formatPersianNumbers(String.format(Locale.US, "%.4f°", observerLat))}, ${TimeEngine.formatPersianNumbers(String.format(Locale.US, "%.4f°", observerLon))} • ${TimeEngine.formatPersianNumbers(String.format(Locale.US, "%.0f", observerHeightM))} متر"
                                                    else "• Location: ${String.format(Locale.US, "%.4f°", observerLat)}, ${String.format(Locale.US, "%.4f°", observerLon)} • ${String.format(Locale.US, "%.0f", observerHeightM)} m",
                                                    style = RedTypographyTokens.badge,
                                                    color = RedTheme.colors.textPrimary
                                                )
                                                ArLiveSensorLines(sensorStatus, atmosphereReading, isFa)
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = if (isFa) "• وضعیت کالیبراسیون سنسور: ${calibrationLabel(calibrationState, true)}" else "• Sensor Calibration: ${calibrationLabel(calibrationState, false)}",
                                                        style = RedTypographyTokens.badge,
                                                        color = RedTheme.colors.textPrimary
                                                    )
                                                    ChromeTextAction(
                                                        text = if (isFa) "راهنمای شکل ۸" else "Figure-8 Guide",
                                                        onClick = { showManualSensorPrompt = true }
                                                    )
                                                }
                                                if (arCalibrationOffsets.isCalibrated) {
                                                    val yawFmt = String.format(Locale.US, "%+.1f°", arCalibrationOffsets.yawOffsetDeg)
                                                    Text(
                                                        text = if (isFa)
                                                            "• آفست تراز AR (سمت): ${TimeEngine.formatPersianNumbers(yawFmt)}"
                                                        else
                                                            "• AR Alignment Offset (Yaw): $yawFmt",
                                                        style = RedTypographyTokens.badge,
                                                        color = RedTheme.colors.accentRed
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Guided 1-Point Alignment Action Card
                                RedSurface(
                                    shape = squircleShape(RedCornerRadius.window),
                                    color = RedTheme.colors.surfaceElevated,
                                    border = BorderStroke(1.dp, RedTheme.colors.border),
                                    modifier = Modifier.fillMaxWidth(),
                                    elevation = RedElevation.none,
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.GpsFixed,
                                                    contentDescription = null,
                                                    tint = RedTheme.colors.accentRed,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Column {
                                                    Text(
                                                        text = if (isFa) "هم‌ترازی تک‌نقطه‌ای AR" else "1-Point Reference Alignment",
                                                        style = RedTypographyTokens.bodyPrimary,
                                                        fontWeight = FontWeight.Bold,
                                                        color = RedTheme.colors.textPrimary
                                                    )
                                                    Text(
                                                        text = if (arCalibrationOffsets.isCalibrated) {
                                                            val yawFmt = String.format(Locale.US, "%+.1f°", arCalibrationOffsets.yawOffsetDeg)
                                                            if (isFa) "آفست فعال سمت: $yawFmt" else "Active yaw offset: $yawFmt"
                                                        } else {
                                                            if (isFa) "همترازی نشانگر با جرم درخشان واقعی" else "Align pointer with a bright reference object"
                                                        },
                                                        style = RedTypographyTokens.badge,
                                                        color = RedTheme.colors.textSecondary
                                                    )
                                                }
                                            }

                                            ChromePrimaryAction(
                                                text = if (isFa) "تراز" else "Align",
                                                icon = Icons.Default.GpsFixed,
                                                onClick = { isAlignmentMode = true },
                                                testTag = "open_alignment_btn"
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        else -> {}
                    }
                }
            }
        }
        }

        // Zoom Indicator Floating Badge (Temporary while zooming)
        AnimatedVisibility(
            visible = showZoomIndicator && !isAlignmentMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsAndCutoutPadding()
                .padding(top = 54.dp)
        ) {
            RedSurface(
                shape = CircleShape,
                color = chrome.fill,
                border = BorderStroke(1.dp, chrome.accent.copy(alpha = 0.55f)),
                elevation = RedElevation.popover
            ) {
                Text(
                    text = String.format(Locale.US, "%.1f×", zoomFactor),
                    style = RedTypographyTokens.caption.copy(fontWeight = FontWeight.Bold),
                    color = chrome.textPrimary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        // Tap Information Card Overlay
        val activeTappedObj = tappedObject
        AnimatedVisibility(
            visible = activeTappedObj != null && !isAlignmentMode &&
                demoScene != com.alijafari.red.astronomy.ui.demo.ShowcaseScene.TIME,
            enter = fadeIn(animationSpec = tween(250)) + scaleIn(animationSpec = tween(250), initialScale = 0.85f),
            exit = fadeOut(animationSpec = tween(200)) + scaleOut(animationSpec = tween(200), targetScale = 0.85f)
        ) {
            val obj = activeTappedObj ?: return@AnimatedVisibility

            // Rise / set of the body's true (moving) apparent place for this observer, off the UI thread.
            var riseSet by remember(obj.id) { mutableStateOf<ArScreenSupport.RiseSet?>(null) }
            val riseSetHourKey = activeTimeMs / 3_600_000L
            LaunchedEffect(obj.id, riseSetHourKey, observerGridKey, uiState.userLocation.timezoneId) {
                val o = observerForSky
                val t = activeTimeMs
                val tz = uiState.userLocation.timezoneId
                riseSet = withContext(Dispatchers.Default) {
                    arBackground("Rise/set of ${obj.id}") { ArScreenSupport.riseSet(obj, t, o, tz) }
                }
            }
            val satInfo = if (obj.type == ObjectType.SATELLITE || obj.id.startsWith("sat_")) {
                arSatellites.firstOrNull { ArScreenSupport.satelliteIdsFor(it).contains(obj.id) }
            } else null
            val cardTimeZone = TimeEngine.resolveTimeZone(uiState.userLocation.timezoneId)
            fun fmtTime(ms: Long?): String = if (ms == null) "—" else TimeEngine.formatTime24h(ms, isFa, cardTimeZone)
            val riseText: String
            val setText: String
            val rsNow = riseSet
            when {
                satInfo != null -> {
                    val tle = satInfo.tle
                    val ageDays = tle?.epochAgeDays ?: Double.NaN
                    val source = when (tle?.source) {
                        TleDataSource.LIVE_NETWORK -> if (isFa) "زنده" else "live"
                        TleDataSource.PERSISTED_CACHE, TleDataSource.MEMORY_CACHE -> if (isFa) "ذخیره" else "cached"
                        TleDataSource.HARDCODED_FALLBACK -> if (isFa) "داخلی" else "built-in"
                        null -> "—"
                    }
                    val ageStr = if (ageDays.isFinite()) String.format(Locale.US, "%.1f", abs(ageDays)) else "—"
                    riseText = if (isFa) "TLE: ${TimeEngine.formatPersianNumbers(ageStr)} روز ($source)" else "TLE: $ageStr d old ($source)"
                    setText = if (isFa) {
                        "ارتفاع ${TimeEngine.formatPersianNumbers(String.format(Locale.US, "%.0f", satInfo.altitudeDeg))}° · " +
                            (if (satInfo.sunlit) "روشن" else "در سایه زمین")
                    } else {
                        "Alt ${String.format(Locale.US, "%.0f", satInfo.altitudeDeg)}° · " + (if (satInfo.sunlit) "sunlit" else "in Earth's shadow")
                    }
                }
                rsNow == null -> {
                    riseText = if (isFa) "طلوع: …" else "Rise: …"
                    setText = if (isFa) "غروب: …" else "Set: …"
                }
                rsNow.alwaysUp -> {
                    riseText = if (isFa) "همیشه بالای افق" else "Always above horizon"
                    setText = ""
                }
                rsNow.neverUp -> {
                    riseText = if (isFa) "امروز طلوع نمی‌کند" else "Does not rise today"
                    setText = ""
                }
                else -> {
                    riseText = if (isFa) "طلوع: ${fmtTime(rsNow.riseMs)}" else "Rise: ${fmtTime(rsNow.riseMs)}"
                    setText = if (isFa) "غروب: ${fmtTime(rsNow.setMs)}" else "Set: ${fmtTime(rsNow.setMs)}"
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val localDensity = LocalDensity.current
                val densityVal = localDensity.density

                val screenWidthPx = constraints.maxWidth.toFloat()
                val screenHeightPx = constraints.maxHeight.toFloat()
                val canvasWidth = screenWidthPx
                val canvasHeight = screenHeightPx

                // Anchor the card at the object exactly where the overlay drew it this frame.
                val drawnItem = overlayState.items.firstOrNull { it.obj.id == obj.id }
                val projected = drawnItem?.let { Offset(it.x, it.y) } ?: run {
                    val pl = placementOf(obj)
                    val cam = composeCameraModel
                    if (pl != null && cam != null) {
                        val out = FloatArray(2)
                        if (cam.project(pl.enu[0], pl.enu[1], pl.enu[2], out)) Offset(out[0], out[1]) else null
                    } else null
                }
                val px = projected?.x?.coerceIn(0f, canvasWidth) ?: (canvasWidth / 2f)
                val py = projected?.y?.coerceIn(0f, canvasHeight) ?: (canvasHeight / 2f)

                val cardWidthDp = 270.dp
                val cardHeightDp = 190.dp
                val cardWidthPx = with(localDensity) { cardWidthDp.toPx() }
                val cardHeightPx = with(localDensity) { cardHeightDp.toPx() }

                val targetX = (px - cardWidthPx / 2f).coerceIn(16f * densityVal, screenWidthPx - cardWidthPx - 16f * densityVal)
                val preferredY = if (py - cardHeightPx - 20f * densityVal < 80f * densityVal) {
                    py + 20f * densityVal
                } else {
                    py - cardHeightPx - 20f * densityVal
                }
                val targetY = preferredY.coerceIn(80f * densityVal, screenHeightPx - cardHeightPx - 90f * densityVal)

                val cardXDp = (targetX / densityVal).dp
                val cardYDp = (targetY / densityVal).dp

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .offset(x = cardXDp, y = cardYDp)
                ) {
                    RedSurface(
                        modifier = Modifier
                            .width(cardWidthDp)
                            .clickable {
                                tappedObject = null
                                viewModel.openObjectDetail(obj)
                            },
                        shape = squircleShape(RedCornerRadius.window),
                        color = chrome.fillStrong,
                        border = BorderStroke(1.dp, chrome.accent.copy(alpha = 0.55f)),
                        elevation = RedElevation.modal
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isFa) obj.nameFa else obj.nameEn,
                                        style = RedTypographyTokens.sectionTitle,
                                        fontWeight = FontWeight.Bold,
                                        color = RedTheme.colors.textPrimary
                                    )
                                    Text(
                                        text = if (isFa) obj.type.nameFa else obj.type.nameEn,
                                        style = RedTypographyTokens.badge,
                                        color = RedTheme.colors.accentRed,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                ChromeIconDisc(
                                    icon = Icons.Default.Close,
                                    contentDescription = if (isFa) "بستن" else "Close",
                                    onClick = { tappedObject = null },
                                    size = 28.dp,
                                    iconSize = RedIconSize.xs
                                )
                            }

                            ChromeDivider()

                            val cardCalculatedState = remember(obj.id, activeTimeMs / 1000L, observerLat, observerLon) {
                                AstroDispatchEngine.calculateState(
                                    idOrAlias = obj.id,
                                    timestampMs = activeTimeMs,
                                    userLatDeg = observerLat,
                                    userLonDeg = observerLon,
                                    elevationM = observerHeightM
                                )
                            }
                            val distStr = formatObjectDistance(obj, isFa, cardCalculatedState)
                            Text(
                                text = if (isFa) "فاصله از زمین: $distStr" else "Dist: $distStr",
                                style = RedTypographyTokens.badge,
                                color = RedTheme.colors.textPrimary
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = riseText,
                                    style = RedTypographyTokens.badge,
                                    color = RedTheme.colors.textSecondary
                                )
                                Text(
                                    text = setText,
                                    style = RedTypographyTokens.badge,
                                    color = RedTheme.colors.textSecondary
                                )
                            }

                            ChromePrimaryAction(
                                text = if (isFa) "مشاهده جزئیات" else "View Details",
                                onClick = {
                                    tappedObject = null
                                    viewModel.openObjectDetail(obj)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                testTag = "ar_target_detail_button"
                            )
                        }
                    }
                }
            }
        }

        if (expandedLabelCluster.isNotEmpty() && !isAlignmentMode &&
            demoScene != com.alijafari.red.astronomy.ui.demo.ShowcaseScene.TIME) {
            ClusterSelectionMenu(
                title = stringResource(R.string.ar_cluster_title),
                objects = expandedLabelCluster,
                isFa = isFa,
                onDismiss = { expandedLabelCluster = emptyList() },
                onSelect = { obj ->
                    expandedLabelCluster = emptyList()
                    selectedTarget = obj
                    hasVibratedForArrival = false
                    resetControlsTimer()
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 92.dp)
            )
        }

        // Layer 7: Minimal "Object found" Confirmation Banner
        if (finderData?.isArrived == true && !isAlignmentMode) {
            RedSurface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = (-140).dp)
                    .testTag("ar_object_found_banner"),
                shape = squircleShape(RedCornerRadius.window),
                color = chrome.fill,
                border = BorderStroke(1.dp, chrome.success.copy(alpha = 0.6f)),
                elevation = RedElevation.popover,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = chrome.success,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (isFa) "جرم پیدا شد" else "Object found",
                        style = RedTypographyTokens.sectionTitle,
                        fontWeight = FontWeight.Bold,
                        color = chrome.textPrimary
                    )
                }
            }
        }

        // Layer 7b: "Aligned: offset applied" confirmation pill (brief, after 1-point alignment)
        AnimatedVisibility(
            visible = alignmentConfirmationDeg != null && !isAlignmentMode,
            enter = fadeIn(animationSpec = tween(200)) + scaleIn(animationSpec = tween(200), initialScale = 0.9f),
            exit = fadeOut(animationSpec = tween(250)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsAndCutoutPadding()
                .padding(top = 120.dp)
        ) {
            val applied = alignmentConfirmationDeg ?: 0f
            val offStr = String.format(Locale.US, "%+.1f°", applied)
            RedSurface(
                shape = squircleShape(RedCornerRadius.window),
                color = chrome.fill,
                border = BorderStroke(1.dp, chrome.success.copy(alpha = 0.7f)),
                elevation = RedElevation.modal,
                modifier = Modifier.testTag("alignment_confirmation_pill"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = chrome.success,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (isFa) "تراز شد: آفست (${TimeEngine.formatPersianNumbers(offStr)}) اعمال شد"
                        else "Aligned: offset applied ($offStr)",
                        style = RedTypographyTokens.sectionTitle,
                        fontWeight = FontWeight.Bold,
                        color = chrome.textPrimary
                    )
                }
            }
        }

        // Layer 7c: alignment rejected (implausibly large correction)
        AnimatedVisibility(
            visible = alignmentRejected,
            enter = fadeIn(animationSpec = tween(200)),
            exit = fadeOut(animationSpec = tween(250)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsAndCutoutPadding()
                .padding(top = 120.dp, start = 16.dp, end = 16.dp)
        ) {
            RedSurface(
                shape = squircleShape(RedCornerRadius.window),
                color = chrome.fill,
                border = BorderStroke(1.dp, chrome.warning.copy(alpha = 0.75f)),
                elevation = RedElevation.modal,
                modifier = Modifier.testTag("alignment_rejected_pill"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.WarningAmber, contentDescription = null, tint = chrome.warning, modifier = Modifier.size(20.dp))
                    Text(
                        text = if (isFa) "تصحیح بیش از ۴۵° است؛ هدف درست را در مرکز قرار دهید یا ابتدا قطب‌نما را کالیبره کنید."
                        else "Correction over 45° — centre the right object, or calibrate the compass first.",
                        style = RedTypographyTokens.caption,
                        fontWeight = FontWeight.Bold,
                        color = chrome.textPrimary
                    )
                }
            }
        }

        // Layer 8: Guided 1-Point Reference Alignment Mode
        if (isAlignmentMode) {
            AlignmentModeOverlay(
                isFa = isFa,
                targets = alignmentTargets,
                selectedTarget = selectedAlignmentTarget,
                onSelectTarget = { target -> selectedAlignmentTargetId = target.id },
                guidance = alignmentGuidance,
                hasActiveOffset = arCalibrationOffsets.isCalibrated,
                activeOffsetDeg = arCalibrationOffsets.yawOffsetDeg,
                onConfirm = {
                    val target = selectedAlignmentTarget
                    if (target != null) {
                        triggerAlignmentHaptic()
                        val placed = skySnapshot?.placementOf(target.id)
                        val targetAz = placed?.azDeg ?: target.azimuthDeg
                        val targetAlt = placed?.altDeg ?: target.altitudeDeg
                        val driftCheck = if (isSensorActive) {
                            orientationProvider.meanAndDriftCheck(android.os.SystemClock.elapsedRealtimeNanos())
                        } else null
                        if (driftCheck is com.alijafari.red.astronomy.ar.core.AttitudeHistory.WindowResult.RejectedDrift) {
                            alignmentRejected = true
                            alignmentConfirmationDeg = null
                        } else {
                            val capturedMatrix = (driftCheck as? com.alijafari.red.astronomy.ar.core.AttitudeHistory.WindowResult.Ok)?.matrix
                            val aimedAz = if (capturedMatrix != null && arViewportSize.width > 0 && arViewportSize.height > 0) {
                                val cam = buildCameraModel(arViewportSize.width.toFloat(), arViewportSize.height.toFloat())
                                cam.setAttitude(capturedMatrix)
                                val rayEnu = DoubleArray(3)
                                if (cam.unproject(arViewportSize.width / 2f, arViewportSize.height / 2f, rayEnu)) {
                                    val rayAlt = com.alijafari.red.astronomy.ar.core.ArSkyFrame.altitudeDeg(rayEnu)
                                    if (kotlin.math.abs(rayAlt) > 80.0 || kotlin.math.abs(targetAlt) > 80.0) {
                                        Double.NaN
                                    } else {
                                        com.alijafari.red.astronomy.ar.core.ArSkyFrame.azimuthDeg(rayEnu)
                                    }
                                } else currentAzimuth
                            } else currentAzimuth
                            if (aimedAz.isNaN()) {
                                alignmentRejected = true
                                alignmentConfirmationDeg = null
                            } else {
                                val applied = ARCalibrationManager.applyOnePointAlignment(
                                    targetAzimuthDeg = targetAz,
                                    currentAzimuthDeg = aimedAz,
                                    referenceName = if (isFa) target.nameFa else target.nameEn,
                                    context = context,
                                    latitude = observerLat,
                                    longitude = observerLon,
                                    fusionDeltaDeg = if (isSensorActive) orientationProvider.currentYawDeltaDeg() else null
                                )
                                if (applied.isNaN()) {
                                    alignmentRejected = true
                                    alignmentConfirmationDeg = null
                                } else {
                                    alignmentConfirmationDeg = applied
                                    isAlignmentMode = false
                                }
                            }
                        }
                    }
                },
                onCancel = { isAlignmentMode = false },
                onReset = { ARCalibrationManager.resetAlignment(context) }
            )
        }

        com.alijafari.red.astronomy.ui.demo.ShowcaseButton(
            target = com.alijafari.red.astronomy.ui.demo.ShowcaseScene.TIME,
            isPersian = isFa,
            modifier = Modifier.align(Alignment.TopEnd).statusBarsAndCutoutPadding().padding(top = 58.dp, end = 16.dp)
        )

        // Layer 9: Automatic / Manual Figure-8 Sensor Calibration window. Once shown it stays open
        // (latched) until the user closes it, whatever the live calibration state does meanwhile.
        if ((showManualSensorPrompt || autoCalibrationWindowOpen) &&
            demoScene != com.alijafari.red.astronomy.ui.demo.ShowcaseScene.TIME) {
            ARSensorCalibrationDialog(
                calibrationState = calibrationState,
                isFa = isFa,
                onDismiss = {
                    if (calibrationState == CalibrationState.GOOD || calibrationState == CalibrationState.EXCELLENT) {
                        ARCalibrationManager.noteCalibrationCompleted(
                            context = context,
                            latitude = observerLat,
                            longitude = observerLon
                        )
                    }
                    autoPromptDismissedThisSession = true
                    autoCalibrationWindowOpen = false
                    showManualSensorPrompt = false
                },
                onDisableAutoPrompt = {
                    ARCalibrationManager.setAutoPromptEnabled(false, context)
                },
                status = sensorStatus
            )
        }
    }
}



/**
 * One subsystem line of the sensors panel: a health dot, the subsystem, and its detail.
 *
 * The dot used to be a Material `Surface`; it is a plain filled circle now, so the row draws no
 * elevation, no ripple and no shape of its own — it is text and a colour, which is all it needs to be.
 */
@Composable
private fun TelemetryDetailRow(label: String, health: ArSubsystemHealth, isFa: Boolean) {
    val chrome = chromeTokens()
    val color = arHealthColor(health.level, chrome)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color, CircleShape)
            )
            Text(
                text = "• $label: ${if (isFa) health.titleFa else health.titleEn}",
                style = RedTypographyTokens.badge,
                color = chrome.textPrimary
            )
        }
        Text(
            text = if (isFa) health.detailFa else health.detailEn,
            style = RedTypographyTokens.badge,
            color = color,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/**
 * The camera-permission banner.
 *
 * It used to be its own navy panel with a literal red border; it is the chrome's own banner now
 * ([ChromeBanner]) in the danger tone, so its fill, its radius, its icon size and its action all
 * match the magnetic-interference and recalibration banners next to it.
 */
@Composable
private fun PermissionBlockedBanner(
    text: String,
    actionText: String,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    ChromeBanner(
        text = text,
        modifier = modifier,
        icon = Icons.Default.VideocamOff,
        tone = ChromeTone.DANGER,
        actionLabel = actionText,
        onAction = onOpenSettings,
        onDismiss = onDismiss
    )
}

/** The compass-interference banner: the same banner, in the warning tone. */
@Composable
private fun MagneticInterferenceBanner(text: String, modifier: Modifier = Modifier) {
    ChromeBanner(
        text = text,
        modifier = modifier,
        icon = Icons.Default.WarningAmber,
        tone = ChromeTone.WARNING
    )
}

/** The "your compass needs a figure-8" prompt: a title, a body, one action, and a way out. */
@Composable
private fun RecalibrationSuggestionBanner(
    title: String,
    body: String,
    action: String,
    onDismiss: () -> Unit,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    ChromeBanner(
        text = body,
        modifier = modifier,
        icon = Icons.Default.Tune,
        tone = ChromeTone.ACCENT,
        title = title,
        actionLabel = action,
        onAction = onAction,
        onDismiss = onDismiss
    )
}

/**
 * The time-machine watermark: a quiet corner note that the sky is not now.
 *
 * Deliberately the *weakest* thing on the screen — a translucent panel in the theme's grouped fill,
 * no border accent, no icon — because it must be readable when looked for and invisible when not.
 */
@Composable
private fun TimeMachineWatermark(label: String, dateTime: String, modifier: Modifier = Modifier) {
    val chrome = chromeTokens()
    RedSurface(
        modifier = modifier.testTag("ar_time_machine_watermark"),
        shape = chrome.rowShape,
        color = chrome.fillQuiet,
        border = BorderStroke(1.dp, chrome.stroke.copy(alpha = 0.6f)),
        elevation = RedElevation.none
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = label,
                style = RedTypographyTokens.badge.copy(fontWeight = FontWeight.SemiBold),
                color = chrome.textSecondary
            )
            Text(
                text = dateTime,
                style = RedTypographyTokens.badge,
                color = chrome.textTertiary
            )
        }
    }
}

/**
 * The crowd menu: several objects under one finger, each with its name, its kind and its magnitude.
 *
 * A panel from the chrome, a header line, a hairline, and rows that highlight on press — the same
 * anatomy as an inspector sheet in the sandbox, which is the point: one crowded-sky menu and one
 * body inspector should not look like two different products.
 */
@Composable
private fun ClusterSelectionMenu(
    title: String,
    objects: List<CelestialObject>,
    isFa: Boolean,
    onDismiss: () -> Unit,
    onSelect: (CelestialObject) -> Unit,
    modifier: Modifier = Modifier
) {
    val chrome = chromeTokens()
    ChromePanel(modifier = modifier.fillMaxWidth(), elevation = RedElevation.modal) {
        Column(modifier = Modifier.padding(RedSpacing.lg), verticalArrangement = Arrangement.spacedBy(RedSpacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChromeSectionTitle(text = title, modifier = Modifier.weight(1f))
                ChromeIconDisc(
                    icon = Icons.Default.Close,
                    contentDescription = "Close",
                    onClick = onDismiss,
                    size = 30.dp,
                    iconSize = RedIconSize.xs
                )
            }
            ChromeDivider()
            LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
                items(objects) { obj ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(chrome.rowShape)
                            .clickable { onSelect(obj) }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isFa) obj.nameFa else obj.nameEn,
                                style = RedTypographyTokens.bodyPrimary.copy(fontWeight = FontWeight.SemiBold),
                                color = chrome.textPrimary
                            )
                            Text(
                                text = if (isFa) obj.type.nameFa else obj.type.nameEn,
                                style = RedTypographyTokens.caption,
                                color = chrome.textSecondary
                            )
                        }
                        val mag = String.format(Locale.US, "%.1f", obj.magnitude)
                        Text(
                            text = if (isFa) TimeEngine.formatPersianNumbers(mag) else mag,
                            style = RedTypographyTokens.numberSmall,
                            color = chrome.accent
                        )
                    }
                }
            }
        }
    }
}

/**
 * Guided 1-Point Reference Alignment overlay.
 *
 * Clear-sightline HUD shown over the raw camera feed while all projected sky graphics are
 * hidden: a center crosshair reticle with a fine `+`, up to 3 recommended bright targets,
 * auto-hiding directional guide arrows, and bottom controls kept above the navigation bar.
 *
 * ## Dress and motion
 *
 * The overlay opens as one gesture: the reticle and the guide arrow scale up from 0.92 while the
 * whole layer fades in on the app's `FastOutSlowInEasing`, so entering alignment reads as the sky
 * being cleared for a measurement rather than as four panels appearing at once. Its controls are the
 * shared chrome — capsules for the reference targets, one filled action for Align, a quiet one for
 * Cancel, a danger-tinted one for Reset — so the two things the user must not confuse (this screen's
 * chrome and the camera image behind it) are separated by material, not by a second palette.
 */
@Composable
private fun AlignmentModeOverlay(
    isFa: Boolean,
    targets: List<AlignmentTarget>,
    selectedTarget: AlignmentTarget?,
    onSelectTarget: (AlignmentTarget) -> Unit,
    guidance: AlignmentGuidance?,
    hasActiveOffset: Boolean,
    activeOffsetDeg: Float,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    onReset: () -> Unit
) {
    val chrome = chromeTokens()
    val accent = chrome.accent
    // The reticle is drawn over a camera image, so its ink is the image's opposite — a pinned white —
    // and only the accented ring follows the theme. The panels are theme surfaces and take theme ink.
    val sceneInk = Color.White
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val entrance by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
        label = "AlignmentOverlayEntrance"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = entrance }
            .testTag("alignment_mode_overlay")
    ) {
        // 1. Center crosshair reticle with a fine + at the exact center pixel
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val s = 0.92f + 0.08f * entrance
                    scaleX = s
                    scaleY = s
                }
                .testTag("alignment_reticle")
        ) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            drawCircle(
                color = sceneInk.copy(alpha = 0.35f),
                radius = 110f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.5f)
            )
            drawCircle(
                color = accent,
                radius = 65f,
                center = Offset(cx, cy),
                style = Stroke(width = 2.5f)
            )
            // Tick marks
            drawLine(sceneInk, Offset(cx - 85f, cy), Offset(cx - 50f, cy), strokeWidth = 2f)
            drawLine(sceneInk, Offset(cx + 50f, cy), Offset(cx + 85f, cy), strokeWidth = 2f)
            drawLine(sceneInk, Offset(cx, cy - 85f), Offset(cx, cy - 50f), strokeWidth = 2f)
            drawLine(sceneInk, Offset(cx, cy + 50f), Offset(cx, cy + 85f), strokeWidth = 2f)
            // Fine + pinned to the exact center pixel for accurate pinning
            val arm = 16f
            drawLine(sceneInk, Offset(cx - arm, cy), Offset(cx + arm, cy), strokeWidth = 2f)
            drawLine(sceneInk, Offset(cx, cy - arm), Offset(cx, cy + arm), strokeWidth = 2f)
            drawCircle(sceneInk, radius = 2f, center = Offset(cx, cy))
        }

        // 2. Directional guide arrows (auto-hidden once the target nears the reticle)
        if (guidance?.arrowsVisible == true && selectedTarget != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(280.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .rotate(guidance.arrowAngleRad * 180f / PI.toFloat())
                        .testTag("alignment_guidance_arrow")
                ) {
                    val w = size.width
                    val h = size.height
                    val cX = w / 2f
                    val cY = h / 2f
                    drawCircle(
                        color = accent.copy(alpha = 0.25f),
                        radius = 120f,
                        center = Offset(cX, cY),
                        style = Stroke(width = 6f)
                    )
                    val arrowPath = Path().apply {
                        moveTo(cX, cY - 105f)
                        lineTo(cX + 22f, cY - 72f)
                        lineTo(cX + 9f, cY - 75f)
                        lineTo(cX + 9f, cY - 50f)
                        lineTo(cX - 9f, cY - 50f)
                        lineTo(cX - 9f, cY - 75f)
                        lineTo(cX - 22f, cY - 72f)
                        close()
                    }
                    drawPath(path = arrowPath, color = accent)
                }
                // Live separation readout below the arrow
                val sepStr = String.format(Locale.US, "%.1f°", guidance.separationDeg)
                RedSurface(
                    shape = chrome.rowShape,
                    color = chrome.fill,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                    elevation = RedElevation.popover,
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    Text(
                        text = if (isFa) "فاصله: ${TimeEngine.formatPersianNumbers(sepStr)}"
                        else "Distance: $sepStr",
                        style = RedTypographyTokens.caption.copy(fontWeight = FontWeight.Bold),
                        color = chrome.textPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // 3. Top: reference target selector (recommended bright targets)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsAndCutoutPadding()
                .padding(top = 12.dp, start = 16.dp, end = 16.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChromePanel(elevation = RedElevation.modal) {
                Column(
                    modifier = Modifier.padding(RedSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(RedSpacing.sm)
                ) {
                    ChromeSectionTitle(text = if (isFa) "جرم شاخص را انتخاب کنید" else "Select a reference target")
                    if (targets.isEmpty()) {
                        ChromeCaption(
                            text = if (isFa) "در حال حاضر هیچ جرم درخشانی بالای افق نیست."
                            else "No bright targets above the horizon right now."
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(targets) { target ->
                                val label = if (isFa) target.nameFa else target.nameEn
                                val altStr = String.format(Locale.US, "%+.0f°", target.altitudeDeg)
                                ChromeToggleChip(
                                    label = "$label · " + (if (isFa) TimeEngine.formatPersianNumbers(altStr) else altStr),
                                    selected = target.id == selectedTarget?.id,
                                    onClick = { onSelectTarget(target) },
                                    testTag = "alignment_target_chip_${target.id}"
                                )
                            }
                        }
                    }
                    selectedTarget?.let { target ->
                        val azStr = String.format(Locale.US, "%.0f°", target.azimuthDeg)
                        val altStr = String.format(Locale.US, "%+.0f°", target.altitudeDeg)
                        Text(
                            text = if (isFa) "موقعیت واقعی: سمت ${TimeEngine.formatPersianNumbers(azStr)} | ارتفاع ${TimeEngine.formatPersianNumbers(altStr)}"
                            else "True position: Az $azStr | Alt $altStr",
                            style = RedTypographyTokens.badge.copy(fontWeight = FontWeight.SemiBold),
                            color = chrome.accent
                        )
                    }
                }
            }
        }

        // 4. Bottom controls — kept above the bottom nav bar / system gesture bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 88.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val targetName = selectedTarget?.let { if (isFa) it.nameFa else it.nameEn } ?: ""
            val arrowsOn = guidance?.arrowsVisible == true
            RedSurface(
                shape = chrome.rowShape,
                color = chrome.fill,
                border = BorderStroke(1.dp, chrome.stroke),
                elevation = RedElevation.popover,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = when {
                        selectedTarget == null -> if (isFa) "جرم شاخصی در دسترس نیست" else "No reference target available"
                        arrowsOn -> if (isFa) "پیکان را دنبال کنید تا $targetName را پیدا کنید"
                        else "Follow the arrow to find $targetName"
                        else -> if (isFa) "علامت + را دقیقاً روی $targetName بگذارید و «تراز» را بزنید"
                        else "Center the + on $targetName, then tap Align"
                    },
                    style = RedTypographyTokens.bodySecondary.copy(fontWeight = FontWeight.SemiBold),
                    color = chrome.textPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChromeTextAction(
                    text = if (isFa) "انصراف" else "Cancel",
                    onClick = onCancel,
                    tint = chrome.textSecondary,
                    testTag = "alignment_cancel_button"
                )
                ChromePrimaryAction(
                    text = if (isFa) "تراز" else "Align",
                    onClick = onConfirm,
                    icon = Icons.Default.GpsFixed,
                    enabled = selectedTarget != null,
                    modifier = Modifier.weight(1f),
                    testTag = "alignment_confirm_button"
                )
                if (hasActiveOffset) {
                    ChromeTextAction(
                        text = if (isFa) "بازنشانی" else "Reset",
                        onClick = onReset,
                        tint = chrome.danger,
                        testTag = "alignment_reset_button"
                    )
                }
            }

            if (hasActiveOffset) {
                val offStr = String.format(Locale.US, "%+.1f°", activeOffsetDeg)
                Text(
                    text = if (isFa) "آفست فعال: ${TimeEngine.formatPersianNumbers(offStr)}" else "Active offset: $offStr",
                    style = RedTypographyTokens.badge,
                    color = chrome.textSecondary
                )
            }
        }
    }
}
