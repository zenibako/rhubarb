package dev.jwise.rhubarb.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layoutId
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import dev.jwise.rhubarb.rex.ProgramStatus

fun statusLabel(s: ProgramStatus?): String? = s?.let {
    when (it.state) {
        "blocked" -> when (it.kind) { "permission" -> "Needs permission"; "question" -> "Has a question"; "auth" -> "Needs password"; else -> "Waiting" }
        "working" -> "Working"
        "done" -> "Done"
        "error" -> "Error"
        else -> null
    }?.plus(it.progress?.let { p -> " · $p%" } ?: "")
}

@Composable
fun StatusDot(state: String?) {
    Box(Modifier.size(8.dp).background(statusColor(state), CircleShape))
}

/**
 * M3 Expressive grouped lists: items in one group share a container with large outer corners,
 * small inner corners, and a 2dp gap between items.
 */
fun groupShape(index: Int, count: Int): Shape {
    val big = 20.dp; val small = 4.dp
    return when {
        count == 1 -> RoundedCornerShape(big)
        index == 0 -> RoundedCornerShape(topStart = big, topEnd = big, bottomStart = small, bottomEnd = small)
        index == count - 1 -> RoundedCornerShape(topStart = small, topEnd = small, bottomStart = big, bottomEnd = big)
        else -> RoundedCornerShape(small)
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun GroupItem(
    index: Int, count: Int,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    headline: @Composable () -> Unit,
    supporting: (@Composable () -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    /** The row that's open beside the list (split view). */
    selected: Boolean = false,
    /** Extra gestures on the row, inside its click handling (e.g. hold to move). */
    gestures: Modifier = Modifier,
) {
    // Kompakt: flat white rows edge to edge with a dashed divider (no rounded card groups and
    // their 16 dp side margins); the open row gets a 3 dp bar at the start instead of a fill.
    androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth()) {
        // A compact row (M3's ListItem pads a two-line row to 72 dp): 8 dp top and bottom,
        // 16 dp text inset, 12 dp between the leading icon and the text.
        androidx.compose.foundation.layout.Row(
            when {
                onLongClick != null -> Modifier.combinedClickable(onClick = onClick ?: {}, onLongClick = onLongClick)
                onClick != null -> Modifier.clickable(onClick = onClick)
                else -> Modifier
            }.then(gestures).then(if (selected) Modifier.drawBehind { drawRect(Ink, size = size.copy(width = 3.dp.toPx())) } else Modifier)
                .fillMaxWidth().heightIn(min = 48.dp).padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) {
                CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides Ink) { leading() }
                androidx.compose.foundation.layout.Spacer(Modifier.width(12.dp))
            }
            androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                androidx.compose.material3.ProvideTextStyle(MaterialTheme.typography.bodyLarge.copy(color = Ink)) { headline() }
                if (supporting != null)
                    androidx.compose.material3.ProvideTextStyle(MaterialTheme.typography.bodyMedium.copy(color = Ink)) { supporting() }
            }
            if (trailing != null) {
                androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp))
                CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides Ink) { trailing() }
            }
        }
        if (index < count - 1) DashedDivider(start = if (leading != null) 56.dp else 16.dp)
    }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text, style = MaterialTheme.typography.titleSmall, color = Ink,
        modifier = modifier.layoutId(KeepWithNext).padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
    )
}

/** The program's icon in an M3 Expressive shape; agents get a cookie shape so they stand out. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ProgramAvatar(program: Program, status: ProgramStatus?) {
    val shape = if (program.agent) MaterialShapes.Cookie9Sided.toShape() else MaterialShapes.Square.toShape()
    val container = program.brandColor
        ?: if (program.agent) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer
    val content = if (program.brandColor != null) androidx.compose.ui.graphics.Color.White
        else if (program.agent) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSecondaryContainer
    val state = status?.state
    BadgedBox(badge = {
        if (state != null && state != "idle") Badge(containerColor = statusColor(state))
    }) {
        Box(Modifier.size(40.dp).background(container, shape), contentAlignment = Alignment.Center) {
            if (program.glyph != null) {
                Text(program.glyph, color = content, style = MaterialTheme.typography.titleLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
            } else if (program.drawable != null) {
                Icon(androidx.compose.ui.res.painterResource(program.drawable), contentDescription = program.name, tint = content, modifier = Modifier.size(22.dp))
            } else {
                Icon(program.icon, contentDescription = program.name, tint = content, modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
fun Centered(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(48.dp), horizontalAlignment = Alignment.CenterHorizontally) { content() }
}

/** A program's state as a small tinted tag ("Working", "Done", "Needs permission"). */
@Composable
fun StatusTag(s: dev.jwise.rhubarb.rex.ProgramStatus?) {
    val label = statusLabel(s) ?: return
    val c = statusColor(s?.state)
    androidx.compose.material3.Surface(shape = CircleShape, color = c.copy(alpha = 0.16f)) {
        Text(label, color = c, style = MaterialTheme.typography.labelMedium,
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
    }
}

/** "1 session", "3 sessions". */
fun plural(n: Int, word: String) = if (n == 1) "1 $word" else "$n ${word}s"
