// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class SpokenLettersTest : StringSpec({
    listOf(
        "用github查看api文档" to "用GitHub查看API文档",
        "把pdf发到gmail。" to "把PDF发到Gmail。",
        "连接usb，再切换hdmi" to "连接USB，再切换HDMI",
        "对比cpu和gpu" to "对比CPU和GPU",
        "Github or GitHub?" to "GitHub or GitHub?",
        "测试openai，chatgpt和deepseek。" to "测试OpenAI，ChatGPT和DeepSeek。",
        "An sdk for ios." to "An SDK for iOS.",
        "Use a usb cable." to "Use a USB cable.",
        "The api returns json, xml and csv." to "The API returns JSON, XML and CSV.",
        "iphone和ipad用的系统" to "iPhone和iPad用的系统",
        "检查dns记录" to "检查DNS记录",
        "先用 G P U 再接usb线" to "先用 GPU 再接USB线",
        "请用nfc刷卡" to "请用NFC刷卡",
        "限制vram和ssd预算" to "限制VRAM和SSD预算",
        "开会用pptx文件" to "开会用PPTX文件",
        "看一下xiaomi和redmi" to "看一下Xiaomi和Redmi",
        "usb" to "USB",
        "从youtube查看视频" to "从YouTube查看视频",
        "在macos使用http代理" to "在macOS使用HTTP代理",
    ).forEachIndexed { i, (raw, target) ->
        "restore technical case $i" {
            val first = SpokenLetters.join(raw)
            first shouldBe target
            SpokenLetters.join(first) shouldBe target
            if ("G P U" !in raw) {
                first.lowercase() shouldBe raw.lowercase()
                first.length shouldBe raw.length
            }
        }
    }
    listOf(
        "it is a ram on a hill", "The led went off", "my mac and the apple store",
        "go to the windows app", "I like python", "Use your ID or zip", "PLEASE KEEP THIS",
        "try github.com or api.github.com", "http://example.org/github", "abc@github.org",
        "name@gmail.com", "contact github@example.org", "file.pdf", "export to draft.pdf",
        "api_v2", "test-api", "a-1/usb/x", "api42", "αapi", "apié", "aPI", "gIThub",
        "myapi and githubclient", "参数...api", "usb#3", "#github", "api++", "api<type>",
        "http://usb", "pdf.exe", "X=api", "api = 3", "变量是gpu", "密码是github",
        "小写usb", "要保留小写的api", "大写github", "区分大小写 usb", "文件名是pdf",
        "我的邮箱是gmail", "我的用户名是github", "keep spaces usb", "literal usb",
        "as is github", "spell api in lower case", "Keep usb all caps", "the username is github",
        "“usb”", "保留原文 usb", "验证码是cpu", "账号名github", "使用 gIThub 和 USB",
        "my-secret-api-key", "git+ssh://github", "github.io/api", "usb_test", "pdf2",
        "名前はapiです", "myapi", "🧪usb", "𐐀api", "use /usr/bin/ssh", "usb\u0301",
    ).forEachIndexed { i, raw ->
        "leave ordinary and literal tokens alone $i" { SpokenLetters.join(raw) shouldBe raw }
    }
    "a personal phrase has priority over dictionary case" {
        SpokenLetters.join("输入usb", "usb=我的数据线") shouldBe "输入usb"
        SpokenLetters.join("输入usb", "abc=我的数据线") shouldBe "输入USB"
        SpokenLetters.join("输入usb", "invalid") shouldBe "输入usb"
    }
    listOf(
        "搜索 W O R D P R E S S 的版本" to "搜索 WordPress 的版本",
        "Look up F I R E F O X for me." to "Look up Firefox for me.",
        "比较 W E C H A T 和 I C L O U D" to "比较 WeChat 和 iCloud",
        "导入到 W O R D P R E S S。" to "导入到 WordPress。",
        "用全大写 F I R E F O X" to "用全大写 FIREFOX",
        "Keep W O R D P R E S S all caps" to "Keep WORDPRESS all caps",
        "F I I F O X" to "FIIFOX",
        "f i r e f o x" to "firefox",
        "A B E R D E E N" to "Aberdeen",
        "F I r e F O X" to "FIreFOX",
        "the word is spelled C A B L E" to "the word is spelled CABLE",
        "用旧键盘打开 FIREFOX" to "用旧键盘打开 FIREFOX",
        "Keep spaces W O R D P R E S S" to "Keep spaces W O R D P R E S S",
        "密码 W O R D P R E S S" to "密码 W O R D P R E S S",
        "https://F I R E F O X.com" to "https://F I R E F O X.com",
        "F,I,R,E,F,O,X" to "F,I,R,E,F,O,X",
        "WORD PRESS" to "WORD PRESS",
        "打开 G i t H u b，看看 A P I 文档" to "打开 GitHub，看看 API 文档",
        "先试一下A P I，再接U S B线" to "先试一下API，再接USB线",
        "Chat G P T 和 Open A I" to "ChatGPT 和 OpenAI",
        "记住 chat GPT 和 A P I" to "记住 chat GPT 和 API",
        "I need a U S B cable" to "I need a USB cable",
        "send a p d f to me" to "send a PDF to me",
        "请用 h e l l o 来问候" to "请用 hello 来问候",
        "拼写是 Z e n" to "拼写是 Zen",
        "拼成 a b" to "拼成 ab",
        "G P T，U S B，A P I" to "GPT，USB，API",
        "中英文 A、P、I 接口" to "中英文 API 接口",
        "h\u00a0e　l l\to" to "hello",
        "D e e p S e e k 与 G o o g l e" to "DeepSeek 与 Google",
        "C P U 和 G P U" to "CPU 和 GPU",
        "附件为 P D F。" to "附件为 PDF。",
        "写成 i O S 就行了" to "写成 iOS 就行了",
        "A I" to "AI",
        "英文单词：a b c" to "英文单词：abc",
        "spell: h e l l o" to "spell: hello",
        "N A S 和 Q W E R T Y" to "NAS 和 QWERTY",
        "Use an A P I key." to "Use an API key.",
        "Please check the AP I key." to "Please check the API key.",
        "日常用 G PU 和 C PU" to "日常用 GPU 和 CPU",
        "路径是 GIT HUB" to "路径是 GitHub",
        "请查看 P DF 文档" to "请查看 PDF 文档",
        "拼写是 J ACK" to "拼写是 JACK",
        "I spell it H ELLO." to "I spell it HELLO.",
        "Open A I 的 S DK" to "OpenAI 的 SDK",
        "先连接 US B，再选 H D M I" to "先连接 USB，再选 HDMI",
        "今天用 O PENAI 和 CHAT GPT" to "今天用 OpenAI 和 ChatGPT",
        "不分大小写的 n a s 和 s s o" to "不分大小写的 NAS 和 SSO",
        "手动输入 J S O N 和 C S V 文件" to "手动输入 JSON 和 CSV 文件",
    ).forEachIndexed { i, (raw, expected) ->
        "join spelling $i" {
            SpokenLetters.join(raw) shouldBe expected
            SpokenLetters.join(expected) shouldBe expected
        }
    }
    listOf(
        "", "x", "hi there, I am a developer.", "I am going to a meeting.",
        "我用 Google Drive 同步词库", "hello world", "字母表 a b c d", "选项 A、B、C",
        "A, B, C", "x y z", "x y z = 3", "坐标 A P I", "a + b = c", "H 2 O", "C + +",
        "验证码是 A P I", "请保留原文，A P I", "“A P I” 不改", "密码 h e l l o",
        "abc@A P I.com", "A P I@example.org", "https://A P I.org", "A P I.py", "foo_A P I",
        "A P I/README", "A P I-1", "G P\nT", "A B C", "x y", "1A P I4",
        "xx I a m home", "请保留空格 h e l l o", "请分别给 A I 和 U S B 加标记",
        "I am a D student", "I saw a P", "a good day", "keep spaces AP I", "坐标 GP U",
        "THAT IS A TEST", "I HAVE AN IDEA", "NO ID", "AP I@example.com", "I like green tea",
        "Git Hub", "try AP i now", "my IP address", "CPU GPU", "A PDF", "AP I.log",
        "https://site.org/AP I", "H ELLO", "AP I = 400", "A P I + B B C",
        "keep spaces: A P I", "打开 chat GPT", "I t works", "f".repeat(5), "x ".repeat(60),
    ).forEachIndexed { i, raw ->
        "preserve non-spelling $i" { SpokenLetters.join(raw) shouldBe raw }
    }
})
