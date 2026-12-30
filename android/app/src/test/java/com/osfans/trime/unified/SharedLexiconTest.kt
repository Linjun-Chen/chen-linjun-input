// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File

class SharedLexiconTest : StringSpec({
    val assets = sequenceOf("src/main/assets", "app/src/main/assets").map(::File).first { it.isDirectory }
    val rime = assets.resolve("rime")
    val lua = rime.resolve("lua")
    val code = lua.resolve("suishen_discovery.lua").readText()
    val chunks = lua.listFiles()!!.filter { it.name.startsWith("suishen_parts_") && it.extension == "lua" }
    val tables by lazy {
        val data = mutableMapOf<String,StringBuilder>()
        for (file in chunks) {
            var part = ""
            file.forEachLine { line ->
                if (line.endsWith(" = {")) part = line.trim().substringBefore(" ")
                if (line.startsWith(" [")) data.getOrPut(part) { StringBuilder() }.appendLine(line)
            }
        }
        data.mapValues { it.value.toString() }
    }
    "one late lookup filter per supported keyboard without a second translator" {
        for (schema in listOf("rime_ice","double_pinyin_flypy","melt_eng")) {
            val s = rime.resolve("$schema.custom.yaml").readLines()
            s.count { it.trim() == "- lua_filter@*suishen_discovery" } shouldBe 1
            val chain = s.filter { it.contains("- lua_filter@") }.map { it.trim() }
            chain.count { it == "- lua_filter@*suishen_lookup" } shouldBe (if (schema == "double_pinyin_flypy") 0 else 1)
            chain.count { it == "- lua_filter@*suishen_pinyin_repair" } shouldBe (if (schema == "rime_ice") 1 else 0)
            chain.count { it == "- lua_filter@*suishen_empty_english" } shouldBe (if (schema == "melt_eng") 1 else 0)
            chain.count { it == "- lua_filter@*suishen_typo*finish" } shouldBe (if (schema == "melt_eng") 1 else 0)
            chain.count { it == "- lua_filter@*suishen_chat_initials" } shouldBe (if (schema == "rime_ice") 1 else 0)
            if (schema == "rime_ice") {
                chain.takeLast(9) shouldBe listOf("- lua_filter@*suishen_discovery","- lua_filter@*suishen_addresses","- lua_filter@*suishen_mixed_exact","- lua_filter@*suishen_abbreviation", "- lua_filter@*suishen_chat_initials", "- lua_filter@*suishen_single_mixed",
                    "- lua_filter@*suishen_pinyin_repair", "- lua_filter@*suishen_lookup", "- lua_filter@*suishen_equal_readings")
            } else {
                if (schema == "melt_eng") {
                    chain.takeLast(6) shouldBe listOf("- lua_filter@*suishen_discovery", "- lua_filter@*suishen_word_heads",
                        "- lua_filter@*suishen_english_supplement*surface", "- lua_filter@*suishen_lookup", "- lua_filter@*suishen_typo*finish",
                        "- lua_filter@*suishen_empty_english")
                } else {
                    chain.takeLast(3) shouldBe listOf("- lua_filter@*suishen_discovery", "- lua_filter@*suishen_abbreviation", "- lua_filter@*suishen_equal_readings")
                }
            }
            s.none { it.contains("translator@*suishen_discovery") } shouldBe true
        }
    }
    "empty English hints do not enter shared keyboard modules" {
        val tag = "suishen_empty_english"
        rime.listFiles()!!.filter { it.name.endsWith(".yaml") && it.readText().contains(tag) }
            .map { it.name } shouldBe listOf("melt_eng.custom.yaml")
        lua.resolve("suishen_typo.lua").readText().contains(tag) shouldBe false
        val s = lua.resolve("$tag.lua").readText()
        for (token in listOf("_suishen_private", "_suishen_disable_english_correction", "_suishen_disable_lexicon",
                "ascii_mode", "ctx.caret_pos ~= #raw", "schema.schema_id ~= \"melt_eng\"", "segment.selected_index")) {
            s.contains(token) shouldBe true
        }
    }
    "empty English hints require a tap and never change a nonempty menu" {
        val s = lua.resolve("suishen_empty_english.lua").readText()
        val f = s.substringAfter("local function finish(")
        val steps = listOf("for candidate in input:iter()", "visible = true", "yield(candidate)",
            "if visible then return end", "local labels = empty_choices(", "if not labels then return end",
            "yield(Candidate(\"suishen_literal\"", "math.min(#labels,3)", "yield(Candidate(\"suishen_tap_alternative\"")
        val indices = steps.map { f.indexOf(it) }
        indices.all { it >= 0 } shouldBe true
        indices.zipWithNext().all { (a, b) -> a < b } shouldBe true
        for (token in listOf("commit_text(", "set_option(", "update_entry(", "io.open(", "os.execute(", "loadfile(")) {
            s.contains(token) shouldBe false
        }
    }
    "honour protected fields, direct typing and nonfinal cursors" {
        for (gate in listOf("ascii_mode", "traditionalization","_suishen_private","_suishen_disable_lexicon","ctx.caret_pos ~= #raw","seg.start ~= 0")) {
            code.contains(gate) shouldBe true
        }
    }
    "read-only tables cannot trigger editor commits or mutate a session" {
        for (token in listOf("io.open", "os.execute", "loadfile(", "commit_text(", "update_entry(", "set_option(", "require(\"socket")) {
            code.contains(token) shouldBe false
        }
        code.contains("count == env.page") shouldBe true
        code.contains("movable(item)") shouldBe true
    }
    "pinyin and xiaohe indices have their own complete road lists" {
        for (part in listOf("full","fly","short","brands","latin","roadfull","roadfly","roadshort")) {
            (tables.getValue(part).length > 1000) shouldBe true
        }
        for (input in chunks.filter { it.name.startsWith("suishen_parts_road_") }) {
            input.bufferedReader().use { it.readLine(); it.readLine().contains("OpenStreetMap") } shouldBe true
        }
    }
    "mixed and English preserve spelling and internal spaces" {
        val mixed = tables.getValue("brands")
        for (label in listOf("OpenAI", "DeepSeek", "Google Drive", "Cloudflare", "ChatGPT")) {
            mixed.contains("=$label|") shouldBe true
        }
        tables.getValue("full").contains("=上下文窗口|") shouldBe true
    }
    "preserve both full and xiaohe street collisions with a separate word namespace" {
        for (mode in listOf("full","fly")) {
            tables.getValue("road" + mode).contains("=京榆大街|") shouldBe true
            tables.getValue("roadalt" + mode).contains("=靖宇大街|") shouldBe true
            (tables.getValue("alt" + mode).length > 1000) shouldBe true
        }
        tables.getValue("brands").contains("=Xing Fu Tang|") shouldBe true
        tables.getValue("full").contains("=幸福堂|") shouldBe true
    }
    "all prefix shards ship within the load budget and map to the loader" {
        (chunks.size > 100) shouldBe true
        for (input in chunks) {
            (input.length() in 1L..262144L) shouldBe true
            val id = input.nameWithoutExtension.removePrefix("suishen_parts_")
            if (id.startsWith("settlement_")) {
                (id.removePrefix("settlement_").toInt() in 0..63) shouldBe true
                code.contains("pcall(require,\"suishen_parts_settlement_\"..h)") shouldBe true
            } else if (id.startsWith("check_")) {
                (id.removePrefix("check_").toInt() in 0..63) shouldBe true
                code.contains("pcall(require,\"suishen_parts_check_\"..j)") shouldBe true
            } else if (id.startsWith("enrich_")) {
                (id.removePrefix("enrich_").toInt() in 0..127) shouldBe true
                code.contains("pcall(require,\"suishen_parts_enrich_\"..h)") shouldBe true
            } else if (id.startsWith("streetmix_")) {
                val number=id.removePrefix("streetmix_").toInt()
                (number in 0..63) shouldBe true
                code.contains("pcall(require,\"suishen_street_mix\")") shouldBe true
                val index = lua.resolve("suishen_street_mix.lua").readText()
                index.contains("pcall(require,\"suishen_parts_streetmix_\"..shard)") shouldBe true
                index.contains("]={"+(number%32)+",") shouldBe true
            } else if (id.startsWith("locality_")) {
                (id.removePrefix("locality_").toInt() in 0..511) shouldBe true
                code.contains("pcall(require,\"suishen_parts_locality_\"..part)") shouldBe true
            } else if (id.startsWith("subject_")) {
                (id.removePrefix("subject_").toInt() in 0..192) shouldBe true
            } else if (id.startsWith("places_")) {
                val index = code.substringAfter("local places_index = {").substringBefore("\n}")
                val number = id.removePrefix("places_").toInt()
                index.contains("]=$number,") shouldBe true
            } else {
                code.contains(id) shouldBe true
            }
        }
        (lua.listFiles()!!.none { it.name.startsWith("suishen_lex_") }) shouldBe true
    }
    "restrict two-label results to the end of a sufficiently large page" {
        for (gate in listOf("env.page < 6","n <= env.page-width","not seen[a]","not seen[b]","raw:sub(1,2)","inserted[item.text]","movable(item)")) {
            code.contains(gate) shouldBe true
        }
    }
    "restrict third labels to pages with four reserved positions" {
        for (gate in listOf("env.page < 7","local width = c and 3 or 2","env.page-width","movable(item)","not seen[c]")) {
            code.contains(gate) shouldBe true
        }
    }
    "complete only whole Xiaohe syllable pairs over the longer street width" {
        code.contains("#code >= 6 and #code % 2 == 0 and 4 or width") shouldBe true
        code.contains("pair(streets,tail,span)") shouldBe true
    }
    "third and subsequent street names remain in the attributed street tables" {
        for (mode in listOf("full","fly")) {
            tables.getValue("roadmore" + mode).contains("草场巷") shouldBe true
            (tables.getValue("roadmore" + mode).count { it == '~' } > 1000) shouldBe true
        }
        code.contains("if natives == 3 then next_names(4)") shouldBe true
    }
    "cross table completions share a fixed data format" {
        tables.getValue("latinmany").contains("Prisma") shouldBe true
        tables.getValue("latinmany").contains("Barmenia") shouldBe true
        tables.getValue("roadcrossfull").contains("统一西路") shouldBe true
        tables.getValue("roadcrossfull").contains("港澜路") shouldBe true
    }
    "stem records use dedicated street modules in both schemes" {
        val roots = chunks.filter { it.name.startsWith("suishen_parts_stem_") }
        (roots.size > 20) shouldBe true
        roots.all { it.bufferedReader().use { stream -> stream.readLine(); stream.readLine().contains("OpenStreetMap") } } shouldBe true
        for (key in listOf("roadstemfull","roadstemfly")) {
            val rows = tables.getValue(key)
            (rows.count { it == '=' } > 50000) shouldBe true
            rows.contains("玉林西路") shouldBe true
        }
    }
    "stem lookup follows exact matches and consumes full Xiaohe syllables" {
        code.contains("not extra and not b") shouldBe true
        code.contains("layout ~= \"fly\" or #raw % 2 == 0") shouldBe true
        code.contains("if n == env.page and more then next_names(5)") shouldBe true
    }
    "a completed English family can retain slots and defer other labels" {
        code.contains("literal and n == env.page and (forms + 1 == n or compound)") shouldBe true
        code.contains("for i=count+1,#missing do") shouldBe true
        code.contains("env.label,env.second,env.third,env.rest,env.supplement,env.exact_spelling = query(env,raw)") shouldBe true
    }
    "the lookup covers common road names and their last typed syllable" {
        for (label in listOf("福州路","江汉路","青年路","和平路")) {
            tables.getValue("roadstemfull").contains(label) shouldBe true
        }
    }
    "ship the source notices with the public lexicon" {
        val source = assets.resolve("licenses/suishen-dictionary/shared-lookup.txt").readText()
        for (token in listOf("OpenStreetMap","ODbL","name-suggestion-index","SCOWL","simple-icons","Open Government Data License")) {
            source.contains(token) shouldBe true
        }
    }
    "lookup groups complete English technical phrases with a space" {
        val academic = tables.getValue("academic")
        // Ignore each Lua shard key. Only pipe-delimited entries represent words.
        val terms = academic.lineSequence().filter { it.isNotBlank() }.flatMap { line ->
            val stem = line.substringAfter('"').substringBefore('"')
            line.substringAfter('|').substringBeforeLast('|').split('|').asSequence().map { entry ->
                val label = entry.substringAfter('=')
                (stem + entry.substringBefore('=')) shouldBe label.replace(" ", "")
                label
            }
        }.toList()
        terms.size shouldBe 28760
        terms.distinct().size shouldBe 28760
        for (label in listOf("memory access","cloud computing","voltage regulator","signal processing")) {
            academic.contains("=$label|") shouldBe true
        }
        (chunks.filter { it.name.startsWith("suishen_parts_terms_") }.all { it.readLines().take(2).last().contains("National Academy for Educational Research") }) shouldBe true
    }
    "guard common words against unrelated street stems" {
        code.contains("[\"jintian\"]=\"今天\"") shouldBe true
        code.contains("local prefix = layout == \"full\" and frequent[raw]") shouldBe true
        code.contains("label:sub(1,#prefix)==prefix") shouldBe true
        code.contains("and not frequent[raw]") shouldBe true
    }
    "third street stem keeps the same Chinese place name" {
        tables.getValue("roadstemfull").contains("=银环路~银环巷~银环街|") shouldBe true
        for (name in listOf("roadstemfull","roadstemfly")) {
            (tables.getValue(name).split('|').count { line -> line.count { it == '~' } == 2 } > 200) shouldBe true
        }
    }
    "technical completion and ambiguous choices are bounded" {
        code.contains("if visits > 20 then return end") shouldBe true
        code.contains("if n >= 1 and n <= 3 then return names end") shouldBe true
        code.contains("cut and #tail+3 >= cut+2") shouldBe true
        code.contains("nearby(terms,tail,5,nil,true)") shouldBe true
        code.contains("if not extra and not b and layout ~= \"fly\" then") shouldBe true
        code.contains("if not extra and #raw >= 8 then") shouldBe true
    }
    "street shapes agree with the map and public spellings" {
        for (label in listOf("南锣鼓巷", "五道营胡同", "烟袋斜街", "东交民巷")) {
            tables.getValue("roadstemfull").contains(label) shouldBe true
            tables.getValue("roadstemfly").contains(label) shouldBe true
        }
    }
    "keep matching city names behind common homophones" {
        code.contains("chengdu = \"成都\"") shouldBe true
        code.contains("city and label:sub(1,#city)==city") shouldBe true
    }
    "offer space variants behind the original word" {
        for (word in listOf("Carry Out", "Foot Locker", "Van Dal", "Coffee House")) {
            tables.getValue("brandspace").contains("=$word|") shouldBe true
        }
        code.contains("if a and a:lower()==raw then") shouldBe true
        code.contains("extra = exact(terms,tail)") shouldBe true
        code.contains("if not a and not extra then extra = nearby(terms,tail,5,nil,true)") shouldBe true
    }
    "exact public features are independently readable in both schemes" {
        fun parseFeatures(sheet: String): List<String> = tables.getValue(sheet)
            .lineSequence().filter { it.isNotBlank() }.flatMap { row ->
                row.substringAfter('|').substringBeforeLast('|').split('|').asSequence()
                    .flatMap { field -> field.substringAfter('=').split('~').asSequence() }
            }.toList()
        val one = parseFeatures("geonamefull")
        val two = parseFeatures("geonamefly")
        one.size shouldBe 73608
        two.size shouldBe one.size
        one.toSet().size shouldBe one.size
        (two.toSet() == one.toSet()) shouldBe true
    }
    "a short lane, a stop and an unusual street survive filtering" {
        for (table in listOf("geonamefull","geonamefly")) {
            val payload = tables.getValue(table)
            for (word in listOf("宫巷","鱼池口","直大方伯")) payload.contains(word) shouldBe true
        }
        val names = chunks.filter { it.name.startsWith("suishen_parts_geo_") }
        names.isNotEmpty() shouldBe true
        names.all { it.readLines().take(2).last().contains("ODbL 1.0") } shouldBe true
    }
    "extensions respect schema, complete syllables and protected positions" {
        for (token in listOf("env.page < 7","aligned = mode == \"full\" or #raw % 2 == 0","group(\"geoname\"..mode)","group(\"geotailfull\"),false,frequent[raw]","mode ~= \"fly\" and not frequent[raw]")) {
            code.contains(token) shouldBe true
        }
        (code.indexOf("earlier(env, raw)") < code.indexOf("group(\"geoname\"..mode)")) shouldBe true
    }
    "complete technical terms from an existing head without merging related labels" {
        tables.getValue("hintbrand").contains("Carry Out") shouldBe true
        tables.getValue("hintlatin").contains("headhunter~headhunting") shouldBe true
        tables.getValue("hintphrase").contains("heating capacitor") shouldBe true
        for (name in listOf("hinttermfull","hinttermfly")) {
            val body = tables.getValue(name)
            body.contains("磁场调整器") shouldBe true
            body.contains("电荷损失法") shouldBe true
        }
    }
    "short codes are an exact uppercase allow list and not fuzzy pinyin" {
        val rows = tables.getValue("addonshort")
        rows.count { it == '=' } shouldBe 78
        for (key in listOf("jbl","dji","byd","amd","bmw","zte")) {
            rows.contains("[\"$key\"]=\"|=" + key.uppercase() + "|\"") shouldBe true
        }
        rows.contains("[\"jin\"]") shouldBe false
        code.contains("if #raw == 3 then") shouldBe true
        code.contains("env.page >= 7 and env.layout ~= \"fly\"") shouldBe true
    }
    "allow a short exact label and the rest of its name to coexist" {
        code.contains("nearby(bucket(env,\"brands\",raw),tail,2,a,false,true)") shouldBe true
        for (name in listOf("Roborock","Hisense","Michelin")) {
            tables.getValue("addonbrandprefix").contains(name) shouldBe true
        }
    }
    "word forms have their own English-only prefix list" {
        tables.getValue("addonword").contains("downloaded") shouldBe true
        code.contains("mode == \"en\" and #raw >= 6 then append(group(\"addonwordprefix\"))") shouldBe true
        for (name in listOf("preprocessing","microservices","cybersecurity")) {
            tables.getValue("addontech").contains(name) shouldBe true
        }
    }
    "professional entries use the reviewed readings for chong" {
        val t = tables.getValue("addonzhfull")
        for (label in listOf("quchong=词库去重","chongshi=错误重试","chongpai=候选重排","pianyi=色温偏移")) {
            t.contains(label) shouldBe true
            tables.getValue("addonzhfly").contains(label.substringAfter("=")) shouldBe true
        }
    }
    "the public map covers both full pinyin and Flypy in new town shards" {
        for (table in listOf("townfull","townfly")) {
            val rows = tables.getValue(table)
            for (word in listOf("清远广清大道","上海虹桥路","北京立汤路","无锡具区路")) rows.contains(word) shouldBe true
        }
        tables.getValue("townfull").contains("|shanghaihongqiaolu=上海虹桥路") shouldBe true
        tables.getValue("townfull").contains("|shanghaihongqiao=上海虹桥路") shouldBe true
    }
    "route only the matching town key after confirming its city" {
        code.contains("cities[mode][raw:sub(1,n)]") shouldBe true
        code.contains("exact(bucket(env,\"town\"..mode,prefix),raw)") shouldBe true
        code.contains("mode == \"full\" and #raw >= 5 and #raw <= 10") shouldBe true
        tables.getValue("initial").contains("上海虹桥路") shouldBe true
    }
    "new street names remain separated from the brand and word tables" {
        val shards = chunks.filter { it.name.startsWith("suishen_parts_town_") || it.name.startsWith("suishen_parts_initial_") }
        (shards.size > 100) shouldBe true
        shards.all { it.readLines().take(2).last().contains("ODbL 1.0") } shouldBe true
        for (k in listOf("townsolofull","townsolofly")) (tables.getValue(k).length > 50000) shouldBe true
        assets.resolve("licenses/suishen-dictionary/shared-lookup.txt").readText().contains("City road, alley") shouldBe true
    }
    "bounded case-preserving continuations retain several brands after a common head" {
        val near = tables.getValue("addonnear")
        for (word in listOf("CircleCI","Drogasil","Huadoo","Unowhy")) near.contains(word) shouldBe true
        code.contains("if not c and mode ~= \"fly\" and #raw >= 4") shouldBe true
    }
    val places = chunks.filter { it.name.startsWith("suishen_parts_places_") }
    "all new lookup shards are reachable via an unambiguous prefix" {
        val pairs = code.substringAfter("local places_index = {").substringBefore("\n}").trim().lines()
        val starts = pairs.map { it.substringAfter("\"").substringBefore("\"") }.toSet()
        starts.size shouldBe pairs.size
        starts.none { it.length == 3 && it.take(2) in starts } shouldBe true
        pairs.map { it.substringAfter("]=").removeSuffix(",").toInt() }.toSet() shouldBe (1..places.size).toSet()
        places.size shouldBe 132
    }
    "brand and county lookup is subordinate to normal exact choices" {
        code.contains("if not c and #raw >= 4 and (mode == \"en\" or not frequent[raw])") shouldBe true
        code.contains("if not c and mode ~= \"fly\" then") shouldBe true
        code.contains("if not c then append(hit.near) end") shouldBe true
        code.contains("pcall(require,\"suishen_parts_places_\"..part)") shouldBe true
    }
    "preserve brand case, original technical spellings and road sections" {
        val labels = listOf("CeraVe","Moleskine","thresholding","海宁硖许公路","阿尔山共建街").toMutableSet()
        for (file in places) {
            val text = file.readText()
            labels.removeAll { text.contains(it) }
        }
        labels.isEmpty() shouldBe true
    }
    "map and structured labels retain their credits" {
        places.all { it.readLines().first().contains("OpenStreetMap contributors, ODbL 1.0") } shouldBe true
        val notice = assets.resolve("licenses/suishen-dictionary/shared-lookup.txt").readText()
        notice.contains("Wikidata under CC0") shouldBe true
        notice.contains("suishen_parts_places_*.lua") shouldBe true
    }
    "compact place data stays behind exact word boundaries" {
        code.contains("block:find(\"|\"..raw..\"=\",1,true)") shouldBe true
        code.contains("block:find(\"|\",pos+1,true)") shouldBe true
        code.contains("type(data) == \"string\"") shouldBe true
        code.contains("type(data) == \"table\"") shouldBe true
        code.contains("cache[part][raw]") shouldBe false
    }
    "all compact place records have explicit columns and valid keys" {
        var count = 0
        val key = Regex("[a-z]{3,40}")
        for (item in places) {
            val line = item.readLines().last()
            line.startsWith("return \"|") shouldBe true
            line.endsWith("|\"") shouldBe true
            for (entry in line.removePrefix("return \"|").removeSuffix("|\"").split('|')) {
                val code = entry.substringBefore("=")
                if (!code.matches(key) || entry.count { it == '=' } != 1 || entry.count { it == '^' } != 3) {
                    error("Invalid compact block at ${item.name} / $code")
                }
                count++
            }
        }
        count shouldBe 225657
    }

    val subjects = chunks.filter { it.name.startsWith("suishen_parts_subject_") }
    "professional term keys belong to the correct block and never collide" {
        subjects.size shouldBe 193
        val seen = HashSet<String>()
        val allowed = Regex("[a-z]{4,31}")
        for (item in subjects) {
            val number = item.nameWithoutExtension.substringAfterLast('_').toInt()
            val line = item.readLines().last()
            line.startsWith("return \"|") shouldBe true
            line.endsWith("|\"") shouldBe true
            for (row in line.removePrefix("return \"|").removeSuffix("|\"").split('|')) {
                val key = row.substringBefore("=")
                check(key.matches(allowed) && seen.add(key))
                val part = (key[0].code*71 + key[1].code*47 + key[2].code*31 + key[3].code*19) % 193
                check(part == number)
                val value = row.substringAfter("=")
                val labels = value.substringBefore("^").split("~")
                check(labels.size in 1..2 && labels.toSet().size == labels.size && labels.none { it.isBlank() })
                check(value.count { it == '^' } <= 1)
                value.substringAfter("^","").split("~").filter { it.isNotEmpty() }.forEach { check(it in labels) }
            }
        }
        seen.size shouldBe 268369
    }
    "keep accents punctuation and natural spaces in professional labels" {
        val wanted = mutableSetOf("Fjällräven", "Caran d'Ache", "CamelBak", "Paper Mate", "batch normalization", "confidence interval")
        for (item in subjects) {
            val data = item.readText()
            wanted.removeAll { data.contains("=$it|") || data.contains("=$it^") }
        }
        wanted.isEmpty() shouldBe true
    }
    "additional English spellings respect empty slots and expose source credits" {
        code.contains("if not c and mode ~= \"fly\" and #raw >= 4") shouldBe true
        code.contains("append(professional(env,raw,mode))") shouldBe true
        code.contains("name:lower() == raw and name ~= a and name ~= b") shouldBe true
        val notice = assets.resolve("licenses/suishen-dictionary/shared-lookup.txt").readText()
        notice.contains("OpenAlex, CC0") shouldBe true
        notice.contains("Wikidata under CC0") shouldBe true
    }
    "delay the choice between a complete spelling and a longer entry until page length is known" {
        code.contains("env.exact_spelling = query(env,raw)") shouldBe true
        code.contains("if visible >= 4 and c and not seen[c] then") shouldBe true
        code.contains("if env.exact_spelling and not seen[env.exact_spelling] then") shouldBe true
        code.contains("c,extra = extra,c") shouldBe true
    }

    val masks = chunks.filter { it.name.startsWith("suishen_parts_check_") }
        .associate { it.nameWithoutExtension.substringAfterLast('_').toInt() to it.readLines().last().substringAfter('"').substringBefore('"') }
    val districts = chunks.filter { it.name.startsWith("suishen_parts_locality_") }
    "verify all city and professional lookup slots including exact hash collisions" {
        districts.size shouldBe 512
        masks.size shouldBe 64
        for (s in masks.values) check(s.length == 65536 && s.all { it in 'A'..'P' })
        var count = 0
        for (item in districts) {
            val part = item.nameWithoutExtension.substringAfterLast('_').toInt()
            for (line in item.readLines().filter { it.startsWith("[") }) {
                val slot = line.substringAfter('[').substringBefore(']').toInt()
                val keys = HashSet<String>()
                for (entry in line.substringAfter('"').substringBefore('"').trim('|').split('|')) {
                    val k = entry.substringBefore('=')
                    check(k[0] in "pxe" && k.length in 5..41 && k.all { it in 'a'..'z' } && keys.add(k))
                    val h = k.fold(0L) { h,c -> (131*h + c.code) % 16777213 }.toInt()
                    check(part == h/256%512 && slot == h/131072)
                    val bits = masks.getValue(h%64)[h/256] - 'A'
                    check((bits and (1 shl (h/64%4))) != 0)
                    count++
                }
            }
        }
        count shouldBe 785100
    }
    "late route supplements keep optional lookups bounded and credited" {
        code.contains("return exact(chunk[math.floor(slot/512)],prefix..raw)") shouldBe true
        code.contains("if options then append(options,true) end") shouldBe true
        code.contains("if env.page < 7 then return a,b,c,rest,supplement end") shouldBe true
        val notice = assets.resolve("licenses/suishen-dictionary/shared-lookup.txt").readText()
        notice.contains("suishen_parts_locality_*.lua") shouldBe true
        notice.contains("OpenStreetMap contributors, ODbL 1.0") shouldBe true
    }
    "respect product capitalization and punctuation without mandatory replacement" {
        val forms = chunks.single { it.name == "suishen_parts_surfacenames.lua" }
        val data = forms.readLines().filter { it.startsWith("[") }
        data.size shouldBe 2061
        val unique = HashSet<String>()
        val expected = mapOf("briggsriley" to "Briggs & Riley", "blackanddecker" to "Black & Decker", "wolverine" to "Wolverine", "samplesi" to "sample size", "batchsize" to "batch size")
        val actual = HashSet<String>()
        val letters = Regex("[a-z]{4,31}")
        for (line in data) {
            val s = line.split('"')
            check(s.size == 5 && s[1].matches(letters) && unique.add(s[1]))
            val words = s[3].split('~')
            check(words.none { it.isBlank() } && words.size == words.toSet().size && words.size in 1..2)
            if (expected[s[1]]?.let { it in words } == true) actual.add(s[1])
        }
        actual shouldBe expected.keys
        code.contains("if variant then append(variant,true) end") shouldBe true
        val notice = assets.resolve("licenses/suishen-dictionary/shared-lookup.txt").readText()
        notice.contains(forms.name) shouldBe true
    }
    "English completions and brand spelling indexes keep all keys unique and routed" {
        val files = chunks.filter { it.name.startsWith("suishen_parts_labels_") }
        files.size shouldBe 34
        val route = code.substringAfter("local labels_index = {").substringBefore("\n}")
        val keys = HashSet<String>()
        val spelling = Regex("[be][a-z]{4,30}")
        val found = HashSet<String>()
        for (file in files) {
            val name = file.nameWithoutExtension.removePrefix("suishen_parts_")
            val slots = HashSet<Int>()
            file.forEachLine { row ->
                if (row.startsWith("[")) {
                    val parts = row.split('"')
                    val slot = parts[0].removePrefix("[").substringBefore("]").toInt()
                    check(parts.size == 3 && slot in 0..127 && slots.add(slot))
                    check(parts[1].startsWith("|") && parts[1].endsWith("|"))
                    for (entry in parts[1].drop(1).dropLast(1).split('|')) {
                        val key = entry.substringBefore('=')
                        check(key.matches(spelling) && keys.add(key))
                        check(key.drop(1).fold(0) { h,c -> (h * 131 + c.code) % 128 } == slot)
                        val first = key.substring(1,3)
                        check(route.contains("[\"$first\"]=\"$name\","))
                        val words = entry.substringAfter('=', "").split('~')
                        check(words.size in 1..2 && words.size == words.toSet().size && words.none { it.isBlank() })
                        if (key == "bangeli" && "Angeli" in words) found.add(key)
                        if (key == "eangeli" && "angelic" in words) found.add(key)
                        if (key == "baudioquest" && "AudioQuest" in words) found.add(key)
                    }
                }
            }
        }
        found.size shouldBe 3
        keys.size shouldBe 179977
        code.contains("and label ~= prefer then") shouldBe true
        code.contains("if not inserted[missing[i]] and not seen[missing[i]] then") shouldBe true
        code.contains("if mode == \"en\" and #raw >= 6 then append(exact(spellings") shouldBe true
    }
    "compact spelling buckets require exact label keys" {
        code.contains("slot = (slot * 131 + raw:byte(i)) % 128") shouldBe true
        code.contains("append(exact(spellings,\"b\"..raw),true)") shouldBe true
        code.contains("append(exact(spellings,\"e\"..raw),true)") shouldBe true
        code.contains("return rows[slot]") shouldBe true
        val files = chunks.filter { it.name.startsWith("suishen_parts_labels_") }
        files.sumOf { file -> file.readLines().count { it.startsWith("[") } } shouldBe 4352
    }
    "street priority rejects private editors, sensitive input and no learning" {
        for (mask in 0..15) {
            val enabled = mask and 1 != 0
            val text = mask and 2 != 0
            val privacy = mask and 4 != 0
            val noLearning = mask and 8 != 0
            InputOptions.allowAddressPriority(enabled, text, privacy, noLearning) shouldBe (mask == 3)
        }
    }
    "only the full Pinyin layout has optional street priority" {
        for (name in listOf("rime_ice","double_pinyin_flypy","melt_eng")) {
            val chain = rime.resolve("$name.custom.yaml").readText()
            chain.lines().count { it.trim() == "- lua_filter@*suishen_addresses" } shouldBe (if (name=="rime_ice") 1 else 0)
        }
        val src = lua.resolve("suishen_addresses.lua").readText()
        for (s in listOf("ascii_mode","_suishen_private","_suishen_disable_lexicon","suishen_addresses","cityMatches","ctx.caret_pos == #raw","for i=2,#list","real.type:match")) {
            src.contains(s) shouldBe true
        }
        for (s in listOf("io.open","os.execute","update_entry(","commit_text(","set_option(")) src.contains(s) shouldBe false
    }
    "alternate pinyin and English keys resolve only in their own shard" {
        val keys = mutableSetOf<String>()
        val examples = mutableSetOf<String>()
        val wanted = mapOf("pwuhanchanghulu" to "武汉长湖路","xwuhjihhulu" to "武汉长湖路","bheroku" to "Heroku","baffinitydesigner" to "Affinity Designer")
        for (part in 0..7) {
            lua.resolve("suishen_parts_variants_$part.lua").forEachLine { line ->
                if (line.startsWith("[")) {
                    val slot = line.substringAfter("[").substringBefore("]").toInt()
                    for (record in line.substringAfter("\"|").substringBeforeLast("|\"").split("|")) {
                        val key = record.substringBefore("=")
                        check(keys.add(key))
                        val h = key.fold(0) { n,c -> (n * 131 + c.code) % 1024 }
                        check(h % 8 == part && h / 8 == slot)
                        val names = record.substringAfter("=").split("~")
                        check(names.size==names.toSet().size && names.none { it.isEmpty() })
                        if (wanted[key]?.let { it in names } == true) examples.add(key)
                    }
                }
            }
        }
        keys.size shouldBe 13574
        examples.size shouldBe 4
    }
    "the learned boundary fallback only displaces partial native phrases below the fourth slot" {
        val body=code.substringAfter("local function partial_slot").substringBefore("function M.tags_match")
        for (guard in listOf("item.start ~= 0","item._end <= 0","item._end >= #raw","genuine.type == \"phrase\"","math.max(4, env.page - 3)","actual.type:match(\"^user_\")","yield(tail[replacement])")) {
            body.contains(guard) shouldBe true
        }
        code.contains("env.layout ~= \"en\" and env.page >= 6") shouldBe true
        code.contains("probe(") shouldBe false
    }
    "mixed street spellings resolve to the correct shard and never replace existing entries" {
        code.contains("mode == \"full\" and not a and not frequent[raw] and #raw >= 7") shouldBe true
        val index = lua.resolve("suishen_street_mix.lua").readText()
        val seen = mutableSetOf<String>()
        val labels = mutableSetOf<String>()
        val sizes = Regex("""\["([a-z]{5})"\]=\{(\d+),(\d+),(\d+)\}""").findAll(index).associate {
            it.groupValues[1] to it.groupValues.drop(2).map(String::toInt)
        }
        val shards = chunks.filter { it.name.startsWith("suishen_parts_streetmix_") }
        shards.size shouldBe 64
        val keyShape = Regex("[a-z]{7,30}")
        val labelShape = Regex("[一-鿿]{4,}")
        for (shard in shards) {
            val n=shard.nameWithoutExtension.substringAfterLast('_').toInt()
            shard.forEachLine { line ->
                if (line.startsWith("[")) {
                    val slot=line.substringAfter('[').substringBefore(']').toInt()
                    for (entry in line.substringAfter("\"|").substringBeforeLast("|\"").split('|')) {
                        val key=entry.substringBefore('=')
                        val label=entry.substringAfter('=')
                        val gate = sizes.getValue(key.take(5))
                        check(gate[0] + 32 * (slot / 256 % 2) == n && key.length in gate[1]..gate[2])
                        check(key.fold(0) { h,c -> (h * 131 + c.code) % 1024 } == slot)
                        check(keyShape.matches(key) && labelShape.matches(label) && seen.add(key))
                        labels.add(label)
                    }
                }
            }
        }
        seen.size shouldBe 291446
        labels.size shouldBe 251135
    }
    "generated shards retain group boundaries and exact slots" {
        var groups = 0
        var slots = 0
        var total = 0
        for (file in chunks) {
            val text = file.readLines()
            val header = text.firstOrNull { it.startsWith("return ") } ?: continue
            if (!header.startsWith("return require(\"suishen_blocks\").")) continue
            total++
            header.endsWith("([==[!") shouldBe true
            text.last() shouldBe "]==])"
            val isGrouped = header.contains(".groups(")
            for (line in text) {
                if (line.startsWith(" [\"")) {
                    check(isGrouped && line.endsWith("|\","))
                    groups++
                } else if (line.startsWith("[")) {
                    check(!isGrouped && line.endsWith("|\","))
                    slots++
                }
            }
        }
        total shouldBe 1195
        groups shouldBe 101782
        slots shouldBe 103676
        val reader = lua.resolve("suishen_blocks.lua").readText()
        reader.contains("block:find(tag,first,true)") shouldBe true
        reader.contains("head >= stop") shouldBe true
        reader.contains("tail < stop") shouldBe true
        for (token in listOf("io.open", "loadfile(", "os.execute", "commit_text(", "set_option(", "package.loaded")) {
            reader.contains(token) shouldBe false
        }
    }
    "optional completions are exact keyed and preserve prior extensions" {
        val extra = chunks.filter { it.name.startsWith("suishen_parts_enrich_") }
        extra.size shouldBe 128
        val keys = HashSet<String>()
        val words = HashSet<String>()
        val full = HashSet<String>()
        val streetKeys=HashSet<String>()
        val streetWords=HashSet<String>()
        val keyShape = Regex("[ep][a-z]{6,30}")
        for (file in extra) {
            val shard = file.nameWithoutExtension.substringAfterLast('_').toInt()
            val line = file.readLines().last()
            check(line.startsWith("return \"|") && line.endsWith("|\""))
            for (row in line.removePrefix("return \"|").removeSuffix("|\"").split('|')) {
                val key = row.substringBefore('=')
                val word = row.substringAfter('=')
                check(keyShape.matches(key) && keys.add(key))
                check(key.drop(1).fold(0) { h, c -> (h * 131 + c.code) % 128 } == shard)
                check(word.isNotBlank() && word.none { it in "|=~^\"\\" })
                if (word.first() in '一'..'鿿') {
                    check(key.startsWith("p") && key.length in 8..29 && key.last() in "ljdqxftsh")
                    check(word.length in 3..10 && word.all { it in '一'..'鿿' })
                    check(streetKeys.add(key) && streetWords.add(word))
                    continue
                }
                words.add(word)
                val canon = java.text.Normalizer.normalize(
                    word.replace("ø", "o").replace("Ø", "O"), java.text.Normalizer.Form.NFKD
                ).lowercase().filter { it in 'a'..'z' }
                check(canon.startsWith(key.drop(1)) && canon.length - key.length + 1 in 0..4)
                if (key.drop(1) == canon) full.add(word)
            }
        }
        keys.size shouldBe 464574
        (keys.size-streetKeys.size) shouldBe 433303
        streetWords.size shouldBe 31271
        streetKeys.size shouldBe 31271
        words.size shouldBe 49738
        full shouldBe words
        code.contains("if not a and not frequent[raw] and (mode==\"full\" or mode==\"en\")") shouldBe true
        code.contains("block:find(\"|\"..prefix..raw..\"=\",1,true)") shouldBe true
    }
    "Latin prioritization is scoped to eligible, non-private editors" {
        for (mask in 0..15) {
            InputOptions.allowLatinPriority(mask and 1 != 0, mask and 2 != 0, mask and 4 != 0, mask and 8 != 0) shouldBe (mask == 3)
        }
    }
    "brand switch is wired to the first-page safeguards in the shared module" {
        val src = assets.parentFile.resolve("java/com/osfans/trime")
        val service = src.resolve("ime/core/TrimeInputMethodService.kt").readText()
        val settings = src.resolve("unified/UnifiedSettingsActivity.kt").readText()
        service.contains("setRuntimeOption(\"_suishen_disable_latin_rank\", !prioritizeLatin)") shouldBe true
        settings.contains("InputOptions.setLatinPriority(this, it)") shouldBe true
        for (guard in listOf("pinyin_path(raw)", "item:get_genuine()", "genuine.type:match(\"^user\")", "frequent[raw]", "get_option(\"_suishen_disable_latin_rank\")", "#full-#raw>4", "if #list==env.page then flush() end")) {
            code.contains(guard) shouldBe true
        }
    }
    "multiple Latin labels still honor option and pinyin safeguards" {
        val pair = code.substringAfter("refine_pair = function(").substringBefore("local function latin_emit")
        pair.contains("env.page~=7") shouldBe true
        pair.contains("get_option(\"_suishen_disable_latin_rank\")") shouldBe true
        pair.contains("pinyin_path(raw)") shouldBe true
        pair.contains("frequent[raw]") shouldBe true
    }
    "full spelling competes only with longer added labels and displaced names remain accessible" {
        code.contains("if not first_case or not preferred then return end") shouldBe true
        code.contains("if key and #key>#raw and key:sub(1,#raw)==raw and not protect(name)") shouldBe true
        code.contains("if displaced then more=(displaced..\"~\"..rest)") shouldBe true
        code.contains("if #slots < #missing then return end") shouldBe true
    }
    "technical phrases move above synthetic run-ons only in dedicated Android English" {
        val term = code.substringAfter("local function typed_term(").substringBefore("local function latin_emit")
        for (gate in listOf("slot ~= 2", "schema_id ~= \"melt_eng\"", "#raw < 8", "text:gsub(\"[ %-]\", \"\") ~= raw",
                "literal.type ~= \"sentence\"", "real.type ~= \"sentence\"", "literal.text:lower() ~= raw", "return enrich(raw, \"en\") == text")) {
            term.contains(gate) shouldBe true
        }
    }
    "the literal stays selectable and the existing Latin preference switch applies" {
        val emit = code.substringAfter("local function latin_emit(").substringBefore("function M.tags_match")
        emit.contains("_suishen_disable_latin_rank") shouldBe true
        emit.contains("if typed_term(env, raw, text, list[1], slot) then\n                list[2] = list[1]\n                slot = 1\n            end\n            if slot == 2 and mobile_completion(env, raw, full, text, list[1], label) then\n                list[2] = list[1]\n                slot = 1\n            end\n            list[slot] = label") shouldBe true
    }
    "desktop corrections require a native fallback for a full term" {
        val t = code.substringAfter("local function typed_term(").substringBefore("local function latin_emit")
        for (s in listOf("schema_id == \"wanxiang_english\"", "literal.type ~= \"fallback\"", "real.type ~= \"fallback\"", "first == text", "literal._end ~= #raw"))
            t.contains(s) shouldBe true
    }
    "inserted period requires an unbroken lowercase match in Android English" {
        val t = code.substringAfter("local function typed_term(").substringBefore("local function latin_emit")
        t.contains("first:match(\"^[a-z]+ [a-z]+%.[a-z]+$\")") shouldBe true
        t.contains("first:gsub(\"[ %.]\", \"\") ~= raw") shouldBe true
    }
    "routed English promotion checks the source, span and current label" {
        val t = code.substringAfter("local function routed_second(").substringBefore("local function typed_term")
        for (s in listOf("slot ~= 2", "literal.start ~= 0", "literal._end ~= #raw", "schema ~= \"melt_eng\"", "literal.type ~= kind", "genuine.type ~= kind", "return enrich(raw, \"en\") == text"))
            t.contains(s) shouldBe true
    }
    "word boundary and inflection guards are distinct" {
        val t = code.substringAfter("local function routed_second(").substringBefore("local function typed_term")
        for (s in listOf("rest > 4 or #raw < 9", "#tail <= rest", "desktop and rest == 0 and text == raw", "first:lower():gsub(\" \", \"\") ~= raw", "first:lower() ~= raw"))
            t.contains(s) shouldBe true
    }
    "street priority retains the previous switch on upgrade" {
        InputOptions.addressMode(false, false) shouldBe 0
        InputOptions.addressMode(true, false) shouldBe 1
        InputOptions.addressMode(false, true) shouldBe 0
        InputOptions.addressMode(true, true) shouldBe 2
    }
    "English public heads fill only spare slots after all originals" {
        val rule = ReviewedLexicon.read(lua.resolve("suishen_word_heads.lua"))
        for (token in listOf("n>0 and n<7 and not protected and not seen", "melt_eng", "_suishen_disable_latin_rank", "_suishen_private", "_suishen_disable_lexicon", "ctx.caret_pos~=#raw", "g.type:match(\"^user\")")) rule.contains(token) shouldBe true
        (rule.indexOf("yield(cand)") in 1 until rule.indexOf("yield(Candidate(")) shouldBe true
        rule.contains("commit_text") shouldBe false
    }
    "English headwords cover all shards and carry their licence" {
        ('a'..'z').sumOf { ch -> ReviewedLexicon.read(lua.resolve("suishen_scowl_$ch.lua")).lines().count { it.startsWith("[") } } shouldBe 35281
        assets.resolve("licenses/suishen-dictionary/SCOWL-LICENSE.txt").isFile shouldBe true
        for (schema in listOf("rime_ice","double_pinyin_flypy")) rime.resolve("$schema.custom.yaml").readText().contains("suishen_word_heads") shouldBe false
    }
    "Spelling repair handles wrapped secondary table entries and public lookup" {
        val rule = ReviewedLexicon.read(lua.resolve("suishen_word_heads.lua"))
        for (token in listOf("suishen_more", "suishen_lexicon", "full(c,raw,raw,\"table\")", "c.text==label and g.text==label", "g.start==0", "g._end==#raw", "full(c,raw,dotted,\"sentence\")")) rule.contains(token) shouldBe true
        rule.contains("g.type==\"completion\"") shouldBe false
    }
    "Spelling repair swaps two original objects only after checking all protected entries" {
        val rule = ReviewedLexicon.read(lua.resolve("suishen_word_heads.lua"))
        for (token in listOf("n==1 and generated(cand,raw)", "if n==7 then flush()", "held[1],held[exact]=held[exact],held[1]", "if exact and not protected and ctx.input==raw", "cand.type:match(\"^user\")")) rule.contains(token) shouldBe true
        rule.contains("commit_text(") shouldBe false
    }
    "full city priority reuses public street labels and requires a complete key" {
        val text=lua.resolve("suishen_addresses.lua").readText()
        val direct=text.substringAfter("local function firstFullStreet").substringBefore("local function emit(")
        for (x in listOf("not state.labels", "_suishen_street_first", "env.limit~=7", "street_mix.lookup(raw)",
            "state.labels[a.text]", "state.labels[b.text]", "not citySpelled(b.text,raw)", "not streetEnd(b.text,raw)",
            "math.min(#list,7)", "list[1],list[j]=b,a")) direct.contains(x) shouldBe true
        text.contains("firstStreet(list,raw,env,state)\n    firstFullStreet(list,raw,env,state)") shouldBe true
    }
    "full city priority keeps genuine candidates and never manufactures a replacement" {
        val direct=lua.resolve("suishen_addresses.lua").readText()
            .substringAfter("local function firstFullStreet").substringBefore("local function emit(")
        for (x in listOf("learned(a)", "learned(b)", "g.type~=\"sentence\"", "g.text~=a.text",
            "g._end~=#raw", "road.type~=\"suishen_lexicon\"", "road.text~=b.text", "road._end~=#raw"))
            direct.contains(x) shouldBe true
        for (x in listOf("Candidate(", "table.insert(", "ctx.input=", "table.remove(", "commit_text(", "set_option("))
            direct.contains(x) shouldBe false
    }
    "full street priority accepts a genuine sentence only with a matching public spelling" {
        val addr=lua.resolve("suishen_addresses.lua").readText()
        val direct=addr.substringAfter("local function firstFullStreet").substringBefore("local function emit(")
        for (x in listOf("loadLabels(raw,env,state)", "road.type~=b.type", "road.type~=\"sentence\"",
            "road.start~=0", "road._end~=#raw", "road.text~=b.text", "not possible", "state.labels[a.text]"))
            direct.contains(x) shouldBe true
    }
    "long city keys bypass mixed reranking and require an opted in seven item page" {
        val addr=lua.resolve("suishen_addresses.lua").readText()
        for (x in listOf("if raw and #raw>32 and (env.limit~=7", "if #raw<=32 and first[i].type",
            "section[word:sub(-6,-4)]", "raw:sub(-4)==\"duan\"", "raw:sub(-4)==\"fang\""))
            addr.contains(x) shouldBe true
        val longKeys=addr.substringAfter("if #raw>32 then").substringBefore("return")
        longKeys.contains("firstFullStreet(list,raw,env,state)") shouldBe true
        longKeys.contains("firstStreet(") shouldBe false
    }
    "case-sensitive three letter labels are public, unambiguous or offered as alternatives" {
        val body=lua.resolve("suishen_english_supplement.lua").readText()
        val code=body.substringAfter("local triplet_codes = {").substringBefore("local function short_form")
        code.lines().count { it.startsWith("    [") } shouldBe 283
        for (entry in listOf("[\"gpt\"]={\"GPT\"}", "[\"dna\"]={\"DNA\"}", "[\"arm\"]={\"ARM\",\"arm\"}", "[\"may\"]={\"May\",\"may\"}"))
            code.contains(entry) shouldBe true
        code.contains("[\"the\"]") shouldBe false
    }
    "case variants respect language, privacy, caret and user choices" {
        val body=lua.resolve("suishen_english_supplement.lua").readText()
        for (entry in listOf("s.schema_id~=\"melt_eng\"", "ctx.input~=raw", "ctx.caret_pos~=3",
                "_suishen_private", "_suishen_disable_lexicon", "_suishen_disable_latin_rank",
                "_suishen_disable_english_completion", "not protected and distinct", "top[1].text==raw and #top==7", "table.insert(top,2,", "g.type:match(\"^user\")"))
            body.contains(entry) shouldBe true
    }
    "street priority only reorders a single exact embedded acronym" {
        val rule=lua.resolve("suishen_addresses.lua").readText()
        val body=rule.substringAfter("local function embeddedToken").substringBefore("local function emit(")
        for (gate in listOf("mixed=a.type==\"suishen_inline_mixed\"", "g.type~=a.type", "g.text~=a.text", "raw:find(key,1,true)", "not raw:find(key,start+1,true)",
                "start-1<#left/3", "#raw-finish<#right/3", "embeddedToken(a.text,raw)",
                "next(state.labels)~=b.text", "next(state.labels,b.text)", "list[1],list[j]=b,a")) body.contains(gate) shouldBe true
        for (item in listOf("GPU","gpu","资阳","南京","commit_text(","set_option(","Candidate(")) body.contains(item) shouldBe false
    }
    "mixed sentence changes stay in full pinyin street mode" {
        val rule=lua.resolve("suishen_addresses.lua").readText()
        for (gate in listOf("ctx.caret_pos == #raw","suishen_addresses","_suishen_street_first","_suishen_private",
                "_suishen_disable_lexicon","traditionalization","ascii_mode","rime_ice","env.limit~=7",
                "learned(a)", "learned(b)", "g.type~=\"sentence\"", "g.start~=0", "g._end~=#raw", "road.type~=b.type"))
            rule.contains(gate) shouldBe true
    }
    "standalone English surface spellings use exact public keys" {
        val body=ReviewedLexicon.read(lua.resolve("suishen_english_supplement.lua"))
        val forms=body.substringAfter("local surfaceForms={").substringBefore("local function exactForms")
        val codes=forms.lineSequence().filter { it.contains("]={") }.map { it.substringAfter("[\"").substringBefore("\"]") }.toList()
        codes.size shouldBe 3984
        codes.distinct().size shouldBe codes.size
        val old=body.substringAfter("local triplet_codes = {").substringBefore("local function short_form")
        codes.any { old.contains("[\""+it+"\"]") } shouldBe false
        forms.lineSequence().filter { it.contains("]={") }.sumOf { (it.count { c -> c=='"' } / 2) - 1 } shouldBe 3990
    }
    "surface spellings respect privacy cursor page size and existing spellings" {
        val body=lua.resolve("suishen_english_supplement.lua").readText()
        val rules=body.substringAfter("local function exactForms").substringBefore("local triplet_codes = {")
        for (gate in listOf("surfaceForms[raw]","ctx.input~=raw","ctx.caret_pos~=#raw","melt_eng","menu/page_size","_suishen_private","ascii_mode","_suishen_disable_lexicon",
                "_suishen_disable_latin_rank","_suishen_disable_english_completion","segment.start==0","segment._end==#raw","a.type~=\"suishen_spelling\"",
                "not spec.lower","not literal","not protected","suishen_literal","^user")) rules.contains(gate) shouldBe true
        for (action in listOf("commit_text(","set_option(","io.open(","os.execute(")) rules.contains(action) shouldBe false
    }
    "known public initials require a strict exact lower case key" {
        val list=code.substringAfter("local shortInitials = {}").substringAfter("for code in (\"").substringBefore("\"):gmatch").split(" ")
        list.size shouldBe 689
        list.distinct().size shouldBe list.size
        list.all { Regex("[A-Z]{3,6}").matches(it) } shouldBe true
        val rules=code.substringAfter("local function knownInitials").substringBefore("local function showInitials")
        for (gate in listOf("env.layout~=\"full\"", "env.page~=7", "not key(ctx,seg,env)", "shortInitials[raw]",
                "_suishen_disable_latin_rank","_suishen_disable_english_completion","_suishen_disable_mixed_exact",
                "_suishen_disable_subject_initials")) rules.contains(gate) shouldBe true
    }
    "partial conversions protect complete and learned candidates" {
        val rules=code.substringAfter("local function showInitials").substringBefore("function M.tags_match")
        for (gate in listOf("v:get_genuine()", "v._end~=real._end", "v._end==#raw", "real.type:match(\"^user\")",
                "v.type~=\"phrase\"", "real.type~=v.type", "if partial then return 1 end", "v.type~=\"sentence\"", "page[7],page[8]=page[8],page[7]",
                "not frequent[raw]", "not pinyin_path(raw)", "math.min(#page+1,7)", "if #page==7 then flush() end"))
            rules.contains(gate) shouldBe true
        for (action in listOf("commit_text(","set_option(","io.open(","os.execute(")) rules.contains(action) shouldBe false
    }
    "Existing English correction keys keep their correction and raw fallback" {
        val rule = ReviewedLexicon.read(lua.resolve("suishen_word_heads.lua"))
        val names = rule.substringAfter("for k in ([=[\n").substringBefore("\n]=])").lines().toSet()
        val exceptions = rule.substringAfter("local spellingKey={").substringBefore("}").lines().map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val expected = lua.resolve("english_spelling.tsv").readLines().map { it.split('\t') }.filter { it[0] in names }.map { "[\"" + it[0] + "\"]=\"" + it[1] + "\"," }.toSet()
        exceptions shouldBe expected
        exceptions.size shouldBe 18
    }
    "Existing spellings are considered before provisional name generation" {
        val rule = ReviewedLexicon.read(lua.resolve("suishen_word_heads.lua"))
        val guard = rule.indexOf("if spellingKey[raw] and (spellingKey[raw]==raw or not ctx:get_option(\"_suishen_disable_english_correction\"))")
        (guard in 1 until rule.indexOf("local candidate=Candidate(\"suishen_empty_head\"")) shouldBe true
    }
    "Both platforms use a complete spelling for public title forms" {
        val rule = ReviewedLexicon.read(lua.resolve("suishen_word_heads.lua"))
        val names = rule.substringAfter("for k in ([=[\n").substringBefore("\n]=])").lines()
        names.toSet().size shouldBe 4489
        names.all { it.matches(Regex("[a-z]{5,25}")) } shouldBe true
        (rule.indexOf("if proper[raw] then return true end") > rule.indexOf("_suishen_private")) shouldBe true
    }
    "An invented case split cannot erase a branded variant or a learned result" {
        val rule = ReviewedLexicon.read(lua.resolve("suishen_word_heads.lua"))
        for (token in listOf("not variants[raw] and c.type==\"sentence\"", "proper[raw] and not protected and not seen and #held<7", "full(c,raw,c.text,\"sentence\")", "cand.text==spelling(raw)")) rule.contains(token) shouldBe true
    }
    "Exact nested public hits must cover the entire typed word" {
        val rule = ReviewedLexicon.read(lua.resolve("suishen_word_heads.lua"))
        rule.contains("full(c,raw,raw,\"table\") or full(c,raw,raw,\"suishen_more\")") shouldBe true
        rule.contains("g.start==0 and c._end==#raw and g._end==#raw") shouldBe true
    }
    "Do not offer provisional spelling for existing variants" {
        val rule = ReviewedLexicon.read(lua.resolve("suishen_word_heads.lua"))
        rule.substringAfter("local variants={").substringBefore("}").lines().count { it.contains("]=true,") } shouldBe 1449
        rule.contains("or variants[raw] or not knownHead(ctx,raw)") shouldBe true
    }
    "English generated abbreviation needs a full lower-case word" {
        val literal = code.substringAfter("local function abbreviation(").substringBefore("local function latin_emit")
        for (s in listOf("env.layout~=\"en\"", "env.page~=7", "_suishen_disable_latin_rank", "tail==\"ie\" or tail==\"eg\"", "^[a-z]+$", "key(ctx,seg,env)")) literal.contains(s) shouldBe true
        literal.contains("Candidate(") shouldBe false
    }
    "English literal keeps genuine dictionary and sentence objects" {
        val pair = code.substringAfter("local function preferWord(").substringBefore("local function latin_emit")
        for (s in listOf("plain(rows[1],\"sentence\",dotted)", "real.type==kind", "real.text==w", "real._end==#raw", "real.type:match(\"^user\")", "rows[1],rows[j]=v,rows[1]")) pair.contains(s) shouldBe true
    }
    "street first needs an exact mixed code and two genuine candidates" {
        val addr = lua.resolve("suishen_addresses.lua").readText()
        val body = addr.substringAfter("local function firstStreet(").substringBefore("local function firstFullStreet")
        for (cond in listOf("_suishen_street_first", "local label=street_mix.lookup(raw)", "b.text==label",
            "a.type~=\"sentence\"", "old.type~=a.type", "old.text~=a.text", "road.type~=b.type",
            "b.type~=\"suishen_lexicon\"", "learned(a)", "learned(b)", "list[1],list[j]=b,a")) {
            body.contains(cond) shouldBe true
        }
    }
    "street shortcuts never invent a city or override a verified different spelling" {
        val addr=lua.resolve("suishen_addresses.lua").readText()
        val body=addr.substringAfter("local function firstStreet(").substringBefore("local function firstFullStreet")
        for (part in listOf("math.min(#list,7)","env.limit~=7","#raw>32","not label or label==a.text","citySpelled(label,raw)",
            "loadLabels(raw,env,state)","if name~=label then return end","road.text~=label","road.start~=0",
            "b._end~=#raw","old._end~=#raw","road._end~=#raw")) body.contains(part) shouldBe true
        for (part in listOf("Candidate(","commit_text(","table.insert(","table.remove(","set_option(","ctx.input=")) body.contains(part) shouldBe false
        Regex("[一-鿿]").containsMatchIn(body) shouldBe false
    }
    "English prefixes are unique completions with one to three missing letters" {
        val lang=lua.resolve("suishen_english_supplement.lua").readText()
        val packed=lang.substringAfter("for raw,label in (\"").substringBefore("\"):gmatch")
        val items=packed.split(" ").map{it.substringBefore("=") to it.substringAfter("=")}
        items.size shouldBe 1504
        items.map{it.first}.toSet().size shouldBe 1504
        items.map{it.second}.toSet().size shouldBe 725
        for ((key,word) in items) {
            (key.length >= 4 && word.length-key.length in 1..3 && word.lowercase().startsWith(key)) shouldBe true
        }
        val keyed=items.toMap()
        for (k in listOf("sign","philip","apple","githuB","git")) keyed.containsKey(k) shouldBe false
        keyed["githu"] shouldBe "GitHub"
        keyed["airpo"] shouldBe "AirPods"
    }
    "A glossary prefix only appends and keeps the current head" {
        val lang=lua.resolve("suishen_english_supplement.lua").readText()
        val body=lang.substringAfter("local function activePrefix(").substringBefore("local function surfacePage(")
        for (part in listOf("_suishen_private","_suishen_disable_latin_rank","_suishen_disable_english_completion",
            "_suishen_disable_lexicon","ctx.caret_pos~=#raw","s.schema_id~=\"melt_eng\"","or exactTerms[raw]",
            "g.type:match(\"^user\")","count>0 and count<7","out(c)","seg.start==0","seg._end==#raw","g.text==label"))
            body.contains(part) shouldBe true
        for (part in listOf("table.insert(","table.remove(","set_option(","commit_text(","ctx.input="))
            body.contains(part) shouldBe false
    }
    "Technical phrases and names resolve identically on both layouts" {
        for ((stem,word) in mapOf("fileallocationtable" to "file allocation table", "distributedprocessing" to "distributed processing",
                "googleplaystore" to "Google Play Store", "deepseekapi" to "DeepSeek API")) {
            for (raw in listOf(stem,stem.dropLast(2))) {
                val shard=raw.fold(0) { h,c -> (h*131+c.code)%128 }
                val table=lua.resolve("suishen_parts_enrich_"+shard+".lua").readText()
                for (prefix in listOf("p","e"))
                    table.contains("|"+prefix+raw+"="+word+"|") shouldBe true
            }
        }
    }
    "The engineering dictionary retains its source attribution" {
        val credit=assets.resolve("licenses/terms398.txt").readText()
        for (part in listOf("NAER","Open Government Data License 1.0","15275","15218","15414","15418"))
            credit.contains(part) shouldBe true
        for (index in 0..127) {
            val chunk=lua.resolve("suishen_parts_enrich_"+index+".lua")
            chunk.readLines()[1].contains("terms398.txt") shouldBe true
        }
    }
    "An empty prefix menu preserves the literal spelling on Space" {
        val lang=lua.resolve("suishen_english_supplement.lua").readText()
        val blank=lang.substringAfter("elseif not blocked and count==0 then").substringBefore("elseif not blocked and count>0")
        val raw=blank.indexOf("out(surfaceCandidate(raw,raw,\"suishen_literal\"))")
        val word=blank.indexOf("out(surfaceCandidate(raw,label,\"suishen_completion\"))")
        (raw>=0 && word>raw) shouldBe true
        blank.contains("blocked=true") shouldBe true
    }
    "Only eligible English segments keep a blank prefix open" {
        val lang=lua.resolve("suishen_english_supplement.lua").readText()
        val gate=lang.substringAfter("local function activePrefix(").substringBefore("local function offerPrefix(")
        gate.contains("segment or ctx.composition:back()") shouldBe true
        gate.contains("s.schema_id~=\"melt_eng\"") shouldBe true
        lang.contains("or activePrefix(raw,ctx,env,segment) then") shouldBe true
        lang.contains("and not activePrefix(raw,ctx,env) then return appendOriginal(") shouldBe true
        lang.contains("if c.type~=\"suishen_form_seed\" then send(c) end") shouldBe true
    }
    "Place names need a complete spelling or an approved shortcut on an address keyboard" {
        code.contains("get_option(\"suishen_addresses\")") shouldBe true
        code.contains("return env.label or townLabel(raw,env)") shouldBe true
        val routes = hashSetOf<String>()
        val full = hashSetOf<String>()
        val fly = hashSetOf<String>()
        for (id in 0..63) {
            val chunk = lua.resolve("suishen_parts_settlement_"+id+".lua").readLines()
            chunk.first().contains("town407.txt") shouldBe true
            for (pair in chunk.last().removePrefix("return \"|").removeSuffix("|\"").split('|')) {
                val raw = pair.substringBefore('=')
                val word = pair.substringAfter('=')
                require(routes.add(raw) && raw.first() in "px" && raw.drop(1).fold(0) { h,c -> (h*131+c.code)%64 } == id)
                if (raw[0]=='x') fly.add(word) else full.add(word)
            }
        }
        routes.size shouldBe 105492
        full.size shouldBe 36964
        (full==fly) shouldBe true
    }
    "Place names retain a public license and cover both keyboards" {
        val credit=assets.resolve("licenses/town407.txt").readText()
        for (part in listOf("OpenStreetMap","ODbL 1.0","Geofabrik","opendatacommons.org"))
            credit.contains(part) shouldBe true
        for (raw in listOf("plijingmenjiedao","plijingmenjd","xlijkmfjpdc")) {
            val n=raw.drop(1).fold(0) { h,c -> (h*131+c.code)%64 }
            lua.resolve("suishen_parts_settlement_"+n+".lua").readText().contains("|"+raw+"=丽景门街道|") shouldBe true
        }
    }
    "Bare streets use one final initial on the pinyin layout" {
        for ((stem,word) in mapOf("meiyinl" to "梅隐里","zhuanyuanx" to "专员巷","jixingyix" to "吉星一巷")) {
            val index=stem.fold(0) { h,c -> (h*131+c.code)%128 }
            val table=lua.resolve("suishen_parts_enrich_"+index+".lua").readText()
            table.contains("|p"+stem+"="+word+"|") shouldBe true
            table.contains("|e"+stem+"="+word+"|") shouldBe false
        }
    }
    "Street shortcuts retain their data attribution" {
        val credit=assets.resolve("licenses/roads400.txt").readText()
        for (part in listOf("OpenStreetMap","ODbL 1.0","Geofabrik","opendatacommons.org"))
            credit.contains(part) shouldBe true
        for (index in 0..127) {
            val chunk=lua.resolve("suishen_parts_enrich_"+index+".lua")
            chunk.readLines()[2].contains("roads400.txt") shouldBe true
        }
    }
    "Brand slot starts off and requires both existing English settings" {
        val src=assets.parentFile.resolve("java/com/osfans/trime")
        val service=src.resolve("ime/core/TrimeInputMethodService.kt").readText()
        val prefs=src.resolve("unified/InputOptions.kt").readText()
        val screen=src.resolve("unified/UnifiedSettingsActivity.kt").readText()
        prefs.contains("getBoolean(\"brand_slot\", false)") shouldBe true
        prefs.contains("putBoolean(\"brand_slot\", enabled)") shouldBe true
        screen.contains("InputOptions.setBrandSlot(this, it)") shouldBe true
        screen.contains("Reserve a spot for brands and terms") shouldBe true
        service.contains("val brandSlot = prioritizeLatin && completion &&") shouldBe true
        service.contains("setRuntimeOption(\"suishen_brand_slot\", brandSlot)") shouldBe true
    }
    "Moving slot seven leaves the displaced candidate available" {
        val file=lua.resolve("suishen_english_supplement.lua").readText()
        val rule=file.substringAfter("local function offerPrefix(").substringBefore("local function surfacePage(")
        val start=rule.indexOf("count==7 and not blocked and reserve and safeSeventh(c,g,raw)")
        val label=rule.indexOf("out(surfaceCandidate(raw,label,\"suishen_completion\"))")
        val old=rule.indexOf("out(c)")
        (start>=0 && label>start && old>label) shouldBe true
        rule.contains("enabled and not contested[raw]") shouldBe true
        file.contains("brandPrefixes[raw] and ctx:get_option(\"suishen_brand_slot\")") shouldBe true
        rule.contains("commit_text(") shouldBe false
        rule.contains("set_option(") shouldBe false
    }
    "Opt in recognizes the entire brand with the correct case" {
        val file=lua.resolve("suishen_english_supplement.lua").readText()
        val rule=file.substringAfter("local function activePrefix(").substringBefore("local function offerPrefix(")
        rule.contains("brandForms[raw] and ctx:get_option(\"suishen_brand_slot\")") shouldBe true
        rule.contains("#label==#raw and brandForms[raw]~=label") shouldBe true
        rule.contains("ctx.caret_pos~=#raw") shouldBe true
    }
    "Spelling completion respects existing exact terms and prior prefixes" {
        val file=lua.resolve("suishen_english_supplement.lua").readText()
        file.contains("local key=label:lower()") shouldBe true
        file.contains("if not exactTerms[key] and not prefixWords[key] then brandForms[key]=label end") shouldBe true
    }
    "Bare street priority requires the full code and exact label in the shared shard" {
        val addr=lua.resolve("suishen_addresses.lua").readText()
        val block=addr.substringAfter("local function bareEligible(").substringBefore("local function emit(")
        for (part in listOf("bareTail[word:sub(-3)]","b:find(\"|p\"..raw..\"=\"..word..\"|\",1,true)",
            "word:gsub(","#raw<7","env.limit~=7","#list>7","item.type==\"suishen_lexicon\"",
            "item._end==#raw","real.text~=item.text","item.text==word","not learned(item)")) {
            block.contains(part) shouldBe true
        }
    }
    "Bare street priority only permutes non-first slots inside the current page" {
        val addr=lua.resolve("suishen_addresses.lua").readText()
        val block=addr.substringAfter("local function bareStreet(").substringBefore("local function emit(")
        for (part in listOf("i>1 and i<pos","list[pos]=list[k]","list[pos]=moved","pos<=2","streetEnd(item.text,raw)")) {
            block.contains(part) shouldBe true
        }
        for (part in listOf("list[1]","Candidate(","yield(","commit_text(","table.remove(","set_option(")) {
            block.contains(part) shouldBe false
        }
    }
    "an acronym embedded or at the end must match the typed letters" {
        val addr=lua.resolve("suishen_addresses.lua").readText()
        val route=addr.substringAfter("local function trailingToken(").substringBefore("local function firstFullStreet")
        for (part in listOf("raw:sub(-3)==suffix","raw:find(suffix,1,true)==#raw-2",
            "not embeddedToken(a.text,raw) and not trailingToken(a.text,raw)","a.type==\"suishen_inline_mixed\"")) {
            route.contains(part) shouldBe true
        }
    }
    "address promotion is bounded and protects native street homophones" {
        val addr=lua.resolve("suishen_addresses.lua").readText()
        for (gate in listOf("not learned(item)", "local reserve=env.limit==7 and not exact and streetEnd(item.text,raw)",
            "if hits >= 2 then limit=10", "if limit == 7 then", "state.labels[word]", "if #word < 9")) {
            addr.contains(gate) shouldBe true
        }
        code.contains("function M.street_labels(env,raw)") shouldBe true
    }
    "street and English routing keep small immutable shards" {
        code.contains("for i=1,#raw do h=(h*131+raw:byte(i))%128 end") shouldBe true
        val streets=lua.resolve("suishen_street_mix.lua").readText()
        streets.contains("local shard=p[1]+32*(math.floor(slot/256)%2)") shouldBe true
        chunks.maxOf { it.length() } shouldBe 254030L
    }
    "mobile English ordering is limited to two intact synthetic and routed candidates" {
        for (part in listOf("if slot == 2 and mobile_completion(env, raw, full, text, list[1], label) then",
            "env.layout ~= \"en\" or env.engine.schema.schema_id ~= \"melt_eng\"",
            "g.type ~= \"sentence\" or g.start ~= 0 or g._end ~= #raw or g.text ~= literal.text",
            "offered.type ~= \"suishen_lexicon\" or offered.text ~= text",
            "offered.start ~= 0 or offered._end ~= #raw")) {
            code.contains(part) shouldBe true
        }
    }
    "mobile completions leave existing spellings and word boundaries intact" {
        val mobile = code.substringAfter("local keep_literal = {").substringBefore("local function latin_emit")
        for (part in listOf("[\"crofter\"] = true", "[\"chillies\"] = true", "#raw > 30 or keep_literal[raw]",
            "if not tail or #tail <= rest then return false end", "return enrich(raw, \"en\") == text")) {
            mobile.contains(part) shouldBe true
        }
    }
})
