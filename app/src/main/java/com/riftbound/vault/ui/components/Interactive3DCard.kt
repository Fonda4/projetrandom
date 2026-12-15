package com.riftbound.vault.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.provider.Settings
import android.view.Display
import android.view.Surface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import com.riftbound.vault.domain.model.ImageQualityTier
import com.riftbound.vault.ui.theme.FoilPurple
import com.riftbound.vault.ui.theme.HextechGold
import com.riftbound.vault.ui.theme.RunicTeal
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private val HOLO_REFLECTION_COLORS = listOf(
    Color.Transparent,
    RunicTeal.copy(alpha = 0.72f),
    HextechGold,
    FoilPurple.copy(alpha = 0.90f),
    Color.White.copy(alpha = 0.82f),
    Color.Transparent
)

private val SHEEN_REFLECTION_COLORS = listOf(
    Color.Transparent,
    Color.White,
    Color.Transparent
)

enum class Card3DDragMode {
    /** Horizontal-only tilt so vertical scroll containers remain unobstructed. */
    HORIZONTAL_ONLY,
    /** Full 2-axis tilt for fullscreen inspection dialogs. */
    FREE_2D,
    /** Disable touch dragging (gyroscope + tap only). */
    NONE
}

/**
 * Interactive 3D trading card surface supporting lifecycle-aware gyroscope parallax,
 * landscape coordinate remapping, deferred-read animations (no per-frame recomposition),
 * TalkBack click semantics, and dynamic holographic foil reflection.
 */
@Composable
fun Interactive3DCard(
    imageUrl: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    isHolographic: Boolean = false,
    enableGyroscope: Boolean = true,
    dragMode: Card3DDragMode = Card3DDragMode.HORIZONTAL_ONLY,
    maxTiltDegrees: Float = 18f,
    cornerRadius: Dp = 18.dp,
    qualityTier: ImageQualityTier = ImageQualityTier.HD,
    onTap: (() -> Unit)? = null,
    overlayContent: @Composable BoxScope.() -> Unit = {}
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()

    val animationsEnabled = remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
        }.getOrDefault(true)
    }

    val cachedRotation = remember(context, configuration.orientation) {
        readDisplayRotation(context)
    }

    val rotX = remember { Animatable(0f) }
    val rotY = remember { Animatable(0f) }

    val gyroState = remember {
        object {
            var isDragging = false
            var touchX = 0f
            var touchY = 0f
            var gyroX = 0f
            var gyroY = 0f
        }
    }

    val gyroChannel = remember { Channel<Pair<Float, Float>>(Channel.CONFLATED) }

    LaunchedEffect(Unit) {
        for ((targetX, targetY) in gyroChannel) {
            if (!gyroState.isDragging) {
                rotX.snapTo(rotX.value + (targetX - rotX.value) * 0.28f)
                rotY.snapTo(rotY.value + (targetY - rotY.value) * 0.28f)
                delay(16L)
            }
        }
    }

    fun updateTarget(immediate: Boolean = false) {
        val targetX = if (gyroState.isDragging) gyroState.touchX else gyroState.gyroX
        val targetY = if (gyroState.isDragging) gyroState.touchY else gyroState.gyroY
        scope.launch {
            if (immediate) {
                rotX.snapTo(targetX)
                rotY.snapTo(targetY)
            } else {
                launch {
                    rotX.animateTo(
                        targetValue = targetX,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
                launch {
                    rotY.animateTo(
                        targetValue = targetY,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
            }
        }
    }

    DisposableEffect(context, lifecycleOwner, enableGyroscope, animationsEnabled, maxTiltDegrees, cachedRotation) {
        if (!enableGyroscope || !animationsEnabled) {
            onDispose { }
        } else {
            val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
                ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            val accelSensor = if (rotationSensor == null) {
                sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            } else {
                null
            }

            var basePitch: Float? = null
            var baseRoll: Float? = null
            var filteredAx = 0f
            var filteredAy = 0f
            val rotationMatrix = FloatArray(9)
            val remappedMatrix = FloatArray(9)
            val orientation = FloatArray(3)
            var isRegistered = false

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    if (gyroState.isDragging) return
                    val newX: Float
                    val newY: Float
                    when (event.sensor.type) {
                        Sensor.TYPE_GAME_ROTATION_VECTOR,
                        Sensor.TYPE_ROTATION_VECTOR -> {
                            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                            val remapped = remapForDisplayRotation(cachedRotation, rotationMatrix, remappedMatrix)
                            SensorManager.getOrientation(remapped, orientation)
                            val pitchDeg = Math.toDegrees(orientation[1].toDouble()).toFloat()
                            val rollDeg = Math.toDegrees(orientation[2].toDouble()).toFloat()
                            val bp = basePitch ?: pitchDeg.also { basePitch = it }
                            val br = baseRoll ?: rollDeg.also { baseRoll = it }

                            val dPitch = wrapAngleDegrees(pitchDeg - bp)
                            val dRoll = wrapAngleDegrees(rollDeg - br)

                            // Gentle drift recentering towards current posture
                            basePitch = wrapAngleDegrees(bp + dPitch * 0.015f)
                            baseRoll = wrapAngleDegrees(br + dRoll * 0.015f)

                            newX = (dPitch * 0.55f).coerceIn(-maxTiltDegrees * 0.7f, maxTiltDegrees * 0.7f)
                            newY = (dRoll * 0.55f).coerceIn(-maxTiltDegrees * 0.7f, maxTiltDegrees * 0.7f)
                        }
                        Sensor.TYPE_ACCELEROMETER -> {
                            val alpha = 0.15f
                            filteredAx += alpha * (event.values[0] - filteredAx)
                            filteredAy += alpha * (event.values[1] - filteredAy)
                            newY = (-filteredAx * 2.0f).coerceIn(-maxTiltDegrees * 0.6f, maxTiltDegrees * 0.6f)
                            newX = ((filteredAy - 5f) * 1.4f).coerceIn(-maxTiltDegrees * 0.6f, maxTiltDegrees * 0.6f)
                        }
                        else -> return
                    }

                    // Deadzone + conflated channel eliminate per-event coroutine spawning
                    if (abs(newX - gyroState.gyroX) > 0.25f || abs(newY - gyroState.gyroY) > 0.25f) {
                        gyroState.gyroX = newX
                        gyroState.gyroY = newY
                        gyroChannel.trySend(newX to newY)
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }

            fun register() {
                if (isRegistered || sensorManager == null) return
                val target = rotationSensor ?: accelSensor ?: return
                basePitch = null
                baseRoll = null
                sensorManager.registerListener(listener, target, SensorManager.SENSOR_DELAY_UI)
                isRegistered = true
            }

            fun unregister() {
                if (!isRegistered || sensorManager == null) return
                sensorManager.unregisterListener(listener)
                isRegistered = false
            }

            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> register()
                    Lifecycle.Event.ON_PAUSE -> unregister()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                register()
            }

            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                unregister()
            }
        }
    }

    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }

    val clickModifier = if (onTap != null) {
        Modifier.clickable(
            role = Role.Button,
            onClickLabel = "Agrandir la carte en plein écran",
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onTap()
            }
        )
    } else {
        Modifier
    }

    val dragModifier = when (dragMode) {
        Card3DDragMode.HORIZONTAL_ONLY -> Modifier.pointerInput(maxTiltDegrees) {
            detectHorizontalDragGestures(
                onDragStart = {
                    gyroState.isDragging = true
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                },
                onDragEnd = {
                    gyroState.isDragging = false
                    gyroState.touchX = 0f
                    gyroState.touchY = 0f
                    updateTarget(immediate = false)
                },
                onDragCancel = {
                    gyroState.isDragging = false
                    gyroState.touchX = 0f
                    gyroState.touchY = 0f
                    updateTarget(immediate = false)
                },
                onHorizontalDrag = { change, dragAmount ->
                    change.consume()
                    val w = size.width.coerceAtLeast(1).toFloat()
                    gyroState.touchY = (gyroState.touchY + (dragAmount / w) * maxTiltDegrees * 2.4f)
                        .coerceIn(-maxTiltDegrees, maxTiltDegrees)
                    updateTarget(immediate = true)
                }
            )
        }
        Card3DDragMode.FREE_2D -> Modifier.pointerInput(maxTiltDegrees) {
            detectDragGestures(
                onDragStart = {
                    gyroState.isDragging = true
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                },
                onDragEnd = {
                    gyroState.isDragging = false
                    gyroState.touchX = 0f
                    gyroState.touchY = 0f
                    updateTarget(immediate = false)
                },
                onDragCancel = {
                    gyroState.isDragging = false
                    gyroState.touchX = 0f
                    gyroState.touchY = 0f
                    updateTarget(immediate = false)
                },
                onDrag = { change, dragAmount ->
                    change.consume()
                    val w = size.width.coerceAtLeast(1).toFloat()
                    val h = size.height.coerceAtLeast(1).toFloat()
                    gyroState.touchY = (gyroState.touchY + (dragAmount.x / w) * maxTiltDegrees * 2.2f)
                        .coerceIn(-maxTiltDegrees, maxTiltDegrees)
                    gyroState.touchX = (gyroState.touchX - (dragAmount.y / h) * maxTiltDegrees * 2.2f)
                        .coerceIn(-maxTiltDegrees, maxTiltDegrees)
                    updateTarget(immediate = true)
                }
            )
        }
        Card3DDragMode.NONE -> Modifier
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                rotationX = rotX.value
                rotationY = rotY.value
                cameraDistance = 14f * density
                shadowElevation = if (gyroState.isDragging) 24f else 10f
                this.shape = shape
                clip = true
            }
            .then(clickModifier)
            .then(dragModifier)
            .drawWithContent {
                drawContent()

                // Deferred state read inside draw phase — zero recomposition on tilt!
                val normX = (rotY.value / maxTiltDegrees).coerceIn(-1f, 1f)
                val normY = (-rotX.value / maxTiltDegrees).coerceIn(-1f, 1f)
                val tiltMagnitude = ((abs(normX) + abs(normY)) / 2f).coerceIn(0f, 1f)

                val center = Offset(
                    x = size.width * (0.5f + normX * 0.55f),
                    y = size.height * (0.5f + normY * 0.55f)
                )
                val span = size.maxDimension * 0.85f
                val start = Offset(center.x - span * 0.55f, center.y - span * 0.55f)
                val end = Offset(center.x + span * 0.55f, center.y + span * 0.55f)

                if (isHolographic) {
                    val holoAlpha = 0.08f + tiltMagnitude * 0.24f
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = HOLO_REFLECTION_COLORS,
                            start = start,
                            end = end
                        ),
                        alpha = holoAlpha,
                        blendMode = BlendMode.Screen
                    )
                } else {
                    val sheenAlpha = 0.03f + tiltMagnitude * 0.16f
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = SHEEN_REFLECTION_COLORS,
                            start = start,
                            end = end
                        ),
                        alpha = sheenAlpha,
                        blendMode = BlendMode.Screen
                    )
                }
            }
    ) {
        val imageRequest = rememberCardImageRequest(
            rawUrl = imageUrl,
            tier = qualityTier
        )
        AsyncImage(
            model = imageRequest,
            contentDescription = contentDescription,
            contentScale = cardImageContentScale(imageUrl),
            modifier = Modifier
                .fillMaxSize()
                .cardImageFraming(imageUrl)
        )

        overlayContent()
    }
}

private fun wrapAngleDegrees(angle: Float): Float {
    var a = (angle + 180f) % 360f
    if (a < 0f) a += 360f
    return a - 180f
}

private fun readDisplayRotation(context: Context): Int {
    return runCatching {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        dm?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation
    }.getOrNull() ?: Surface.ROTATION_0
}

private fun remapForDisplayRotation(
    rotation: Int,
    inMatrix: FloatArray,
    outMatrix: FloatArray
): FloatArray {
    val ok = when (rotation) {
        Surface.ROTATION_90 -> SensorManager.remapCoordinateSystem(
            inMatrix, SensorManager.AXIS_Y, SensorManager.AXIS_MINUS_X, outMatrix
        )
        Surface.ROTATION_180 -> SensorManager.remapCoordinateSystem(
            inMatrix, SensorManager.AXIS_MINUS_X, SensorManager.AXIS_MINUS_Y, outMatrix
        )
        Surface.ROTATION_270 -> SensorManager.remapCoordinateSystem(
            inMatrix, SensorManager.AXIS_MINUS_Y, SensorManager.AXIS_X, outMatrix
        )
        else -> return inMatrix
    }
    return if (ok) outMatrix else inMatrix
}

fun isTcgplayerCdnImage(imageUrl: String?): Boolean =
    imageUrl?.contains("tcgplayer-cdn.tcgplayer.com", ignoreCase = true) == true

fun cardImageContentScale(imageUrl: String?, isLandscape: Boolean = false): ContentScale = when {
    isLandscape -> ContentScale.Fit
    isTcgplayerCdnImage(imageUrl) -> ContentScale.Crop
    else -> ContentScale.Fit
}

/**
 * Crops the slight white outer scan margin often present on TCGplayer CDN `_in_1000x1000.jpg`
 * images while keeping Riot CDN assets and landscape Battlefields intact.
 */
fun Modifier.cardImageFraming(
    imageUrl: String?,
    clipShape: Shape? = null,
    isLandscape: Boolean = false
): Modifier {
    val clipped = if (clipShape != null) clip(clipShape) else clipToBounds()
    return if (!isLandscape && isTcgplayerCdnImage(imageUrl)) {
        clipped.graphicsLayer {
            scaleX = 1.045f
            scaleY = 1.045f
        }
    } else {
        clipped
    }
}
