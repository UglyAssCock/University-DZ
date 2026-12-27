package com.universitydz.app.ui.reader

import android.graphics.Bitmap
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private const val MIN_SCALE = 1f
private const val MAX_SCALE = 5f
private const val DOUBLE_TAP_SCALE = 2.4f

/** White space under a page, relative to its width, so that it zooms together with the page. */
private const val GAP_RATIO = 0.02f

/** Zoom and position. The list holds the vertical position, [panX] the horizontal one. */
@Stable
class PdfViewerState(val list: LazyListState, private val ratios: FloatArray) {

    var scale by mutableFloatStateOf(1f)
        private set
    var panX by mutableFloatStateOf(0f)
        private set
    var viewportWidth by mutableIntStateOf(0)

    /** Space above the first page, under the title bar. It does not zoom. */
    var topPadding by mutableIntStateOf(0)
    private var animation: Job? = null

    val pageCount: Int get() = ratios.size

    /** Index of the page under the middle of the screen. */
    val currentPage: Int
        get() {
            val info = list.layoutInfo
            val middle = (info.viewportStartOffset + info.viewportEndOffset) / 2
            return info.visibleItemsInfo.lastOrNull { it.offset <= middle }?.index
                ?: list.firstVisibleItemIndex
        }

    /** Position in the document, from 0 to 1. */
    val progress: Float
        get() {
            val info = list.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()
            if (last != null && last.index == pageCount - 1 &&
                last.offset + last.size <= info.viewportEndOffset - info.afterContentPadding
            ) {
                return 1f
            }
            val within = list.firstVisibleItemScrollOffset / pageHeight(list.firstVisibleItemIndex)
            return ((list.firstVisibleItemIndex + within) / max(1, pageCount - 1)).coerceIn(0f, 1f)
        }

    private fun pageHeight(page: Int): Float =
        max(1f, viewportWidth * scale * (ratios[page] + GAP_RATIO))

    private fun clampPan(value: Float): Float {
        val extra = viewportWidth * (scale - 1f)
        return if (extra <= 0f) extra / 2 else value.coerceIn(0f, extra)
    }

    /** Horizontal drag. Returns the distance really used, so that a fling stops at the edge. */
    fun panBy(delta: Float): Float {
        val before = panX
        panX = clampPan(panX - delta)
        return before - panX
    }

    /** Scales around [center], which stays under the fingers, then follows [pan]. */
    fun zoomBy(factor: Float, center: Offset, pan: Offset = Offset.Zero) {
        // Beyond the limits the pages still move, with growing resistance.
        val beyond = scale < MIN_SCALE && factor < 1f || scale > MAX_SCALE && factor > 1f
        val target = (scale * if (beyond) factor.pow(0.3f) else factor)
            .coerceIn(MIN_SCALE * 0.7f, MAX_SCALE * 1.3f)
        zoomTo(target, center, pan)
    }

    private fun zoomTo(target: Float, center: Offset, pan: Offset) {
        val factor = target / scale
        val centerY = center.y - topPadding
        val y = (list.firstVisibleItemScrollOffset + centerY) * factor - centerY - pan.y
        val x = (panX + center.x) * factor - center.x - pan.x
        scale = target
        panX = clampPan(x)
        list.requestScrollToItem(list.firstVisibleItemIndex, y.roundToInt())
    }

    fun animateZoom(scope: CoroutineScope, target: Float, center: Offset) {
        animation?.cancel()
        animation = scope.launch {
            animate(
                initialValue = scale,
                targetValue = target,
                animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow, 0.001f),
            ) { value, _ -> zoomTo(value, center, Offset.Zero) }
        }
    }

    fun stopAnimation() {
        animation?.cancel()
    }

    /** Springs back when a pinch ended beyond the limits. */
    fun settle(scope: CoroutineScope, center: Offset) {
        val target = scale.coerceIn(MIN_SCALE, MAX_SCALE)
        if (target != scale) animateZoom(scope, target, center)
    }

    fun toggleZoom(scope: CoroutineScope, center: Offset) =
        animateZoom(scope, if (scale > 1.05f) MIN_SCALE else DOUBLE_TAP_SCALE, center)

    fun jumpTo(page: Int) = list.requestScrollToItem(page.coerceIn(0, pageCount - 1))

    fun jumpTo(progress: Float) {
        val position = progress.coerceIn(0f, 1f) * (pageCount - 1)
        val page = position.toInt().coerceAtMost(pageCount - 1)
        list.requestScrollToItem(page, ((position - page) * pageHeight(page)).roundToInt())
    }
}

@Composable
fun rememberPdfViewerState(document: PdfDocument): PdfViewerState {
    val list = rememberLazyListState()
    return remember(document) { PdfViewerState(list, document.ratios) }
}

@Composable
fun PdfViewer(
    document: PdfDocument,
    state: PdfViewerState,
    onTap: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val currentOnTap by rememberUpdatedState(onTap)
    // Zoom arithmetic counts from the left edge, so the viewer ignores the Arabic direction.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
            val viewport = constraints.maxWidth
            state.viewportWidth = viewport
            state.topPadding = with(LocalDensity.current) { contentPadding.calculateTopPadding().roundToPx() }
            // Pages stretch during a pinch and are drawn again, sharply, once it pauses.
            var renderWidth by remember(viewport) { mutableIntStateOf((viewport * state.scale).roundToInt()) }
            LaunchedEffect(viewport) {
                snapshotFlow { state.scale }.collectLatest { scale ->
                    delay(160)
                    renderWidth = (viewport * scale.coerceIn(MIN_SCALE, MAX_SCALE)).roundToInt()
                }
            }
            val horizontal = rememberScrollableState { state.panBy(it) }
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(state) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            state.stopAnimation()
                            var center = Offset.Zero
                            var pinched = false
                            do {
                                // The initial pass sees two fingers before the list can scroll.
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (event.changes.count { it.pressed } >= 2) {
                                    val centroid = event.calculateCentroid()
                                    if (centroid.isSpecified) {
                                        state.stopAnimation()
                                        center = centroid
                                        pinched = true
                                        state.zoomBy(event.calculateZoom(), centroid, event.calculatePan())
                                    }
                                    event.changes.forEach { it.consume() }
                                } else if (pinched) {
                                    pinched = false
                                    state.settle(scope, center)
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                    .pointerInput(state) {
                        detectTapGestures(
                            onTap = { currentOnTap() },
                            onDoubleTap = { state.toggleZoom(scope, it) },
                        )
                    }
                    .scrollable(horizontal, Orientation.Horizontal, enabled = state.scale > 1f),
            ) {
                LazyColumn(
                    state = state.list,
                    contentPadding = contentPadding,
                    modifier = Modifier.layout { measurable, constraints ->
                        val width = (constraints.maxWidth * state.scale).roundToInt()
                        val placeable = measurable.measure(Constraints.fixed(width, constraints.maxHeight))
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            placeable.place(-state.panX.roundToInt(), 0)
                        }
                    },
                ) {
                    items(document.pageCount) { page -> PdfPage(document, page, renderWidth) }
                }
            }
            if (document.pageCount > 2) {
                FastScroller(state, constraints.maxHeight)
            }
        }
    }
}

@Composable
private fun PdfPage(document: PdfDocument, page: Int, renderWidth: Int) {
    var bitmap by remember(document, page) {
        mutableStateOf<Bitmap?>(document.cached(page, renderWidth))
    }
    LaunchedEffect(document, page, renderWidth) {
        document.render(page, renderWidth)?.let { bitmap = it }
    }
    val ratio = document.ratios[page]
    Box(
        Modifier.layout { measurable, constraints ->
            val width = constraints.maxWidth
            val height = (width * ratio).roundToInt()
            val placeable = measurable.measure(Constraints.fixed(width, height))
            layout(width, height + (width * GAP_RATIO).roundToInt()) { placeable.place(0, 0) }
        }.background(Color.White),
    ) {
        bitmap?.let {
            Image(
                it.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.FillBounds,
            )
        }
    }
}

/** The thumb on the right edge. It appears while scrolling and can be dragged through the file. */
@Composable
private fun BoxScope.FastScroller(state: PdfViewerState, viewportHeight: Int) {
    val density = LocalDensity.current
    val thumbHeight = with(density) { 56.dp.toPx() }
    val margin = with(density) { 96.dp.toPx() }
    val track = (viewportHeight - thumbHeight - 2 * margin).coerceAtLeast(1f)

    var dragging by remember { mutableStateOf(false) }
    var dragPosition by remember { mutableFloatStateOf(0f) }
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(state) {
        snapshotFlow {
            Triple(
                state.list.firstVisibleItemIndex,
                state.list.firstVisibleItemScrollOffset,
                dragging || state.list.isScrollInProgress,
            )
        }.distinctUntilChanged().collectLatest { (_, _, active) ->
            visible = true
            if (!active) {
                delay(2_000)
                visible = false
            }
        }
    }
    val alpha by animateFloatAsState(
        if (visible) 1f else 0f,
        tween(if (visible) 120 else 260),
        label = "thumb",
    )
    val position = { if (dragging) dragPosition else state.progress }

    Box(
        Modifier
            .align(Alignment.TopEnd)
            .offset { IntOffset(0, (margin + position() * track).roundToInt()) }
            .graphicsLayer { this.alpha = alpha }
            .size(width = 40.dp, height = 56.dp)
            .then(
                if (!visible) Modifier else Modifier.pointerInput(state, track) {
                    detectVerticalDragGestures(
                        onDragStart = {
                            state.stopAnimation()
                            dragPosition = state.progress
                            dragging = true
                        },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false },
                    ) { change, amount ->
                        change.consume()
                        dragPosition = (dragPosition + amount / track).coerceIn(0f, 1f)
                        state.jumpTo(dragPosition)
                    }
                },
            ),
        contentAlignment = Alignment.CenterEnd,
    ) {
        val width by animateFloatAsState(if (dragging) 10f else 6f, label = "thumb width")
        Surface(
            Modifier.padding(end = 5.dp, top = 4.dp, bottom = 4.dp).width(width.dp).fillMaxHeight(),
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.primary,
            shadowElevation = 2.dp,
            content = {},
        )
    }
    if (dragging) {
        Surface(
            Modifier
                .align(Alignment.TopEnd)
                .offset { IntOffset(-52.dp.roundToPx(), (margin + position() * track).roundToInt() + 8.dp.roundToPx()) },
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.inverseSurface,
        ) {
            Text(
                "${state.currentPage + 1}",
                Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}
