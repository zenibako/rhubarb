/*
 * Paged lists and the ▲/▼ pill scrollbar, adapted from MMD's LazyColumnMMD
 * (mmd-core/src/androidMain/kotlin/com/mudita/mmd/components/lazy/LazyMMD.kt).
 *
 * Copyright 2025 The Android Open Source Project
 * Based on Material 3. Modified by Mudita Sp. z o.o.
 * Modified for Rhubarb's Kompakt edition: page-per-swipe instead of item steps, a ScrollState
 * variant for plain columns, and no animation anywhere.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package dev.jwise.rhubarb.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.layoutId
import androidx.compose.foundation.background
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.jwise.rhubarb.R
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max

/** No fling: a scroll stops where the finger left it (for the few horizontal strips left). */
object NoFling : FlingBehavior {
    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float = initialVelocity
}

/** A drag this far (px) or more turns one page; shorter drags do nothing. */
private const val PAGE_DRAG_PX = 24f

/**
 * One swipe, one page: a drag up shows the next page, a drag down the previous one, each a
 * screen less one row-ish [overlapPx] so the last line stays for context. Nothing follows the
 * finger, so E Ink redraws once per page.
 */
internal fun Modifier.pageOnDrag(enabled: Boolean, key: Any? = Unit, page: (direction: Int) -> Unit): Modifier =
    if (!enabled) this else pointerInput(key) {
        var total = 0f
        var turned = false
        detectVerticalDragGestures(
            onDragStart = { total = 0f; turned = false },
            onDragEnd = { total = 0f },
            onDragCancel = { total = 0f },
        ) { change, dy ->
            change.consume()
            total += dy
            if (!turned && abs(total) >= PAGE_DRAG_PX) {
                turned = true
                page(if (total < 0) 1 else -1)
            }
        }
    }

/**
 * MMD's paged list: no fling or follow-the-finger scrolling; one swipe turns one page, and the
 * ▲/▼ pill scrollbar sits at the right whenever the list overflows (tap ▲/▼ for a page, hold
 * for the start or end, tap the pill to jump).
 */
@Composable
fun PagedColumn(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    reverseLayout: Boolean = false,
    verticalArrangement: Arrangement.Vertical = if (reverseLayout) Arrangement.Bottom else Arrangement.Top,
    scrollbar: Boolean = true,
    /** Called after every page turn (swipe, ▲/▼, jump), e.g. to stop following the newest item. */
    onPaged: () -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val scrollable by remember { derivedStateOf { state.canScrollBackward || state.canScrollForward } }
    var viewport by remember { mutableStateOf(0) }
    suspend fun turnPage(direction: Int) {
        if (reverseLayout) { state.scrollBy(-direction * (viewport * 0.85f)); return }
        val info = state.layoutInfo
        val visible = info.visibleItemsInfo
        if (visible.isEmpty()) return
        val first = visible.first()
        if (direction > 0) {
            // The first row that isn't wholly on screen becomes the top row: no row is ever cut.
            val cut = visible.firstOrNull { it.offset + it.size > info.viewportEndOffset }
            // A row taller than the screen is read a screen at a time instead of skipped.
            if (cut != null && cut.index == first.index) { state.scrollBy(viewport * 0.85f); return }
            state.scrollToItem(nextLazyStart(info) ?: (visible.last().index + 1))
        } else {
            // Back a screen, then line the top up with the start of a row (unless that row is
            // taller than the screen, which is then read a screen at a time). Never back onto
            // the row the page started from: then take the row above whole instead.
            val start = first.index
            state.scrollBy(-(viewport * 0.85f))
            state.layoutInfo.visibleItemsInfo.firstOrNull()?.let { f ->
                if (f.offset < 0 && f.size <= viewport) state.scrollToItem(if (f.index + 1 < start) f.index + 1 else f.index)
            }
        }
    }
    fun page(direction: Int) = scope.launch {
        turnPage(direction)
        onPaged()
    }
    val bar = scrollbar && scrollable
    // The list sizes the box (filling it when the caller fills, wrapping a short list in a sheet);
    // the scrollbar then takes the box's height, in a column that the list leaves room for.
    Box(modifier, propagateMinConstraints = true) {
        LazyColumn(
            Modifier.padding(end = if (bar) ScrollbarWidth else 0.dp).onSizeChanged { viewport = it.height }
                .pageOnDrag(scrollable) { page(it) },
            state = state, contentPadding = contentPadding, reverseLayout = reverseLayout,
            verticalArrangement = verticalArrangement, userScrollEnabled = false, content = content,
        )
        // Blank the row cut by the bottom edge (and a heading left above it), taps and all, as
        // PagedScrollColumn does: it is the next page's first row.
        if (!reverseLayout) Box(
            Modifier.matchParentSize().padding(end = if (bar) ScrollbarWidth else 0.dp)
                .layout { m, c ->
                    val info = state.layoutInfo
                    val next = nextLazyStart(info)
                    val item = info.visibleItemsInfo.firstOrNull { it.index == next }
                    val cut = item?.let { (it.offset - info.viewportStartOffset).coerceIn(0, c.maxHeight) } ?: c.maxHeight
                    val p = m.measure(androidx.compose.ui.unit.Constraints.fixed(c.maxWidth, c.maxHeight - cut))
                    layout(c.maxWidth, c.maxHeight) { p.place(0, cut) }
                }
                .background(Paper)
                .clearAndSetSemantics {}
                .pageOnDrag(scrollable) { page(it) }
                .pointerInput(Unit) { detectTapGestures { } },
        )
        if (bar) Row(Modifier.matchParentSize()) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)); PillScrollbar(
            atStart = if (reverseLayout) !state.canScrollForward else !state.canScrollBackward,
            atEnd = if (reverseLayout) !state.canScrollBackward else !state.canScrollForward,
            fraction = { listFraction(state, reverseLayout) },
            onPage = { page(it) },
            onEnd = { toEnd ->
                scope.launch {
                    val n = state.layoutInfo.totalItemsCount
                    if (n == 0) return@launch
                    state.scrollToItem(if (toEnd != reverseLayout) n - 1 else 0, if (toEnd != reverseLayout) Int.MAX_VALUE else 0)
                    onPaged()
                }
            },
            onJump = { f ->
                scope.launch {
                    val n = state.layoutInfo.totalItemsCount
                    if (n > 0) state.scrollToItem(((if (reverseLayout) 1 - f else f) * (n - 1)).toInt().coerceIn(0, n - 1))
                    onPaged()
                }
            },
        ) }
    }
}

/** The scrollbar column: 20 dp chevrons over a 6 dp pill, 4 dp either side. */
private val ScrollbarWidth = 28.dp

/**
 * The item the next page starts on: the first one not wholly on screen, or the heading
 * ([KeepWithNext] content type) just above it. Null when that is the top item (taller than
 * the screen, so it is paged through) or nothing is cut.
 */
private fun nextLazyStart(info: androidx.compose.foundation.lazy.LazyListLayoutInfo): Int? {
    val visible = info.visibleItemsInfo
    val first = visible.firstOrNull() ?: return null
    val cut = visible.firstOrNull { it.offset + it.size > info.viewportEndOffset } ?: return null
    if (cut.index == first.index) return null
    val above = visible.firstOrNull { it.index == cut.index - 1 }
    return if (above != null && above.index != first.index && above.contentType == KeepWithNext) above.index else cut.index
}

/** (start, length) of the visible part of a list, as fractions of the whole. */
private fun listFraction(state: LazyListState, reverse: Boolean): Pair<Float, Float> {
    val (start, len) = lazyFraction(state.layoutInfo)
    return (if (reverse) 1f - len - start else start) to len
}

/**
 * (start, length) of what is on screen, counting part-visible items by the part shown, so a
 * long item paged through still moves the bar.
 */
internal fun lazyFraction(info: androidx.compose.foundation.lazy.LazyListLayoutInfo, minLen: Float = 0.05f): Pair<Float, Float> {
    val n = info.totalItemsCount.coerceAtLeast(1)
    val visible = info.visibleItemsInfo
    if (visible.isEmpty()) return 0f to 1f
    val f = visible.first(); val l = visible.last()
    val from = f.index + (info.viewportStartOffset - f.offset).coerceIn(0, f.size).toFloat() / f.size.coerceAtLeast(1)
    val to = l.index + (info.viewportEndOffset - l.offset).coerceIn(0, l.size).toFloat() / l.size.coerceAtLeast(1)
    val len = ((to - from) / n).coerceIn(minLen, 1f)
    return (from / n).coerceIn(0f, 1f - len) to len
}

/**
 * A plain column that pages instead of scrolling, with the same ▲/▼ pill scrollbar when it
 * overflows. For Settings-style screens that aren't lazy lists. Pages stop on the top of a
 * child (each direct child is a row or heading), so no row is ever cut at the top.
 */
@Composable
fun PagedScrollColumn(
    modifier: Modifier = Modifier,
    state: ScrollState = rememberScrollState(),
    scrollbar: Boolean = true,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var viewport by remember { mutableStateOf(0) }
    val tops = remember { IntArrayRef() }
    val scrollable = state.maxValue > 0
    fun page(direction: Int) = scope.launch {
        val v = state.value
        val target = if (direction > 0) {
            tops.nextStart(v, viewport) ?: state.maxValue
        } else {
            // The page before, as paging forward from the top would have made it.
            tops.starts(viewport).lastOrNull { it < v } ?: 0
        }
        state.scrollTo(target.coerceIn(0, state.maxValue))
    }
    val bar = scrollbar && scrollable
    Box(modifier, propagateMinConstraints = true) {
        androidx.compose.ui.layout.Layout(
            content,
            Modifier.padding(end = if (bar) ScrollbarWidth else 0.dp).onSizeChanged { viewport = it.height }
                .pageOnDrag(scrollable) { page(it) }
                .verticalScroll(state, enabled = false),
        ) { measurables, c ->
            val ps = measurables.map { it.measure(c.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity)) }
            val h = ps.sumOf { it.height }
            val w = c.maxWidth
            val t = IntArray(ps.size); val bt = IntArray(ps.size)
            var y = 0
            ps.forEachIndexed { i, p -> t[i] = y; y += p.height; bt[i] = y }
            tops.tops = t; tops.bottoms = bt
            tops.keepNext = BooleanArray(ps.size) { measurables[it].layoutId == KeepWithNext }
            tops.keepPrev = BooleanArray(ps.size) { measurables[it].layoutId == KeepWithPrevious }
            // Room below the content so the last page can start on a row top too, instead of
            // lining up with the end and showing rows from the page before again.
            val lastStart = if (viewport > 0) tops.starts(viewport).last() else 0
            val total = if (viewport > 0) maxOf(h, lastStart + viewport) else h
            layout(w, total.coerceAtLeast(c.minHeight)) {
                var yy = 0
                ps.forEach { it.placeRelative(0, yy); yy += it.height }
            }
        }
        // Blank out everything from where the next page starts (a row cut by the bottom edge, and
        // a heading left alone above it): a page shows whole rows only, as MMD's lists do. The
        // blank also takes taps and hides the rows from accessibility, so nothing unseen is hit.
        Box(
            Modifier.matchParentSize().padding(end = if (bar) ScrollbarWidth else 0.dp)
                .layout { m, c ->
                    val v = state.value
                    val cut = tops.nextStart(v, c.maxHeight)?.let { it - v }?.coerceIn(0, c.maxHeight) ?: c.maxHeight
                    val p = m.measure(androidx.compose.ui.unit.Constraints.fixed(c.maxWidth, c.maxHeight - cut))
                    layout(c.maxWidth, c.maxHeight) { p.place(0, cut) }
                }
                .background(Paper)
                .clearAndSetSemantics {}
                .pageOnDrag(scrollable) { page(it) }
                .pointerInput(Unit) { detectTapGestures { } },
        )
        if (bar) Row(Modifier.matchParentSize()) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)); PillScrollbar(
            atStart = state.value == 0,
            atEnd = state.value >= state.maxValue,
            fraction = {
                val total = (state.maxValue + viewport).coerceAtLeast(1).toFloat()
                val len = (viewport / total).coerceIn(0.05f, 1f)
                (state.value / total).coerceIn(0f, 1f - len) to len
            },
            onPage = { page(it) },
            onEnd = { toEnd -> scope.launch { state.scrollTo(if (toEnd) state.maxValue else 0) } },
            // A jump lands on the top of the row there, so no row is cut at the top.
            onJump = { f -> scope.launch {
                val to = (f * state.maxValue).toInt()
                state.scrollTo(tops.starts(viewport).lastOrNull { it <= to } ?: 0)
            } },
        ) }
    }
}

private class IntArrayRef {
    var tops = IntArray(0); var bottoms = IntArray(0)
    var keepNext = BooleanArray(0); var keepPrev = BooleanArray(0)

    /**
     * Where the page after the one starting at [v] starts: the top of the first child that
     * doesn't fit, moved back over headings ([KeepWithNext]) and notes ([KeepWithPrevious])
     * that must stay with their neighbour. Null when everything from [v] on fits.
     */
    fun nextStart(v: Int, viewport: Int): Int? {
        val t = tops; val b = bottoms
        // A child taller than the screen is read a screen at a time before moving on.
        val cur = t.indices.firstOrNull { t[it] <= v && b[it] > v }
        if (cur != null && b[cur] > v + viewport) return v + viewport
        var i = t.indices.firstOrNull { b[it] > v + viewport && t[it] > v }
            ?: return if (b.any { it > v + viewport }) v + viewport else null
        while (i > 0 && t[i - 1] > v && (keepNext[i - 1] || keepPrev[i])) i--
        return t[i]
    }

    /** Every page start, paging forward from the top: the one sequence both directions use. */
    fun starts(viewport: Int): List<Int> {
        val out = mutableListOf(0)
        if (viewport <= 0) return out
        while (out.size < 10_000) out += nextStart(out.last(), viewport)?.takeIf { it > out.last() } ?: break
        return out
    }
}

/** Layout id for a [PagedScrollColumn] child (a section heading) that must not end a page. */
const val KeepWithNext = "keepWithNext"

/** Layout id for a [PagedScrollColumn] child (a note under a list) that must not start a page. */
const val KeepWithPrevious = "keepWithPrevious"

/**
 * A 4 dp position strip for reading panes (the terminal), drawn over the right edge: no
 * ▲/▼ and no column, so the text keeps its width. [fraction] gives (start, length).
 */
@Composable
fun ThinScrollbar(fraction: () -> Pair<Float, Float>, modifier: Modifier = Modifier) {
    Canvas(modifier.width(4.dp).fillMaxHeight()) {
        val (start, len) = fraction()
        if (len >= 1f) return@Canvas
        val r = CornerRadius(size.width / 2, size.width / 2)
        drawRoundRect(Ink, Offset.Zero, size, r, style = Stroke(1.dp.toPx()))
        if (size.height <= 0f) return@Canvas
        val h = max(size.height * len, 12f).coerceAtMost(size.height)
        drawRoundRect(Ink, Offset(0f, (size.height * start).coerceIn(0f, size.height - h)), Size(size.width, h), r)
    }
}

/**
 * MMD's scrollbar column: ▲ (dotted at the start), a 8 dp pill track with the visible part
 * filled, ▼ (dotted at the end). ▲/▼ page; hold them for the start or end; tap the track to jump.
 */
@Composable
private fun PillScrollbar(
    atStart: Boolean,
    atEnd: Boolean,
    fraction: () -> Pair<Float, Float>,
    onPage: (direction: Int) -> Unit,
    onEnd: (toEnd: Boolean) -> Unit,
    onJump: (Float) -> Unit,
) {
    Column(Modifier.width(ScrollbarWidth).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(
            painterResource(if (atStart) R.drawable.mmd_chevron_dotted_up else R.drawable.mmd_chevron_filled_up), "Previous page",
            Modifier.padding(vertical = 8.dp).size(20.dp)
                .combinedClickable(remember { MutableInteractionSource() }, null, onClick = { onPage(-1) }, onLongClick = { onEnd(false) }),
            tint = Ink,
        )
        Canvas(
            Modifier.width(6.dp).weight(1f).pointerInput(Unit) {
                detectTapGestures { o -> onJump((o.y / size.height).coerceIn(0f, 1f)) }
            },
        ) {
            val r = CornerRadius(size.width / 2, size.width / 2)
            drawRoundRect(Ink, Offset.Zero, size, r, style = Stroke(1.dp.toPx()))
            if (size.height <= 0f) return@Canvas
            val (start, len) = fraction()
            val h = max(size.height * len, 16f).coerceAtMost(size.height)
            val top = (size.height * start).coerceIn(0f, size.height - h)
            drawRoundRect(Ink, Offset(0f, top), Size(size.width, h), r)
        }
        Icon(
            painterResource(if (atEnd) R.drawable.mmd_chevron_dotted_down else R.drawable.mmd_chevron_filled_down), "Next page",
            Modifier.padding(vertical = 8.dp).size(20.dp)
                .combinedClickable(remember { MutableInteractionSource() }, null, onClick = { onPage(1) }, onLongClick = { onEnd(true) }),
            tint = Ink,
        )
    }
}
