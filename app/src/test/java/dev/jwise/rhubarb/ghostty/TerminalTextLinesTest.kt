package dev.jwise.rhubarb.ghostty

import dev.jwise.rhubarb.agent.AgentProfiles
import org.junit.Assert.assertEquals
import org.junit.Test

class TerminalTextLinesTest {
    private fun screen(rows: Int, vararg text: String): TerminalSnapshot {
        val cols = 80
        val cps = IntArray(cols * rows)
        text.forEachIndexed { r, line -> line.forEachIndexed { c, ch -> cps[r * cols + c] = ch.code } }
        return TerminalSnapshot(
            cols = cols, rows = rows, cursorX = 0, cursorY = 0, cursorVisible = false,
            defaultBgArgb = 0, defaultFgArgb = 0, codepoints = cps,
            fgArgb = IntArray(cols * rows), bgArgb = IntArray(cols * rows), flags = ByteArray(cols * rows),
        )
    }

    /** The agent profiles look at the last few rows, so blank ones below the content must not count. */
    @Test fun blankRowsBelowTheContentAreDropped() {
        val lines = screen(20, "Working (3s, esc to interrupt)", "", "  GPT-6-Luna medium · ~/dir").textLines()
        assertEquals(listOf("Working (3s, esc to interrupt)", "", "  GPT-6-Luna medium · ~/dir"), lines)
        val read = AgentProfiles.codex.read(lines)
        assertEquals("GPT-6-Luna medium", read.model)
        assertEquals(true, read.working)
    }

    @Test fun aBlankScreenHasNoLines() = assertEquals(emptyList<String>(), screen(5).textLines())
}
