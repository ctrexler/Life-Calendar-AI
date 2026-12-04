package com.ctrexler.lifecalendarai.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ctrexler.lifecalendarai.model.TimelineCategory
import com.ctrexler.lifecalendarai.model.TimelineEvent
import com.ctrexler.lifecalendarai.model.ZoomGranularity
import com.ctrexler.lifecalendarai.util.TimeScale
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private data class SpanPlacement(
    val event: TimelineEvent,
    val category: TimelineCategory,
    val lane: Int,
    val rawTopY: Float,
    val rawBottomY: Float,
)

private data class RightEventPlacement(
    val event: TimelineEvent,
    val category: TimelineCategory,
    val rawY: Float,
    val cardTopY: Float,
)

@Composable
fun TimelineCanvas(
    categoriesById: Map<String, TimelineCategory>,
    events: List<TimelineEvent>,
    selectedCategoryId: String?,
    birthDateEpochMillis: Long?,
    onEventClick: (TimelineEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val decaySpec = rememberSplineBasedDecay<Float>()

    var centerEpochMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val zoomAnim = remember { Animatable(ZoomGranularity.YEAR.defaultPixelsPerDay) }
    var activeMotionJob by remember { mutableStateOf<Job?>(null) }

    val pixelsPerDay = zoomAnim.value
    val granularity = TimeScale.granularityFor(pixelsPerDay)

    val spanEvents = remember(events, categoriesById, selectedCategoryId) {
        events.filter { ev ->
            val cat = categoriesById[ev.categoryId] ?: return@filter false
            val allowRail = selectedCategoryId != null || cat.settings.showOnLeftRail
            ev.spanVertically && ev.endEpochMillis != null && allowRail
        }.sortedBy { it.startEpochMillis }
    }

    val feedEvents = remember(events, categoriesById, selectedCategoryId) {
        events.filter { ev ->
            val cat = categoriesById[ev.categoryId] ?: return@filter false
            val allowRail = selectedCategoryId != null || cat.settings.showOnLeftRail
            !(ev.spanVertically && ev.endEpochMillis != null && allowRail)
        }.sortedBy { it.startEpochMillis }
    }

    fun animateZoomTo(targetPixelsPerDay: Float) {
        val clamped = targetPixelsPerDay.coerceIn(
            TimeScale.MIN_PIXELS_PER_DAY,
            TimeScale.MAX_PIXELS_PER_DAY,
        )
        activeMotionJob?.cancel()
        activeMotionJob = scope.launch {
            zoomAnim.animateTo(
                targetValue = clamped,
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
            )
        }
    }

    fun animateCenterTo(targetEpochMillis: Long) {
        activeMotionJob?.cancel()
        val startEpoch = centerEpochMillis
        val deltaMillis = (targetEpochMillis - startEpoch).toDouble()
        activeMotionJob = scope.launch {
            val progress = Animatable(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
            ) {
                centerEpochMillis = startEpoch + (deltaMillis * value).toLong()
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val viewportWidthPx = constraints.maxWidth.toFloat()
        val viewportHeightPx = constraints.maxHeight.toFloat()
        val axisWidthDp = 88.dp
        val axisWidthPx = with(density) { axisWidthDp.toPx() }

        val visibleStartMillis = TimeScale.yToEpoch(0f, centerEpochMillis, pixelsPerDay, viewportHeightPx)
        val visibleEndMillis = TimeScale.yToEpoch(viewportHeightPx, centerEpochMillis, pixelsPerDay, viewportHeightPx)

        val ticks = remember(visibleStartMillis, visibleEndMillis, granularity, pixelsPerDay) {
            TimeScale.generateTicks(visibleStartMillis, visibleEndMillis, granularity, pixelsPerDay)
        }

        // Compute visible left-rail span lanes
        val visibleSpans = remember(spanEvents, visibleStartMillis, visibleEndMillis, centerEpochMillis, pixelsPerDay, viewportHeightPx) {
            val active = spanEvents.filter { ev ->
                val end = ev.endEpochMillis ?: ev.startEpochMillis
                end >= visibleStartMillis && ev.startEpochMillis <= visibleEndMillis
            }
            val laneEndMillis = mutableListOf<Long>()
            active.mapNotNull { ev ->
                val cat = categoriesById[ev.categoryId] ?: return@mapNotNull null
                val end = ev.endEpochMillis ?: ev.startEpochMillis
                var assignedLane = laneEndMillis.indexOfFirst { it < ev.startEpochMillis }
                if (assignedLane == -1) {
                    assignedLane = laneEndMillis.size
                    laneEndMillis.add(end)
                } else {
                    laneEndMillis[assignedLane] = end
                }
                SpanPlacement(
                    event = ev,
                    category = cat,
                    lane = assignedLane.coerceAtMost(2),
                    rawTopY = TimeScale.epochToY(ev.startEpochMillis, centerEpochMillis, pixelsPerDay, viewportHeightPx),
                    rawBottomY = TimeScale.epochToY(end, centerEpochMillis, pixelsPerDay, viewportHeightPx),
                )
            }
        }

        val laneCount = (visibleSpans.maxOfOrNull { it.lane + 1 } ?: 0).coerceIn(0, 3)
        val singleLaneWidthDp = if (laneCount <= 1) 56.dp else 40.dp
        val laneGapDp = 4.dp
        val railWidthDp = if (laneCount == 0) 0.dp else (singleLaneWidthDp * laneCount + laneGapDp * (laneCount - 1) + 8.dp)
        val railWidthPx = with(density) { railWidthDp.toPx() }
        val rightFeedStartPx = axisWidthPx + railWidthPx + with(density) { 10.dp.toPx() }
        val cardApproxHeightPx = with(density) { 74.dp.toPx() }
        val cardGapPx = with(density) { 8.dp.toPx() }

        // Compute de-overlapped right-side event placements
        val bufferMillis = ((visibleEndMillis - visibleStartMillis) * 0.25).toLong().coerceAtLeast(86_400_000L)
        val visibleRightPlacements = remember(feedEvents, visibleStartMillis, visibleEndMillis, centerEpochMillis, pixelsPerDay, viewportHeightPx) {
            val candidates = feedEvents.filter {
                it.startEpochMillis in (visibleStartMillis - bufferMillis)..(visibleEndMillis + bufferMillis)
            }
            var prevBottom = -1000f
            candidates.mapNotNull { ev ->
                val cat = categoriesById[ev.categoryId] ?: return@mapNotNull null
                val rawY = TimeScale.epochToY(ev.startEpochMillis, centerEpochMillis, pixelsPerDay, viewportHeightPx)
                val idealTop = rawY - cardApproxHeightPx * 0.4f
                val cardTop = maxOf(idealTop, prevBottom + cardGapPx)
                prevBottom = cardTop + cardApproxHeightPx
                RightEventPlacement(
                    event = ev,
                    category = cat,
                    rawY = rawY,
                    cardTopY = cardTop,
                )
            }.filter { it.cardTopY < viewportHeightPx + 120f && it.cardTopY + cardApproxHeightPx > -120f }
        }

        val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
        val majorGridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        val axisLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        val nowColor = MaterialTheme.colorScheme.primary

        // Gesture layer (pan + fling + pinch-to-zoom)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(viewportHeightPx) {
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val firstDown = awaitFirstDown(requireUnconsumed = false)
                        activeMotionJob?.cancel()
                        val velocityTracker = VelocityTracker()
                        var totalDragY = 0f
                        var pastSlop = false
                        var usedMultiTouch = false

                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break

                            if (pressed.size >= 2) {
                                usedMultiTouch = true
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val centroid = event.calculateCentroid(useCurrent = true)
                                val currentPpd = zoomAnim.value
                                val newPpd = (currentPpd * zoomChange).coerceIn(
                                    TimeScale.MIN_PIXELS_PER_DAY,
                                    TimeScale.MAX_PIXELS_PER_DAY,
                                )
                                val anchorEpoch = TimeScale.yToEpoch(
                                    centroid.y,
                                    centerEpochMillis,
                                    currentPpd,
                                    viewportHeightPx,
                                )
                                scope.launch { zoomAnim.snapTo(newPpd) }
                                val newPixelsPerMillis = newPpd / TimeScale.MILLIS_PER_DAY
                                val shiftedCenter = anchorEpoch - (((centroid.y + panChange.y) - viewportHeightPx / 2.0) / newPixelsPerMillis).toLong()
                                centerEpochMillis = shiftedCenter
                                event.changes.forEach { it.consume() }
                            } else {
                                val change = pressed.first()
                                val dy = change.positionChange().y
                                totalDragY += dy
                                if (!pastSlop && abs(totalDragY) > touchSlop) {
                                    pastSlop = true
                                }
                                if (pastSlop && abs(dy) > 0f) {
                                    val pixelsPerMillis = zoomAnim.value / TimeScale.MILLIS_PER_DAY
                                    centerEpochMillis -= (dy / pixelsPerMillis).toLong()
                                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                                    change.consume()
                                }
                            }
                        }

                        if (!usedMultiTouch && pastSlop) {
                            val vy = velocityTracker.calculateVelocity().y
                            if (abs(vy) > 80f) {
                                activeMotionJob = scope.launch {
                                    var lastVal = 0f
                                    AnimationState(initialValue = 0f, initialVelocity = vy).animateDecay(decaySpec) {
                                        val delta = value - lastVal
                                        lastVal = value
                                        val pixelsPerMillis = zoomAnim.value / TimeScale.MILLIS_PER_DAY
                                        centerEpochMillis -= (delta / pixelsPerMillis).toLong()
                                    }
                                }
                            }
                        }
                    }
                },
        ) {
            // 1. Background grid, axis line, NOW line, and event connector lines
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Vertical axis divider
                drawLine(
                    color = axisLineColor,
                    start = Offset(axisWidthPx, 0f),
                    end = Offset(axisWidthPx, size.height),
                    strokeWidth = 1.5.dp.toPx(),
                )

                // Time ticks
                ticks.forEach { tick ->
                    val y = TimeScale.epochToY(tick.epochMillis, centerEpochMillis, pixelsPerDay, viewportHeightPx)
                    if (y in -20f..(size.height + 20f)) {
                        drawLine(
                            color = if (tick.isMajor) majorGridColor else gridColor,
                            start = Offset(axisWidthPx, y),
                            end = Offset(size.width, y),
                            strokeWidth = if (tick.isMajor) 1.dp.toPx() else 0.75.dp.toPx(),
                        )
                    }
                }

                // NOW indicator
                val nowY = TimeScale.epochToY(System.currentTimeMillis(), centerEpochMillis, pixelsPerDay, viewportHeightPx)
                if (nowY in -10f..(size.height + 10f)) {
                    drawLine(
                        color = nowColor.copy(alpha = 0.75f),
                        start = Offset(axisWidthPx, nowY),
                        end = Offset(size.width, nowY),
                        strokeWidth = 2.dp.toPx(),
                    )
                    drawCircle(
                        color = nowColor,
                        radius = 5.dp.toPx(),
                        center = Offset(axisWidthPx, nowY),
                    )
                }

                // Connector lines from axis to right-side event cards
                val anchorX = axisWidthPx + railWidthPx
                visibleRightPlacements.forEach { item ->
                    val cardCenterY = item.cardTopY + cardApproxHeightPx * 0.4f
                    val path = Path().apply {
                        moveTo(axisWidthPx, item.rawY)
                        cubicTo(
                            anchorX,
                            item.rawY,
                            anchorX,
                            cardCenterY,
                            rightFeedStartPx,
                            cardCenterY,
                        )
                    }
                    drawPath(
                        path = path,
                        color = item.category.color.copy(alpha = 0.55f),
                        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
                    )
                    drawCircle(
                        color = item.category.color,
                        radius = 4.dp.toPx(),
                        center = Offset(axisWidthPx, item.rawY),
                    )
                }
            }

            // 2. Left Time & Age Axis Labels
            ticks.forEach { tick ->
                val y = TimeScale.epochToY(tick.epochMillis, centerEpochMillis, pixelsPerDay, viewportHeightPx)
                if (y in -40f..(viewportHeightPx + 40f)) {
                    val showAgeOnTick = when (granularity) {
                        ZoomGranularity.YEAR,
                        ZoomGranularity.MONTH,
                        ZoomGranularity.DAY -> true
                        ZoomGranularity.HOUR,
                        ZoomGranularity.MINUTE -> tick.subLabel != null
                    }
                    val ageLabel = if (showAgeOnTick) {
                        TimeScale.formatAge(tick.epochMillis, birthDateEpochMillis, granularity)
                    } else {
                        null
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier
                            .width(axisWidthDp - 8.dp)
                            .offset { IntOffset(4, (y - 14f).roundToInt()) },
                    ) {
                        Text(
                            text = tick.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (tick.isMajor) FontWeight.Bold else FontWeight.Medium,
                            color = if (tick.isMajor) {
                                MaterialTheme.colorScheme.onBackground
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                        )
                        if (tick.subLabel != null) {
                            Text(
                                text = tick.subLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                            )
                        }
                        if (ageLabel != null) {
                            Text(
                                text = ageLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // 3. Left Rail Vertical Span Bars (e.g., Homes / Eras)
            visibleSpans.forEach { span ->
                val clampedTop = span.rawTopY.coerceAtLeast(-24f)
                val clampedBottom = span.rawBottomY.coerceAtMost(viewportHeightPx + 24f)
                val barHeightPx = (clampedBottom - clampedTop).coerceAtLeast(with(density) { 26.dp.toPx() })
                val barHeightDp = with(density) { barHeightPx.toDp() }
                val xOffsetPx = axisWidthPx + with(density) {
                    (4.dp + (singleLaneWidthDp + laneGapDp) * span.lane).toPx()
                }
                val stickyLabelOffsetPx = (if (span.rawTopY < 16f) -span.rawTopY + 16f else 10f)
                    .coerceIn(8f, (barHeightPx - with(density) { 48.dp.toPx() }).coerceAtLeast(8f))
                val maxLabelHeightDp = with(density) {
                    (barHeightPx - stickyLabelOffsetPx - 8f).coerceAtLeast(24f).toDp()
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = span.category.color.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .width(singleLaneWidthDp)
                        .height(barHeightDp)
                        .offset { IntOffset(xOffsetPx.roundToInt(), clampedTop.roundToInt()) }
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onEventClick(span.event) },
                ) {
                    Box(
                        contentAlignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .offset { IntOffset(0, stickyLabelOffsetPx.roundToInt()) }
                                .height(maxLabelHeightDp)
                                .verticalLayout()
                                .rotate(-90f)
                                .padding(horizontal = 4.dp),
                        ) {
                            Text(
                                text = span.event.title,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = span.category.icon.vector,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }
            }

            // 4. Right Side Event Feed Cards
            val cardWidthDp = with(density) { (viewportWidthPx - rightFeedStartPx).coerceAtLeast(120f).toDp() } - 12.dp
            visibleRightPlacements.forEach { placement ->
                TimelineEventCard(
                    event = placement.event,
                    category = placement.category,
                    granularity = granularity,
                    birthDateEpochMillis = birthDateEpochMillis,
                    onClick = { onEventClick(placement.event) },
                    modifier = Modifier
                        .width(cardWidthDp)
                        .offset { IntOffset(rightFeedStartPx.roundToInt(), placement.cardTopY.roundToInt()) },
                )
            }

            // 5. Bottom Floating Zoom & Navigation HUD
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                shadowElevation = 6.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 12.dp, end = 80.dp, top = 8.dp, bottom = 14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                ) {
                    IconButton(
                        onClick = { animateZoomTo(pixelsPerDay / 2.2f) },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom out", modifier = Modifier.size(18.dp))
                    }

                    ZoomGranularity.entries.forEach { level ->
                        val active = granularity == level
                        val pillBg by animateColorAsState(
                            targetValue = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                            label = "zoomPill_${level.name}",
                        )
                        val pillFg by animateColorAsState(
                            targetValue = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            label = "zoomFg_${level.name}",
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(pillBg)
                                .clickable { animateZoomTo(level.defaultPixelsPerDay) }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = level.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = pillFg,
                            )
                        }
                    }

                    IconButton(
                        onClick = { animateZoomTo(pixelsPerDay * 2.2f) },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom in", modifier = Modifier.size(18.dp))
                    }

                    IconButton(
                        onClick = { animateCenterTo(System.currentTimeMillis()) },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            Icons.Rounded.MyLocation,
                            contentDescription = "Jump to Now",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun Modifier.verticalLayout(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(
        constraints.copy(
            minWidth = constraints.minHeight,
            maxWidth = constraints.maxHeight,
            minHeight = constraints.minWidth,
            maxHeight = constraints.maxWidth,
        ),
    )
    layout(placeable.height, placeable.width) {
        placeable.place(
            x = (placeable.height - placeable.width) / 2,
            y = (placeable.width - placeable.height) / 2,
        )
    }
}

@Composable
private fun TimelineEventCard(
    event: TimelineEvent,
    category: TimelineCategory,
    granularity: ZoomGranularity,
    birthDateEpochMillis: Long?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "evCardScale",
    )
    val ageText = TimeScale.formatAge(event.startEpochMillis, birthDateEpochMillis, granularity)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, category.color.copy(alpha = 0.35f)),
        shadowElevation = 2.dp,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(16.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(category.color.copy(alpha = 0.16f)),
            ) {
                Icon(
                    imageVector = category.icon.vector,
                    contentDescription = null,
                    tint = category.color,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = TimeScale.formatDateRange(event.startEpochMillis, event.endEpochMillis, granularity),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (ageText != null) {
                        Text(
                            text = " • $ageText",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
                if (event.notes.isNotBlank()) {
                    Text(
                        text = event.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun Modifier.verticalLayout(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(
        constraints.copy(
            minWidth = constraints.minHeight,
            maxWidth = constraints.maxHeight,
            minHeight = constraints.minWidth,
            maxHeight = constraints.maxWidth,
        ),
    )
    layout(placeable.height, placeable.width) {
        placeable.place(
            x = (placeable.height - placeable.width) / 2,
            y = (placeable.width - placeable.height) / 2,
        )
    }
}
