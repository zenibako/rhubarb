package dev.jwise.rhubarb.ui

import android.view.KeyEvent
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import kotlinx.coroutines.sync.withLock
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.jwise.rhubarb.rex.RexHub
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * The Kompakt pane: the terminal's text (scrollback and screen) as a still snapshot, read with
 * `terminal.format`. It reloads when the pane opens, when [tick] changes (after input, settling
 * first) and on Refresh; nothing streams, so the E Ink panel redraws only when something happened.
 *
 * Every row is a whole number of pixels and the pane a whole number of rows, so no line is ever
 * cut in half. Volume up/down page it (see [VolumeKeys]); long-press selects text; URLs open on tap.
 */
@Composable
fun SnapshotPane(
    h: RexHub,
    sessionId: String,
    blockId: String,
    tick: Int,
    textSize: Int,
    /** Changes when Rex reports something new about the pane (program status, title). */
    liveKey: Any? = null,
    /** False while something covers the pane (the conversation view): the volume keys are left alone. */
    active: Boolean = true,
    /** A tap on plain text (not a link): Tap to type. Long-press still selects. */
    onTap: () -> Unit = {},
    onStatus: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var lines by remember(blockId) { mutableStateOf<List<String>>(emptyList()) }
    var loaded by remember(blockId) { mutableIntStateOf(-1) }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val readLock = remember(blockId) { kotlinx.coroutines.sync.Mutex() }
    var readFailed by remember(blockId) { mutableStateOf(false) }

    /** One read. A quiet read (not asked for) changes nothing unless the text did, and only follows
     *  the end if you were already there, so a still screen never redraws for nothing. */
    // Reads run one at a time, so an older read can never land after a newer one.
    suspend fun read(quiet: Boolean) = readLock.withLock {
        try {
            val fresh = h.paneText(sessionId, blockId).split('\n')
            // Clear only a status this pane set, not someone else's (a failed send).
            if (readFailed) { readFailed = false; onStatus(null) }
            if (quiet && fresh == lines) return@withLock
            val atEnd = !list.canScrollForward
            lines = fresh
            if (lines.isNotEmpty() && (!quiet || atEnd)) list.scrollToItem(lines.size - 1, Int.MAX_VALUE)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!quiet) { readFailed = true; onStatus("Couldn't read the pane: ${e.message ?: e.javaClass.simpleName}") }
        }
    }

    LaunchedEffect(blockId, tick) {
        // Input lands a moment before the program answers; one read once it has settled.
        if (loaded >= 0) delay(SETTLE_MS)
        read(quiet = false)
        loaded = tick
    }
    // Output that comes later, with no input from here: read again when the pane's program
    // status or title changes, and otherwise look every so often while the app is open.
    LaunchedEffect(blockId, liveKey) {
        if (loaded < 0) return@LaunchedEffect
        delay(SETTLE_MS)
        read(quiet = true)
    }
    LaunchedEffect(blockId) {
        while (true) {
            delay(POLL_MS)
            if (loaded >= 0 && dev.jwise.rhubarb.RexApp.instance.foreground) read(quiet = true)
        }
    }

    val density = LocalDensity.current
    /** The row height in use, once the pane has been measured (for the volume keys). */
    val rowRef = remember { intArrayOf(1) }

    DisposableEffect(list, active) {
        if (!active) return@DisposableEffect onDispose {}
        VolumeKeys.handler = { direction ->
            scope.launch {
                // A page is the visible rows less one, so the last line stays for context.
                val rowPx = rowRef[0]
                val rows = list.layoutInfo.viewportSize.height / rowPx
                list.scrollBy(direction * (rows - 1).coerceAtLeast(1) * rowPx.toFloat())
            }
        }
        onDispose { VolumeKeys.handler = null }
    }

    // A little air above the key bar's rule, and a sliver under the top bar.
    BoxWithConstraints(modifier.fillMaxSize().padding(top = 2.dp, bottom = 6.dp)) {
        // As many whole rows as fit at the chosen size, each stretched by a pixel or so to fill
        // the pane; of that count and one fewer, take the one that leaves the least spare. What
        // spare is left goes at the bottom, above the key bar, never as a band under the top bar.
        val baseRow = with(density) { (textSize * 1.2f).sp.toPx() }.roundToInt().coerceAtLeast(1)
        val most = (constraints.maxHeight / baseRow).coerceAtLeast(1)
        val rows = listOf(most, most - 1).filter { it >= 1 }
            .minBy { constraints.maxHeight - it * (constraints.maxHeight / it) }
        val rowPx = (constraints.maxHeight / rows).coerceAtLeast(1)
        rowRef[0] = rowPx
        val mono = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            fontSize = textSize.sp,
            lineHeight = with(density) { rowPx.toSp() },
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
            color = Ink,
        )
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Top) {
            if (loaded < 0 && lines.isEmpty()) {
                Text("Reading the pane…", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
            }
            androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(with(density) { (rows * rowPx).toDp() })) {
                SelectionContainer {
                    LazyColumn(Modifier.fillMaxSize()
                        // Links take their own taps first; what is left over opens the keyboard.
                        .pointerInput(onTap) { detectTapGestures(onTap = { onTap() }) }
                        // No smooth scrolling: a swipe turns a page of whole rows, as the volume keys do.
                        .pageOnDrag(true, key = rows * 100_000 + rowPx) { d -> scope.launch { list.scrollBy(d * (rows - 1).coerceAtLeast(1) * rowPx.toFloat()) } },
                        state = list, userScrollEnabled = false) {
                        itemsIndexed(lines) { _, line ->
                            Text(
                                linkify(line.ifEmpty { " " }),
                                Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp).snapToRows(rowPx),
                                style = mono,
                            )
                        }
                    }
                }
                // Where this page sits in the scrollback: a thin strip at the right edge.
                ThinScrollbar(
                    fraction = {
                        val info = list.layoutInfo
                        val n = info.totalItemsCount.coerceAtLeast(1)
                        val vis = info.visibleItemsInfo
                        if (vis.isEmpty()) 0f to 1f else {
                            val len = (vis.size.toFloat() / n).coerceIn(0.03f, 1f)
                            (vis.first().index.toFloat() / n).coerceIn(0f, 1f - len) to len
                        }
                    },
                    modifier = Modifier.align(androidx.compose.ui.Alignment.CenterEnd).padding(end = 6.dp, top = 2.dp, bottom = 2.dp),
                )
            }
        }
    }
}

private const val SETTLE_MS = 800L
/** How often an open pane looks for output that came without input from this phone. */
private const val POLL_MS = 10_000L

/** Makes an item a whole number of [rowPx] rows tall, so scrolled to the end, no line is cut. */
private fun Modifier.snapToRows(rowPx: Int): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val rows = ((placeable.height + rowPx / 2) / rowPx).coerceAtLeast(1)
    layout(placeable.width, rows * rowPx) { placeable.place(0, 0) }
}

private val UrlPattern = Regex("""\b(?:https?://|www\.)[^\s<>"'`()\[\]{}]+""")
private val LinkStyle = TextLinkStyles(style = SpanStyle(textDecoration = TextDecoration.Underline))

/** A terminal line with its URLs underlined and tappable (they open in the phone's browser). */
fun linkify(line: String): AnnotatedString {
    val matches = UrlPattern.findAll(line).toList()
    if (matches.isEmpty()) return AnnotatedString(line)
    return buildAnnotatedString {
        var at = 0
        for (m in matches) {
            val url = m.value.trimEnd('.', ',', ';', ':', '!', '?')
            append(line, at, m.range.first)
            pushLink(LinkAnnotation.Url(if (url.startsWith("www.")) "https://$url" else url, LinkStyle))
            append(url)
            pop()
            at = m.range.first + url.length
        }
        append(line, at, line.length)
    }
}

/** The screen that wants the volume keys sets [handler]: -1 for volume up (page up), +1 for down. */
object VolumeKeys {
    var handler: ((Int) -> Unit)? = null

    fun direction(keyCode: Int): Int? = when (keyCode) {
        KeyEvent.KEYCODE_VOLUME_UP -> -1
        KeyEvent.KEYCODE_VOLUME_DOWN -> 1
        else -> null
    }
}
