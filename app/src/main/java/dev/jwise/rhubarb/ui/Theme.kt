package dev.jwise.rhubarb.ui

import dev.jwise.rhubarb.R

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import dev.jwise.rhubarb.RexApp
import dev.jwise.rhubarb.ThemeMode
import dev.jwise.rhubarb.rex.BlockLive

/** The Kompakt edition is light only: E Ink has no dark mode worth the ghosting. */
@Composable
fun isDark(): Boolean = false

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RexTheme(content: @Composable () -> Unit) {
    MaterialExpressiveTheme(colorScheme = EInkScheme, typography = KompaktTypography, motionScheme = NoMotion) {
        // No ripples: they are motion, and each frame of one is a visible E Ink refresh.
        CompositionLocalProvider(LocalRippleConfiguration provides null, content = content)
    }
}

// ---- terminal palettes (our own; used when "Terminal colors" follows the app) ------------------

data class TermPalette(val bg: String, val fg: String, val cursor: String, val ansi: List<String>)

// E Ink greys: colours print a dark grey, so text in colour still reads on white and black
// text still reads on a coloured background; the "white" slots stay light for reverse video.
val TermLight = TermPalette(
    bg = "FFFFFF", fg = "000000", cursor = "000000",
    ansi = listOf(
        "000000", "6E6E6E", "6E6E6E", "6E6E6E", "6E6E6E", "6E6E6E", "6E6E6E", "C8C8C8",
        "505050", "6E6E6E", "6E6E6E", "6E6E6E", "6E6E6E", "6E6E6E", "6E6E6E", "FFFFFF",
    ),
)
val TermDark = TermPalette(
    bg = "12160F", fg = "DDE3D3", cursor = "A0D58C",
    ansi = listOf(
        "1D221A", "F2766B", "8FCB78", "E2B45C", "86AEF0", "C79BE4", "6FC6C7", "C3C8BC",
        "5B6156", "FF9A90", "A9E592", "F5CB78", "A6C5FF", "DDB6F5", "8EE0E1", "F2F4EC",
    ),
)

fun TermPalette.toJson(): String =
    """{"background":"$bg","foreground":"$fg","cursor":"$cursor","palette":[${ansi.mapIndexed { i, c -> "\"$i=$c\"" }.joinToString(",")}]}"""

// ---- programs --------------------------------------------------------------------------------

/**
 * [drawable] is a brand mark (e.g. Claude) drawn in white on [brandColor]; otherwise [icon] is a
 * Material symbol on the theme's container color.
 */
data class Program(
    val name: String,
    val icon: ImageVector,
    val agent: Boolean = false,
    val drawable: Int? = null,
    val brandColor: Color? = null,
    /** A text mark (e.g. π) for programs with no logo to show. */
    val glyph: String? = null,
)

private val brandBlack = Color(0xFF1F2328)
// Brand marks draw white on black: the panel has no colour to show the brand's own.
@Suppress("UNUSED_PARAMETER")
private fun brand(name: String, res: Int, color: Color) = Program(name, Sym.SmartToy, agent = true, drawable = res, brandColor = Ink)

/**
 * What's running in a terminal, from the status a program reports (e.g. claude-code) or its
 * foreground process. Claude Code's executable is named after its version (e.g. "2.1.319"), so
 * the path is checked too.
 */
fun programOf(l: BlockLive?): Program {
    val app = l?.statuses?.values?.firstNotNullOfOrNull { it.app }?.lowercase()
    val name = l?.processName?.lowercase().orEmpty()
    val path = l?.processPath?.lowercase().orEmpty()
    fun has(vararg k: String) = k.any { app == it || name == it || path.contains("/$it/") || path.endsWith("/$it") }
    return when {
        has("claude-code", "claude") -> Program("Claude Code", Sym.AutoAwesome, agent = true,
            drawable = R.drawable.ic_claude, brandColor = Ink)
        has("gemini") -> brand("Gemini CLI", R.drawable.ic_gemini, Color(0xFF8E75B2))
        has("copilot") -> brand("Copilot CLI", R.drawable.ic_copilot, brandBlack)
        has("opencode") -> brand("OpenCode", R.drawable.ic_opencode, brandBlack)
        has("cursor-agent", "cursor") -> brand("Cursor", R.drawable.ic_cursor, brandBlack)
        has("qwen") -> brand("Qwen Code", R.drawable.ic_qwen, Color(0xFF6950EF))
        has("vibe", "mistral") -> brand("Mistral Vibe", R.drawable.ic_mistral, Color(0xFFFA520F))
        has("ollama") -> brand("Ollama", R.drawable.ic_ollama, brandBlack)
        has("pi") -> Program("Pi", Sym.SmartToy, agent = true, glyph = "π")
        has("codex") -> brand("Codex", R.drawable.ic_codex, Color(0xFF5468FF))
        has("aider", "goose", "crush", "amp", "kiro-cli", "droid", "kimi") -> Program(app ?: name, Sym.SmartToy, agent = true)
        has("vim", "nvim", "vi", "hx", "helix", "nano", "emacs", "micro") -> Program(name, Sym.EditNote)
        has("ssh", "mosh", "mosh-client", "et") -> Program(name, Sym.Lan)
        has("git", "lazygit", "tig", "gitui") -> Program(name, Sym.AccountTree)
        has("node", "npm", "npx", "pnpm", "yarn", "bun", "deno") -> Program(name, Sym.Javascript)
        has("python", "python3", "ipython", "uv", "go", "cargo", "rustc", "make") -> Program(name, Sym.Code)
        has("htop", "btop", "top", "glances") -> Program(name, Sym.Speed)
        has("docker", "kubectl", "k9s", "podman") -> Program(name, Sym.ViewInAr)
        has("less", "more", "man", "bat") -> Program(name, Sym.Description)
        else -> Program(name.ifBlank { "shell" }, Sym.Terminal)
    }
}

/** Status "colours": all black on E Ink; states are told apart by their words and icons. */
@Suppress("UNUSED_PARAMETER")
@Composable
fun statusColor(state: String?): Color = Ink
