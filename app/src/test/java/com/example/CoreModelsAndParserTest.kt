package com.example

import com.example.data.model.PlaygroundExamples
import com.example.data.model.RustlingsMode
import com.example.data.model.StreakCalculator
import com.example.data.model.formatDuration
import com.example.data.model.formatTotalHours
import com.example.ui.components.MdBlock
import com.example.ui.components.parseRustBookMarkdown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class CoreModelsAndParserTest {

    @Test
    fun `formatDuration and formatTotalHours handle edge cases`() {
        assertEquals("0:00", formatDuration(-5))
        assertEquals("0:45", formatDuration(45))
        assertEquals("3:05", formatDuration(185))
        assertEquals("45m", formatTotalHours(2700))
        assertEquals("2h 15m", formatTotalHours(8100))
    }

    @Test
    fun `rustlings mode parses wire strings accurately`() {
        assertEquals(RustlingsMode.TEST, RustlingsMode.fromWire("test"))
        assertEquals(RustlingsMode.EXTERNAL, RustlingsMode.fromWire("EXTERNAL"))
        assertEquals(RustlingsMode.COMPILES, RustlingsMode.fromWire("compiles"))
        assertEquals(RustlingsMode.COMPILES, RustlingsMode.fromWire("unknown"))
        assertTrue(PlaygroundExamples.items.size >= 4)
    }

    @Test
    fun `streak calculator computes consecutive runs and heatmaps`() {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.of(2026, 11, 27)
        val nowMillis = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

        val empty = StreakCalculator.compute(emptyList(), nowMillis)
        assertEquals(0, empty.streak)
        assertEquals(0, empty.longestStreak)
        assertFalse(empty.activeToday)
        assertEquals(7, empty.last7Days.size)
        assertEquals(28, empty.last28Days.size)

        val timestamps = listOf(
            today.minusDays(10),
            today.minusDays(9),
            today.minusDays(8),
            today.minusDays(7),
            today.minusDays(2),
            today.minusDays(1),
            today,
        ).map { it.atTime(10, 0).atZone(zone).toInstant().toEpochMilli() }

        val summary = StreakCalculator.compute(timestamps, nowMillis)
        assertEquals(3, summary.streak)
        assertEquals(4, summary.longestStreak)
        assertTrue(summary.activeToday)
        assertEquals(7, summary.totalActiveDays)
        assertEquals(1, summary.last7Days.last().count)
    }

    @Test
    fun `markdown parser extracts headings, code blocks, quotes, tables, lists, and images`() {
        val sample = """
            # Ownership Basics
            
            Rust checks memory safety at compile time.
            
            > Remember: values move by default!
            
            - Stack is fast
            - Heap grows dynamically
            
            | Type | Copy |
            | --- | --- |
            | i32 | Yes |
            | String | No |
            
            ![Ferris Diagram](img/trpl04-01.svg)
            
            ```rust
            fn main() {
                println!("ok");
            }
            ```
            
            ```rust
            {{#rustdoc_include ../listings/ch04-understanding-ownership/listing-04-01/src/main.rs:here}}
            ```
        """.trimIndent()

        val blocks = parseRustBookMarkdown(sample)
        assertTrue(blocks.any { it is MdBlock.Heading && it.level == 2 && it.text == "Ownership Basics" })
        assertTrue(blocks.any { it is MdBlock.Paragraph && it.text.contains("compile time") })
        assertTrue(blocks.any { it is MdBlock.Quote && it.text.contains("move by default") })
        assertTrue(blocks.any { it is MdBlock.BulletList && !it.ordered && it.items.size == 2 })
        assertTrue(blocks.any { it is MdBlock.Table && it.header == listOf("Type", "Copy") && it.rows.size == 2 })
        assertTrue(blocks.any { it is MdBlock.ImageRef && it.src == "img/trpl04-01.svg" })
        assertTrue(blocks.any { it is MdBlock.CodeBlock && it.lang == "rust" && it.code?.contains("println!") == true })
        assertTrue(blocks.any { it is MdBlock.CodeBlock && it.includePath?.contains("listing-04-01") == true })
    }
}
