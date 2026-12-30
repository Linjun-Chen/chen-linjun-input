// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class BilingualWordsTest : StringSpec({
    val first = mapOf('系' to 'j', '弹' to 't', '权' to 'q', '重' to 'c', '合' to 'h', '并' to 'b',
        '请' to 'q', '查' to 'c', '接' to 'j', '口' to 'k', '回' to 'h', '看' to 'k')
    fun suggest(raw: String, entered: String = "", used: Set<String> = emptySet()) =
        MixedShortcut(used).keepEnglish(raw, entered, first, true, false)

    "A dictionary reading can change both initials" { suggest("弹弹play") shouldBe "ddplay" }
    "Product suffix" { suggest("Chrome系") shouldBe "chromex" }
    "Related product" { suggest("Chromium系") shouldBe "chromiumx" }
    "Weight in context" { suggest("LoRA权重合并") shouldBe "loraqzhb" }
    "Spaces between English and Chinese" { suggest("Chrome 系") shouldBe "chromex" }
    "Irregular capitalization" { suggest("lOra权重合并") shouldBe "loraqzhb" }
    "Independent prefix" { suggest("请查 CHROME系") shouldBe "qcchromex" }
    "Separated by punctuation" { suggest("查，弹弹PLAY") shouldBe "cddplay" }
    "Independent suffix" { suggest("Chrome系 接口") shouldBe "chromexjk" }
    "Two whole terms" { suggest("Chrome系 弹弹play") shouldBe "chromexddplay" }
    "Single unlisted name" { suggest("MyQA接口") shouldBe "myqajk" }
    "Do not match an internal English suffix" { suggest("MyChrome系") shouldBe "mychromej" }
    "Ordinary English letters" { suggest("USB接口") shouldBe "usbjk" }
    "Cannot take over a personal spelling" { suggest("Chrome系", used = setOf("cHRomex")) shouldBe null }
    "Cannot correct a manual code" { suggest("Chrome系", "mine") shouldBe null }
    "No guess in protected fields" { MixedShortcut(emptySet()).keepEnglish("Chrome系", "", first, true, true) shouldBe null }
    "Wait for the dictionary" { MixedShortcut(emptySet()).keepEnglish("Chrome系", "", first, false, false) shouldBe null }
    "Unknown characters do not shift spans" { suggest("啊 Chrome系") shouldBe null }
    "Unsupported symbols do not shift spans" { suggest("请查@Chrome系") shouldBe null }
    "Numbers do not shift spans" { suggest("Chrome系 2") shouldBe null }
    "Keep length limit" { suggest("Chrome系 Chromium系 接口") shouldBe null }
    "No language switch for English alone" { suggest("CHROME") shouldBe null }
    "No change to a Chinese name" { suggest("权重合并") shouldBe null }
    "No fallback truncation" { BilingualWords.reading("查 Chrome系", "x") shouldBe "x" }
})
