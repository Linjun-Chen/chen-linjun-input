// SPDX-License-Identifier: MIT
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class ToolLayoutTest : StringSpec({
    "stale captions can never perform the opposite edit or touch a new field" {
        val values = listOf(true, false)
        for (same in values) for (allowed in values) for (undo in values) for (current in values) {
            val valid = ToolLayout.stillValid(same, allowed, undo, current)
            if (same && allowed) valid shouldBe (undo == current)
            else valid shouldBe false
        }
    }
    "arrow icons are distinct and the symbol keyboard uses the same return and delete keys" {
        val names = listOf("←", "↑", "↓", "→", "⌫", "↵")
        names.map { ToolArtwork.icon(it) }.toSet().size shouldBe 6
        names.none { ToolArtwork.icon(it) == 0 } shouldBe true
        for (plain in listOf("ABC", "Go", "Enter", "发送", "搜索", "÷", "退格")) ToolArtwork.icon(plain) shouldBe 0
    }
    "edit rows use whole lines and keep 48dp targets even on a narrow keyboard" {
        for (n in listOf(1, 4, 6)) for (available in 0..1200) {
            val grid = ToolLayout.editing(available, n, 48, 5)
            (n % grid.columns) shouldBe 0
            (grid.width >= minOf(available, 48)) shouldBe true
            (grid.start(n-1, false) + grid.width <= available) shouldBe true
        }
    }
    "cursor cross has no overlaps when floating, and left always stays to the left" {
        for (cols in listOf(1, 2, 3, 6)) {
            val pos = (0..5).map { ToolLayout.cursorSlot(it, cols) }
            pos.sorted() shouldBe (0..5).toList()
            if (cols > 1) (pos[1] % cols < pos[4] % cols) shouldBe true
            if (cols == 3) pos shouldBe listOf(0, 3, 1, 4, 5, 2)
        }
    }
    val src = File("src/main/java/com/osfans/trime/unified/KeyboardToolsWindow.kt").readText()
    "Both layouts keep six everyday buttons on one stable page" {
        val common = src.substringAfter("if (target == Page.COMMON)").substringBefore("val extras = mutableListOf(")
        for (name in listOf("Page.PHRASES", "clipboard_window", "unified_edit", "liquid_keyboard_emoji", "Settings", "Page.MORE")) {
            common.contains(name) shouldBe true
        }
        common.split("Tile(t(").size - 1 shouldBe 6
        common.split("R.drawable.su_").size - 1 shouldBe 6
        common.contains("selectMode") shouldBe false
        common.contains("unified_symbols") shouldBe false
        common.contains("return") shouldBe true
    }
    "More tools has a direct back button, no automatic scrolling and no removed functions" {
        val more = src.substringAfter("if (target == Page.COMMON)").substringAfter("val extras = mutableListOf(").substringBefore("private fun showPhrases")
        for (name in listOf("Page.COMMON", "unified_symbols", "selectMode(false)", "selectMode(true)", "Page.GIFS", "TranslationActivity")) {
            more.contains(name) shouldBe true
        }
        more.split("Tile(t(").size - 1 shouldBe 6
        more.contains("R.drawable.su_arrow_left") shouldBe true
        more.contains("requestRectangleOnScreen") shouldBe false
    }
    "The first page uses the actual width of the keyboard, even when floating" {
        for ((width, columns) in listOf(136 to 1, 146 to 2, 216 to 2, 222 to 3, 480 to 3)) {
            val plan = ToolLayout.grid(width, 6, 3, 70, 6)
            plan.columns shouldBe columns
            plan.lines(6) shouldBe 6 / columns
        }
        src.contains("MeasureSpec.getSize(widthMeasureSpec)") shouldBe true
        src.contains("Layout.getDesiredWidth") shouldBe true
    }
    "Larger type can reduce columns and a large label still gets a full row" {
        ToolLayout.grid(312, 6, 3, 96, 6).columns shouldBe 3
        ToolLayout.grid(312, 6, 3, 114, 6).columns shouldBe 2
        ToolLayout.grid(312, 6, 3, 256, 6).columns shouldBe 1
        ToolLayout.grid(120, 6, 3, 256, 6).width shouldBe 120
        src.substringBefore("private fun showPhrases").contains("maxLines = 2") shouldBe false
    }
    "Even the last GIF stays inside a narrow keyboard" {
        for (n in 1..12) {
            val plan = ToolLayout.grid(210, n, 4, 60, 6)
            plan.columns shouldBe minOf(n, 3)
            plan.lines(n) shouldBe (n + 2) / 3
        }
        src.contains("files.chunked(4)") shouldBe false
        src.contains("ToolGrid(context, 4") shouldBe true
    }
    "No pixel overflow, overlap or empty row at any normal font scale or density" {
        for (width in 0..1250) for (target in listOf(48, 62, 90, 131, 240, 340)) {
            for (count in listOf(1, 2, 5, 6, 11, 12)) for (limit in 1..4) {
                val plan = ToolLayout.grid(width, count, limit, target, 6)
                check(plan.width >= minOf(width, target))
                check(plan.lines(count) in 1..count)
                for (i in 0 until count) {
                    val x = plan.start(i, false)
                    val r = plan.start(i, true)
                    check(minOf(x, r) >= 0 && maxOf(x, r) + plan.width <= width)
                    check(plan.start(plan.columns - 1 - i % plan.columns, false) == r)
                    if (i % plan.columns > 0) check(x >= plan.start(i - 1, false) + plan.width + 6)
                }
            }
        }
    }
    "A detached GIF or switched editor cannot accept an old tap" {
        val gif = src.substringAfter("private fun showGifs").substringBefore("private fun runTool")
        for (gate in listOf("ticket != generation", "!isShown", "info !== editor", "connection !== originalConnection",
            "page != Page.GIFS")) gif.substringBefore("GifShelf.insert").contains(gate) shouldBe true
        src.substringAfter("override fun onStartInput").substringBefore("override fun onDetached")
            .contains("if (page != Page.COMMON) showTools()") shouldBe true
    }
    "The two guides use the real labels in each language" {
        GuideTask.SIMPLE.tipZh.contains("中间留空") shouldBe true
        GuideTask.SIMPLE.tipEn.contains("Leave empty") shouldBe true
        GuideTask.SIMPLE.tipZh.contains("更多工具") shouldBe true
        GuideTask.SIMPLE.tipEn.contains("More tools") shouldBe true
        GuideTask.FULL.tipEn.contains("More tools") shouldBe true
        GuideTask.FULL.tipZh.contains("更多工具") shouldBe true
    }
})
