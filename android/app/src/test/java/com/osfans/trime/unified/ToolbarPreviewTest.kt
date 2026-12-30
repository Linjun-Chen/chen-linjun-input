// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class ToolbarPreviewTest : StringSpec({
    val ids = ToolbarChoices.options.drop(1)

    "the four editable actions share distinct keyboard icons" {
        ToolbarIcons.shortcut(ToolbarChoices.DEFAULT) shouldBe null
        ToolbarIcons.shortcut("missing") shouldBe null
        val icons = ids.mapNotNull(ToolbarIcons::shortcut)
        icons.distinct().size shouldBe ids.size
        icons.contains(0) shouldBe false
    }

    for (english in listOf(false, true)) {
        "every arrangement describes the visible row first and announces overflow once, English = $english" {
            var layouts = 0
            fun walk(order: List<String>) {
                layouts++
                for (width in listOf(192, 260, 300, 320, 360, 393, 411, 480, 960)) {
                    val fit = ToolbarChoices.placement(order, width, english)
                    val label = fit.description(english)
                    val shown = listOf(if (english) "Tools" else "工具") +
                        fit.shown.map { ToolbarChoices.title(it, english) } +
                        listOf(if (english) "Microphone" else "麦克风", if (english) "Hide keyboard" else "收起键盘")
                    label.startsWith((if (english) "Keyboard preview, " else "键盘预览，") +
                        shown.joinToString(if (english) ", " else "、")) shouldBe true
                    fit.shown + fit.rest shouldBe order
                    if (fit.rest.isNotEmpty()) label.endsWith(fit.note(english)) shouldBe true
                    for (id in ids) {
                        val title = ToolbarChoices.title(id, english)
                        label.split(title).size shouldBe if (id in order) 2 else 1
                    }
                    label.contains("null") shouldBe false
                }
                for (id in ids - order.toSet()) walk(order + id)
            }
            walk(emptyList())
            layouts shouldBe 65
        }
    }

    "landscape and large fonts can scroll past the preview" {
        SettingsMeasure.pinPreview(360, 1f) shouldBe false
        SettingsMeasure.pinPreview(640, 2f) shouldBe false
        SettingsMeasure.pinPreview(580, 1.5f) shouldBe false
        SettingsMeasure.pinPreview(640, 1f) shouldBe true
        SettingsMeasure.pinPreview(820, 1.5f) shouldBe true
    }
})
