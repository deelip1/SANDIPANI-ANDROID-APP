package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure Kotlin zoom calculation & bounds-clamping helpers for [ZoomableContainer].
 */
object ZoomMath {
    const val MIN_SCALE = 1.0f
    const val GLOBAL_MIN_SCALE = 0.75f
    const val MAX_SCALE = 3.0f
    const val DOUBLE_TAP_SCALE = 2.0f
    const val STEP_DELTA = 0.25f

    fun clampScale(
        scale: Float,
        minScale: Float = MIN_SCALE,
        maxScale: Float = MAX_SCALE
    ): Float {
        if (!scale.isFinite()) return minScale
        val low = minScale.coerceAtLeast(0.5f)
        val high = maxScale.coerceAtLeast(low)
        return scale.coerceIn(low, high)
    }

    fun nextDoubleTapScale(
        currentScale: Float,
        minScale: Float = MIN_SCALE,
        doubleTapScale: Float = DOUBLE_TAP_SCALE,
        maxScale: Float = MAX_SCALE
    ): Float {
        val clampedMin = clampScale(minScale, minScale, maxScale)
        val clampedDouble = clampScale(doubleTapScale, clampedMin, maxScale)
        return if (currentScale > clampedMin + 0.08f) clampedMin else clampedDouble
    }

    fun stepScale(
        currentScale: Float,
        delta: Float,
        minScale: Float = MIN_SCALE,
        maxScale: Float = MAX_SCALE
    ): Float {
        val raw = currentScale + delta
        val snapped = (raw * 20f).roundToInt() / 20f
        return clampScale(snapped, minScale, maxScale)
    }

    fun clampOffset(
        offset: Offset,
        scale: Float,
        viewportWidth: Float,
        viewportHeight: Float
    ): Offset {
        if (!offset.x.isFinite() || !offset.y.isFinite()) return Offset.Zero
        if (scale <= 1.01f || viewportWidth <= 0f || viewportHeight <= 0f) return Offset.Zero
        val maxX = ((viewportWidth * (scale - 1f)) / 2f).coerceAtLeast(0f)
        val maxY = ((viewportHeight * (scale - 1f)) / 2f).coerceAtLeast(0f)
        return Offset(
            x = offset.x.coerceIn(-maxX, maxX),
            y = offset.y.coerceIn(-maxY, maxY)
        )
    }

    fun computeFocalPinchOffset(
        currentOffset: Offset,
        currentScale: Float,
        targetScale: Float,
        centroid: Offset,
        panChange: Offset,
        viewportWidth: Float,
        viewportHeight: Float
    ): Offset {
        if (targetScale <= 1.01f || viewportWidth <= 0f || viewportHeight <= 0f) return Offset.Zero
        val safeCurrent = currentScale.coerceAtLeast(0.5f)
        val safeOffset = if (currentOffset.x.isFinite() && currentOffset.y.isFinite()) {
            currentOffset
        } else {
            Offset.Zero
        }
        val safePan = if (panChange.x.isFinite() && panChange.y.isFinite()) {
            panChange
        } else {
            Offset.Zero
        }
        val focalFromCenter = if (centroid.isSpecified && centroid.x.isFinite() && centroid.y.isFinite()) {
            Offset(centroid.x - viewportWidth / 2f, centroid.y - viewportHeight / 2f)
        } else {
            Offset.Zero
        }
        val ratio = targetScale / safeCurrent
        val rawOffset = (safeOffset - focalFromCenter) * ratio + focalFromCenter + safePan
        return clampOffset(rawOffset, targetScale, viewportWidth, viewportHeight)
    }

    fun formatPercent(scale: Float): String = "${(clampScale(scale, 0.5f, 5.0f) * 100f).roundToInt()}%"
}

/**
 * Coordinates between the app-root [GlobalAppPinchZoomBox] and screen-specific nested [ZoomableContainer]
 * instances so multi-touch pinches inside dedicated report/timetable/photo containers are handled
 * locally by that inner container rather than double-zooming.
 */
internal class ZoomScopeRegistry {
    private val nextId = AtomicInteger(1)
    private val innerBoundsInRoot = mutableStateMapOf<Int, Rect>()

    fun allocateId(): Int = nextId.getAndIncrement()

    fun updateBounds(id: Int, rect: Rect) {
        if (!rect.isEmpty) {
            innerBoundsInRoot[id] = rect
        }
    }

    fun unregister(id: Int) {
        innerBoundsInRoot.remove(id)
    }

    fun isPointInsideInnerContainer(pointInRoot: Offset): Boolean {
        if (!pointInRoot.isSpecified) return false
        return innerBoundsInRoot.values.any { rect -> rect.contains(pointInRoot) }
    }
}

private val LocalZoomScopeRegistry = compositionLocalOf<ZoomScopeRegistry?> { null }

private enum class GlobalPinchGestureMode {
    NONE,
    INNER_DELEGATED,
    GLOBAL_PINCH,
    GLOBAL_PAN
}

/**
 * App-wide pinch-to-zoom wrapper enabling 2-finger pinch zoom-in (`100%..300%`) and zoom-out
 * (`75%..100%`) on every screen—Home, Attendance, Students, Birthdays, Bus, Reports, Admin,
 * Auth, Registration gates, and sub-modules—without interfering with 1-finger scrolling or taps.
 */
@Composable
fun GlobalAppPinchZoomBox(
    modifier: Modifier = Modifier,
    minScale: Float = ZoomMath.GLOBAL_MIN_SCALE,
    maxScale: Float = ZoomMath.MAX_SCALE,
    testTagPrefix: String = "global_app_zoom",
    content: @Composable BoxScope.() -> Unit
) {
    val zoomRegistry = remember { ZoomScopeRegistry() }
    var targetScale by remember { mutableFloatStateOf(1.0f) }
    var targetOffset by remember { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var rootCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var isGestureActive by remember { mutableStateOf(false) }

    val displayedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = if (isGestureActive) {
            snap()
        } else {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        },
        label = "global_zoom_scale"
    )
    val displayedOffset by animateOffsetAsState(
        targetValue = targetOffset,
        animationSpec = if (isGestureActive) {
            snap()
        } else {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        },
        label = "global_zoom_offset"
    )

    val applyScaleAndOffset: (Float, Offset) -> Unit = { newScale, newOffset ->
        val clampedScale = ZoomMath.clampScale(newScale, minScale, maxScale)
        val clampedOffset = ZoomMath.clampOffset(
            offset = newOffset,
            scale = clampedScale,
            viewportWidth = viewportSize.width.toFloat(),
            viewportHeight = viewportSize.height.toFloat()
        )
        targetScale = clampedScale
        targetOffset = clampedOffset
    }

    val resetZoom: () -> Unit = {
        isGestureActive = false
        targetScale = 1.0f
        targetOffset = Offset.Zero
    }

    CompositionLocalProvider(LocalZoomScopeRegistry provides zoomRegistry) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .clipToBounds()
                .onGloballyPositioned { coords -> rootCoordinates = coords }
                .onSizeChanged { newSize ->
                    viewportSize = newSize
                    targetOffset = ZoomMath.clampOffset(
                        offset = targetOffset,
                        scale = targetScale,
                        viewportWidth = newSize.width.toFloat(),
                        viewportHeight = newSize.height.toFloat()
                    )
                }
                .pointerInput(minScale, maxScale) {
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        var panExceededSlop = false
                        var accumulatedPan = Offset.Zero
                        var mode = GlobalPinchGestureMode.NONE

                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val pressedCount = event.changes.count { it.pressed }

                            if (pressedCount >= 2) {
                                if (mode == GlobalPinchGestureMode.NONE || mode == GlobalPinchGestureMode.GLOBAL_PAN) {
                                    val localCentroid = event.calculateCentroid(useCurrent = true)
                                    val rootPoint = if (localCentroid.isSpecified) {
                                        rootCoordinates?.localToRoot(localCentroid) ?: localCentroid
                                    } else {
                                        Offset.Unspecified
                                    }
                                    val insideInner = zoomRegistry.isPointInsideInnerContainer(rootPoint) &&
                                        abs(targetScale - 1.0f) <= 0.03f
                                    mode = if (insideInner) {
                                        GlobalPinchGestureMode.INNER_DELEGATED
                                    } else {
                                        GlobalPinchGestureMode.GLOBAL_PINCH
                                    }
                                }

                                if (mode == GlobalPinchGestureMode.GLOBAL_PINCH) {
                                    isGestureActive = true
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    val centroid = event.calculateCentroid(useCurrent = true)
                                    if (abs(zoomChange - 1f) > 0.001f || panChange != Offset.Zero) {
                                        val updatedScale = ZoomMath.clampScale(
                                            targetScale * zoomChange,
                                            minScale,
                                            maxScale
                                        )
                                        val updatedOffset = ZoomMath.computeFocalPinchOffset(
                                            currentOffset = targetOffset,
                                            currentScale = targetScale,
                                            targetScale = updatedScale,
                                            centroid = centroid,
                                            panChange = panChange,
                                            viewportWidth = viewportSize.width.toFloat(),
                                            viewportHeight = viewportSize.height.toFloat()
                                        )
                                        targetScale = updatedScale
                                        targetOffset = updatedOffset
                                    }
                                    event.changes.forEach { change ->
                                        if (change.positionChanged()) change.consume()
                                    }
                                }
                            } else if (
                                pressedCount == 1 &&
                                mode != GlobalPinchGestureMode.INNER_DELEGATED &&
                                mode != GlobalPinchGestureMode.GLOBAL_PINCH &&
                                targetScale > 1.02f
                            ) {
                                val panChange = event.calculatePan()
                                if (!panExceededSlop) {
                                    accumulatedPan += panChange
                                    if (accumulatedPan.getDistance() > touchSlop) {
                                        panExceededSlop = true
                                        mode = GlobalPinchGestureMode.GLOBAL_PAN
                                        isGestureActive = true
                                        applyScaleAndOffset(targetScale, targetOffset + accumulatedPan)
                                        event.changes.forEach { change ->
                                            if (change.positionChanged()) change.consume()
                                        }
                                    }
                                } else if (panChange != Offset.Zero) {
                                    isGestureActive = true
                                    applyScaleAndOffset(targetScale, targetOffset + panChange)
                                    event.changes.forEach { change ->
                                        if (change.positionChanged()) change.consume()
                                    }
                                }
                            }
                        } while (event.changes.any { it.pressed })

                        if (mode == GlobalPinchGestureMode.GLOBAL_PINCH && abs(targetScale - 1.0f) <= 0.03f) {
                            targetScale = 1.0f
                            targetOffset = Offset.Zero
                        }
                        isGestureActive = false
                    }
                }
                .testTag("${testTagPrefix}_container")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = displayedScale
                        scaleY = displayedScale
                        translationX = displayedOffset.x
                        translationY = displayedOffset.y
                    }
            ) {
                content()
            }

            val isZoomed = abs(targetScale - 1.0f) > 0.02f || targetOffset != Offset.Zero
            val canZoomOut = targetScale > minScale + 0.02f
            val canZoomIn = targetScale < maxScale - 0.02f
            val currentDensity = LocalDensity.current

            AnimatedVisibility(
                visible = isZoomed,
                enter = fadeIn() + scaleIn(initialScale = 0.9f),
                exit = fadeOut() + scaleOut(targetScale = 0.9f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(bottom = 88.dp, start = 14.dp, end = 14.dp)
            ) {
                CompositionLocalProvider(
                    LocalDensity provides Density(
                        density = currentDensity.density,
                        fontScale = currentDensity.fontScale.coerceIn(0.85f, 1.10f)
                    )
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        tonalElevation = 8.dp,
                        shadowElevation = 8.dp,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier.testTag("${testTagPrefix}_control_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = canZoomOut) {
                                        val next = ZoomMath.stepScale(
                                            currentScale = targetScale,
                                            delta = -ZoomMath.STEP_DELTA,
                                            minScale = minScale,
                                            maxScale = maxScale
                                        )
                                        val snapped = if (abs(next - 1.0f) <= 0.03f) 1.0f else next
                                        applyScaleAndOffset(snapped, if (snapped <= 1.01f) Offset.Zero else targetOffset)
                                    }
                                    .testTag("${testTagPrefix}_pill_out"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Remove,
                                    contentDescription = "ज़ूम आउट (Zoom Out)",
                                    tint = if (canZoomOut) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 34.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { resetZoom() }
                                    .padding(horizontal = 8.dp)
                                    .testTag("${testTagPrefix}_pill_percent"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = ZoomMath.formatPercent(targetScale),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = canZoomIn) {
                                        val next = ZoomMath.stepScale(
                                            currentScale = targetScale,
                                            delta = ZoomMath.STEP_DELTA,
                                            minScale = minScale,
                                            maxScale = maxScale
                                        )
                                        val snapped = if (abs(next - 1.0f) <= 0.03f) 1.0f else next
                                        applyScaleAndOffset(snapped, if (snapped <= 1.01f) Offset.Zero else targetOffset)
                                    }
                                    .testTag("${testTagPrefix}_pill_in"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "ज़ूम इन (Zoom In)",
                                    tint = if (canZoomIn) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 34.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { resetZoom() }
                                    .padding(horizontal = 8.dp)
                                    .testTag("${testTagPrefix}_pill_reset"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.RestartAlt,
                                        contentDescription = "100% रीसेट (Reset Zoom)",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Reset",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.secondary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Reusable Compose container supporting:
 * - 2-finger pinch-to-zoom (`1.0x` to `3.0x`)
 * - Single-finger pan/drag ONLY when zoomed in (`scale > 1.0x`), passing normal scrolling
 *   cleanly to nested `LazyColumn` / `verticalScroll` / `horizontalScroll` lists when at `1.0x`
 * - Double-tap to toggle smoothly between `1.0x` and `2.0x`
 * - Compact floating control pill (`-` | `100%` | `+` | `Reset`) in the bottom-right corner
 */
@Composable
fun ZoomableContainer(
    modifier: Modifier = Modifier,
    minScale: Float = ZoomMath.MIN_SCALE,
    maxScale: Float = ZoomMath.MAX_SCALE,
    doubleTapScale: Float = ZoomMath.DOUBLE_TAP_SCALE,
    showControls: Boolean = true,
    pillBottomPadding: Dp = 14.dp,
    pillEndPadding: Dp = 14.dp,
    testTagPrefix: String = "zoomable",
    content: @Composable BoxScope.() -> Unit
) {
    val zoomRegistry = LocalZoomScopeRegistry.current
    val registrationId = remember(zoomRegistry) { zoomRegistry?.allocateId() ?: -1 }
    if (zoomRegistry != null && registrationId >= 0) {
        DisposableEffect(zoomRegistry, registrationId) {
            onDispose { zoomRegistry.unregister(registrationId) }
        }
    }

    var targetScale by remember(minScale, maxScale) { mutableFloatStateOf(minScale) }
    var targetOffset by remember { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var isGestureActive by remember { mutableStateOf(false) }

    val displayedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = if (isGestureActive) {
            snap()
        } else {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        },
        label = "zoomable_scale"
    )
    val displayedOffset by animateOffsetAsState(
        targetValue = targetOffset,
        animationSpec = if (isGestureActive) {
            snap()
        } else {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        },
        label = "zoomable_offset"
    )

    val applyScaleAndOffset: (Float, Offset) -> Unit = { newScale, newOffset ->
        val clampedScale = ZoomMath.clampScale(newScale, minScale, maxScale)
        val clampedOffset = ZoomMath.clampOffset(
            offset = newOffset,
            scale = clampedScale,
            viewportWidth = viewportSize.width.toFloat(),
            viewportHeight = viewportSize.height.toFloat()
        )
        targetScale = clampedScale
        targetOffset = clampedOffset
    }

    val resetZoom: () -> Unit = {
        isGestureActive = false
        targetScale = minScale
        targetOffset = Offset.Zero
    }

    Box(
        modifier = modifier
            .clipToBounds()
            .onGloballyPositioned { coords ->
                if (zoomRegistry != null && registrationId >= 0) {
                    zoomRegistry.updateBounds(registrationId, coords.boundsInRoot())
                }
            }
            .onSizeChanged { newSize ->
                viewportSize = newSize
                targetOffset = ZoomMath.clampOffset(
                    offset = targetOffset,
                    scale = targetScale,
                    viewportWidth = newSize.width.toFloat(),
                    viewportHeight = newSize.height.toFloat()
                )
            }
            .pointerInput(minScale, maxScale, doubleTapScale) {
                detectTapGestures(
                    onDoubleTap = { tapOffset ->
                        isGestureActive = false
                        val next = ZoomMath.nextDoubleTapScale(
                            currentScale = targetScale,
                            minScale = minScale,
                            doubleTapScale = doubleTapScale,
                            maxScale = maxScale
                        )
                        if (next <= minScale + 0.02f) {
                            targetScale = minScale
                            targetOffset = Offset.Zero
                        } else {
                            val centerX = viewportSize.width / 2f
                            val centerY = viewportSize.height / 2f
                            val focalOffset = Offset(
                                x = (centerX - tapOffset.x) * (next - 1f),
                                y = (centerY - tapOffset.y) * (next - 1f)
                            )
                            applyScaleAndOffset(next, focalOffset)
                        }
                    }
                )
            }
            .pointerInput(minScale, maxScale) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var panExceededSlop = false
                    var accumulatedPan = Offset.Zero
                    var wasPinching = false

                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val pressedPointers = event.changes.count { it.pressed }
                        if (pressedPointers >= 2) {
                            wasPinching = true
                            isGestureActive = true
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = true)
                            if (abs(zoomChange - 1f) > 0.001f || panChange != Offset.Zero) {
                                val updatedScale = ZoomMath.clampScale(
                                    targetScale * zoomChange,
                                    minScale,
                                    maxScale
                                )
                                val updatedOffset = ZoomMath.computeFocalPinchOffset(
                                    currentOffset = targetOffset,
                                    currentScale = targetScale,
                                    targetScale = updatedScale,
                                    centroid = centroid,
                                    panChange = panChange,
                                    viewportWidth = viewportSize.width.toFloat(),
                                    viewportHeight = viewportSize.height.toFloat()
                                )
                                targetScale = updatedScale
                                targetOffset = updatedOffset
                            }
                            event.changes.forEach { change ->
                                if (change.positionChanged()) change.consume()
                            }
                        } else if (pressedPointers == 1 && !wasPinching && targetScale > minScale + 0.02f) {
                            val panChange = event.calculatePan()
                            if (!panExceededSlop) {
                                accumulatedPan += panChange
                                if (accumulatedPan.getDistance() > touchSlop) {
                                    panExceededSlop = true
                                    isGestureActive = true
                                    applyScaleAndOffset(targetScale, targetOffset + accumulatedPan)
                                    event.changes.forEach { change ->
                                        if (change.positionChanged()) change.consume()
                                    }
                                }
                            } else if (panChange != Offset.Zero) {
                                isGestureActive = true
                                applyScaleAndOffset(targetScale, targetOffset + panChange)
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                            }
                        }
                        // When 1 finger and at min scale: intentionally do NOT consume so parent lists scroll normally.
                    } while (event.changes.any { it.pressed })

                    isGestureActive = false
                }
            }
            .testTag("${testTagPrefix}_container")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = displayedScale
                    scaleY = displayedScale
                    translationX = displayedOffset.x
                    translationY = displayedOffset.y
                }
        ) {
            content()
        }

        if (showControls) {
            val isZoomed = targetScale > minScale + 0.02f || targetOffset != Offset.Zero
            val canZoomOut = targetScale > minScale + 0.02f
            val canZoomIn = targetScale < maxScale - 0.02f
            val currentDensity = LocalDensity.current

            // Keep pill typography compact so it never overflows or clips even at 150% app zoom
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = currentDensity.density,
                    fontScale = currentDensity.fontScale.coerceIn(0.85f, 1.10f)
                )
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    tonalElevation = 6.dp,
                    shadowElevation = 6.dp,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = pillEndPadding, bottom = pillBottomPadding)
                        .testTag("${testTagPrefix}_control_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable(enabled = canZoomOut) {
                                    isGestureActive = false
                                    val next = ZoomMath.stepScale(
                                        currentScale = targetScale,
                                        delta = -ZoomMath.STEP_DELTA,
                                        minScale = minScale,
                                        maxScale = maxScale
                                    )
                                    applyScaleAndOffset(next, targetOffset)
                                }
                                .testTag("${testTagPrefix}_pill_out"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Remove,
                                contentDescription = "ज़ूम आउट (Zoom Out)",
                                tint = if (canZoomOut) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .heightIn(min = 34.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    isGestureActive = false
                                    val next = ZoomMath.nextDoubleTapScale(
                                        currentScale = targetScale,
                                        minScale = minScale,
                                        doubleTapScale = doubleTapScale,
                                        maxScale = maxScale
                                    )
                                    applyScaleAndOffset(next, if (next <= minScale + 0.02f) Offset.Zero else targetOffset)
                                }
                                .padding(horizontal = 6.dp)
                                .testTag("${testTagPrefix}_pill_percent"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = ZoomMath.formatPercent(targetScale),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isZoomed) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable(enabled = canZoomIn) {
                                    isGestureActive = false
                                    val next = ZoomMath.stepScale(
                                        currentScale = targetScale,
                                        delta = ZoomMath.STEP_DELTA,
                                        minScale = minScale,
                                        maxScale = maxScale
                                    )
                                    applyScaleAndOffset(next, targetOffset)
                                }
                                .testTag("${testTagPrefix}_pill_in"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "ज़ूम इन (Zoom In)",
                                tint = if (canZoomIn) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .heightIn(min = 34.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = isZoomed) {
                                    resetZoom()
                                }
                                .padding(horizontal = 6.dp)
                                .testTag("${testTagPrefix}_pill_reset"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.RestartAlt,
                                    contentDescription = "ज़ूम रीसेट (Reset Zoom)",
                                    tint = if (isZoomed) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
                                    },
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Reset",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isZoomed) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
                                    },
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full-screen interactive pinch-to-zoom & double-tap viewer for student, teacher, staff,
 * and ID card profile photos.
 */
@Composable
fun FullScreenZoomablePhotoDialog(
    personName: String,
    subtitle: String = "",
    photoBase64: String = "",
    photoUrl: String = "",
    onDismiss: () -> Unit
) {
    val decodedBitmap = remember(photoBase64) {
        val raw = photoBase64.trim()
        if (raw.isBlank()) {
            null
        } else {
            runCatching {
                val clean = raw.substringAfter("base64,", raw).trim()
                val bytes = Base64.decode(clean, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Surface(
            color = Color.Black,
            modifier = Modifier
                .fillMaxSize()
                .testTag("fullscreen_zoomable_photo_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.78f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = personName.ifBlank { "प्रोफ़ाइल फोटो (Profile Photo)" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("fullscreen_photo_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "फोटो बंद करें (Close Photo)",
                            tint = Color.White
                        )
                    }
                }

                ZoomableContainer(
                    minScale = 1.0f,
                    maxScale = 3.0f,
                    doubleTapScale = 2.0f,
                    showControls = true,
                    testTagPrefix = "fullscreen_photo_zoom",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            decodedBitmap != null -> {
                                Image(
                                    bitmap = decodedBitmap,
                                    contentDescription = "$personName पूर्ण फोटो",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            photoUrl.isNotBlank() -> {
                                AsyncImage(
                                    model = photoUrl,
                                    contentDescription = "$personName पूर्ण फोटो",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            else -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.White.copy(alpha = 0.14f),
                                        modifier = Modifier.size(120.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Person,
                                                contentDescription = null,
                                                tint = Color.White.copy(alpha = 0.85f),
                                                modifier = Modifier.size(64.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "प्रोफ़ाइल फोटो अपलोड नहीं है",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White.copy(alpha = 0.8f),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "पिंच या डबल-टैप करके ज़ूम करें • Pinch or Double-tap to Zoom",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    }
}
