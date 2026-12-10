package dev.jwise.rhubarb.ui

import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider

// Kompakt bars, dividers and bottom sheets (kompakt-eink-ui): a 64 dp white bar with a 25 sp
// Black title and a 3 dp black rule; 1 dp dashed dividers; menus as stock bottom sheets.

/** Top bar: back arrow, title (with an optional small line under it), icon actions, 3 dp rule. */
@Composable
fun KompaktTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    onTitleClick: (() -> Unit)? = null,
    titleClickLabel: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Column(Modifier.fillMaxWidth().background(Paper)
        .onGloballyPositioned { TopBarBottom.intValue = it.boundsInWindow().bottom.toInt() }
        .statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().heightIn(min = Kompakt.BarHeight), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                Box(Modifier.padding(start = 6.dp).width(54.dp)) {
                    IconButton(onClick = onBack) { Icon(Sym.ArrowBack, "Back", tint = Ink) }
                }
            } else {
                Spacer(Modifier.width(Kompakt.TextInset))
            }
            Column(
                Modifier.weight(1f).heightIn(min = Kompakt.Touch)
                    .then(if (onTitleClick != null) Modifier.clickable(onClickLabel = titleClickLabel, onClick = onTitleClick) else Modifier),
                verticalArrangement = Arrangement.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleLarge,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, color = Ink)
                    if (onTitleClick != null) Icon(Sym.ArrowDropDown, null, tint = Ink)
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Ink)
                }
            }
            Row(Modifier.padding(end = 6.dp), verticalAlignment = Alignment.CenterVertically, content = actions)
        }
        HorizontalDivider(thickness = Kompakt.BarRule, color = Ink)
    }
}

/** Where the last top bar drawn ends, in window pixels (it grows with large system text). */
private val TopBarBottom = androidx.compose.runtime.mutableIntStateOf(0)

/** How far sheets and menus keep down: below the top bar's rule, as measured, or its nominal height. */
@Composable
private fun belowTopBar(): androidx.compose.ui.unit.Dp {
    val nominal = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() +
        Kompakt.BarHeight + Kompakt.BarRule
    val measured = with(androidx.compose.ui.platform.LocalDensity.current) { TopBarBottom.intValue.toDp() }
    return androidx.compose.ui.unit.max(nominal, measured)
}

/** Bottom bar: a 3 dp rule, then evenly spread icon buttons. */
@Composable
fun KompaktBottomBar(content: @Composable RowScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(Paper).navigationBarsPadding()) {
        HorizontalDivider(thickness = Kompakt.BarRule, color = Ink)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/** 1 dp dashed line (2 on, 2 off) from [start] to the right edge: the stock list divider. */
@Composable
fun DashedDivider(start: Dp = Kompakt.TextInset) {
    Canvas(Modifier.fillMaxWidth().height(1.dp).padding(start = start)) {
        drawLine(
            color = Ink,
            start = Offset(0f, size.height / 2),
            end = Offset(size.width, size.height / 2),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 2.dp.toPx())),
        )
    }
}

/** Stock button: 48 dp, 12 dp corners, filled black or a 2 dp outline, 21 sp Black label. */
@Composable
fun KompaktButton(text: String, filled: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    val m = modifier.heightIn(min = 48.dp)
    if (filled) {
        Button(onClick, m, enabled = enabled, shape = shape,
            colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Paper)) {
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    } else {
        OutlinedButton(onClick, m, enabled = enabled, shape = shape, border = BorderStroke(2.dp, Ink),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Ink)) {
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/**
 * A drop-in for DropdownMenu: the stock Kompakt bottom sheet. Full width, white, 3 dp black top
 * border, no radius, shadow, dim or animation; a centred title, the items, then a black Cancel.
 */
@Composable
fun KompaktMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    title: String = "Menu",
    @Suppress("UNUSED_PARAMETER") offset: androidx.compose.ui.unit.DpOffset = androidx.compose.ui.unit.DpOffset.Zero,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!expanded) return
    Dialog(onDismissRequest, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        // No dim and no window animation: each would be a visible E Ink refresh.
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            window?.setDimAmount(0f)
            window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            window?.setWindowAnimations(0)
        }
        Box(
            Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null, onClick = onDismissRequest)
                // Sheets stop under the top bar's rule, so they never cut through its title.
                .padding(top = belowTopBar()),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                Modifier.fillMaxWidth().background(Paper)
                    .drawBehind { drawRect(Ink, size = size.copy(height = 3.dp.toPx())) }
                    .clickable(remember { MutableInteractionSource() }, null) {}
                    .navigationBarsPadding()
                    .padding(start = 12.dp, end = 12.dp, top = 3.dp + 12.dp, bottom = 12.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(title, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, color = Ink)
                content()
                KompaktButton("Cancel", filled = true, modifier = Modifier.fillMaxWidth(), onClick = onDismissRequest)
            }
        }
    }
}

/** A sheet action: a full-width outlined 48 dp button, its icon at the start. */
@Composable
fun KompaktMenuItem(text: String, icon: ImageVector?, onClick: () -> Unit) {
    OutlinedButton(
        onClick, Modifier.fillMaxWidth().heightIn(min = 44.dp), shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        border = BorderStroke(2.dp, Ink), colors = ButtonDefaults.outlinedButtonColors(contentColor = Ink),
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(22.dp), tint = Ink); Spacer(Modifier.width(10.dp)) }
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
    }
}

/** The stock confirm sheet: title, a line of detail, the action outlined, Cancel filled black. */
@Composable
fun KompaktConfirm(title: String, text: String, action: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    KompaktMenu(expanded = true, onDismissRequest = onDismiss, title = title) {
        Text(text, Modifier.fillMaxWidth().padding(horizontal = 4.dp), style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center, color = Ink)
        KompaktButton(action, filled = false, modifier = Modifier.fillMaxWidth(), onClick = onConfirm)
    }
}

/**
 * A drop-in for ModalBottomSheet: the same white sheet with a 3 dp black top border, but it
 * appears at once, with no slide, dim or drag handle. The content scrolls itself if it needs to.
 */
@Composable
fun KompaktSheet(onDismissRequest: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            window?.setDimAmount(0f)
            window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            window?.setWindowAnimations(0)
        }
        Box(
            Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null, onClick = onDismissRequest)
                .padding(top = belowTopBar())
                .imePadding(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                Modifier.fillMaxWidth().background(Paper)
                    .drawBehind { drawRect(Ink, size = size.copy(height = 3.dp.toPx())) }
                    .clickable(remember { MutableInteractionSource() }, null) {}
                    .padding(top = 3.dp + 16.dp),
                content = content,
            )
        }
    }
}

/**
 * A still stand-in for Material's spinning and sliding loading indicators, which animate forever
 * (E Ink would flash on every frame): three dots in a [size] box, drawn once.
 */
@Composable
fun StillLoading(modifier: Modifier = Modifier, size: Dp = 24.dp, color: androidx.compose.ui.graphics.Color = Ink) {
    Canvas(modifier.size(size).semantics { contentDescription = "Loading" }) {
        val r = this.size.minDimension / 10f
        for (k in -1..1) drawCircle(color, r, center.copy(x = center.x + k * r * 3f))
    }
}

/** The still stand-in for an indeterminate bar: a 2 dp dotted line. */
@Composable
fun StillLoadingBar(modifier: Modifier = Modifier, color: androidx.compose.ui.graphics.Color = Ink) {
    Canvas(modifier.height(4.dp).semantics { contentDescription = "Loading" }) {
        drawLine(color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())))
    }
}

/** Chips on E Ink: selected = black with white text, otherwise a 1 dp outline. */
@Composable
fun kompaktChipColors() = androidx.compose.material3.FilterChipDefaults.filterChipColors(
    containerColor = Paper, labelColor = Ink, iconColor = Ink,
    selectedContainerColor = Ink, selectedLabelColor = Paper,
    selectedLeadingIconColor = Paper, selectedTrailingIconColor = Paper,
)

@Composable
fun kompaktChipBorder(selected: Boolean, enabled: Boolean = true) =
    androidx.compose.material3.FilterChipDefaults.filterChipBorder(
        enabled = enabled, selected = selected,
        borderColor = Ink, selectedBorderColor = Ink, borderWidth = 1.dp, selectedBorderWidth = 1.dp,
    )
