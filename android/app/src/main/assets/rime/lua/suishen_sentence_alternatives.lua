-- SPDX-License-Identifier: GPL-3.0-or-later
local M = {}

-- The pairs have identical full Pinyin. They are also usable inside longer sentences.
local homophones = {
    { "一面试", "一面世" },
    { "上一派", "上一排" },
    { "下一派", "下一排" },
    { "全家上", "全加上" },
    { "有加上", "又加上" },
    { "高两个", "搞两个" },
    { "敲击下", "敲几下" },
    { "没一批", "每一批" },
    { "没一根", "每一根" },
    { "喝茶过", "核查过" },
}

local indexing_pair = { { "下标索引", "下表索引" } }
local indexing_readings = { rime_ice = "xiabiaosuoyin", double_pinyin_flypy = "xxbnsoyb" }

local function han_length(text)
    local count = 0
    for _, point in utf8.codes(text) do
        if point < 0x4e00 or point > 0x9fff then return 0 end
        count = count + 1
    end
    return count
end

local function reviewed_forms(text, length, word_pairs)
    local exact, short = {}, {}
    for _, pair in ipairs(word_pairs) do
        for index, word in ipairs(pair) do
            local at, last = text:find(word, 1, true)
            while at do
                local changed = text:sub(1, at - 1) .. pair[3 - index]
                exact[changed .. text:sub(last + 1)] = true
                -- In a four-character phrase the last syllable can distinguish the meaning.
                if length == 4 and last < #text then short[changed] = true end
                at, last = text:find(word, at + #word, true)
            end
        end
    end
    return exact, short
end

local function reviewed_match(text, exact, short)
    return exact[text] or short[text:sub(1, -4)]
end

local function matching_sentence(translator, raw, segment, length, added, exact, short)
    if not next(exact) then return end
    for text in pairs(added) do
        if reviewed_match(text, exact, short) then return end
    end
    local translation = translator:query(raw, segment)
    if not translation then return end
    for candidate in translation:iter() do
        if candidate.type ~= "sentence" then break end
        if candidate.start == 0 and candidate._end == #raw and not added[candidate.text]
            and reviewed_match(candidate.text, exact, short) and han_length(candidate.text) == length then
            return candidate
        end
    end
end

local function offline_indexing_choice(env, raw, segment, candidate, length)
    if length < 5 or length > 24 or not raw:gsub("'", ""):find(env.indexing_code, 1, true) then return end
    local exact, short = reviewed_forms(candidate.text, length, indexing_pair)
    if not next(exact) then return end
    if not env.homophones then
        env.homophones = Component.ScriptTranslator(env.engine, "suishen_homophone_variants", "script_translator")
    end
    return matching_sentence(env.homophones, raw, segment, length, {}, exact, short)
end

function M.init(env)
    local schema = env.engine.schema
    local language = schema.config:get_string("grammar/language")
    if language and language ~= "" then
        env.alternatives = Component.ScriptTranslator(env.engine, "suishen_sentence_variants", "script_translator")
        env.homophones = Component.ScriptTranslator(env.engine, "suishen_homophone_variants", "script_translator")
    else
        env.indexing_code = indexing_readings[schema.schema_id]
    end
end

function M.fini(env)
    if env.alternatives then env.alternatives:disconnect() end
    if env.homophones then env.homophones:disconnect() end
end

function M.func(input, env)
    local ctx = env.engine.context
    local raw = ctx.input
    local segment = ctx.composition:back()
    local can_extend = (env.alternatives or env.indexing_code) and segment and segment.start == 0
        and segment._end == #raw and ctx.caret_pos == #raw
        and not ctx:get_option("ascii_mode") and not ctx:get_option("_suishen_private")
        and not ctx:get_option("_suishen_disable_sentence_alternatives")
        and raw:match("^[a-z][a-z']*$")
    local first = true
    local added
    for cand in input:iter() do
        if not added or not added[cand.text] then yield(cand) end
        -- Keep the normal first choice. Only extend a whole composed Han sentence.
        if first and can_extend and cand:get_genuine().type == "sentence"
            and cand.start == 0 and cand._end == #raw then
            local length = han_length(cand.text)
            added = {}
            if env.alternatives and length >= 5 then
                local translation = env.alternatives:query(raw, segment)
                if translation then
                    local examined, emitted = 0, 0
                    for alt in translation:iter() do
                        if alt.type == "sentence" and alt.start == 0 and alt._end == #raw
                            and alt.text ~= cand.text and not added[alt.text]
                            and han_length(alt.text) == length then
                            added[alt.text] = true
                            yield(alt)
                            emitted = emitted + 1
                        end
                        examined = examined + 1
                        if examined == 3 or emitted == 2 then break end
                    end
                end
            end
            if #raw <= 72 and not ctx:get_option("traditionalization") and segment:has_tag("abc") then
                local alternative
                if env.indexing_code then
                    alternative = offline_indexing_choice(env, raw, segment, cand, length)
                elseif env.homophones and length >= 4 and length <= 12 then
                    local exact, short = reviewed_forms(cand.text, length, homophones)
                    alternative = matching_sentence(env.homophones, raw, segment, length, added, exact, short)
                end
                if alternative then
                    added[alternative.text] = true
                    yield(alternative)
                end
            end
        end
        first = false
    end
end

return M
