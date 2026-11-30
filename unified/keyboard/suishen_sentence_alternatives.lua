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

local function han_length(text)
    local count = 0
    for _, point in utf8.codes(text) do
        if point < 0x4e00 or point > 0x9fff then return 0 end
        count = count + 1
    end
    return count
end

local function reviewed_forms(text, length)
    local exact, short = {}, {}
    for _, pair in ipairs(homophones) do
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

local function reviewed_choice(env, raw, segment, first, length, added)
    local exact, short = reviewed_forms(first.text, length)
    if not next(exact) then return end
    for text in pairs(added) do
        if reviewed_match(text, exact, short) then return end
    end
    local translation = env.homophones:query(raw, segment)
    if not translation then return end
    for candidate in translation:iter() do
        if candidate.type ~= "sentence" then break end
        if candidate.start == 0 and candidate._end == #raw and not added[candidate.text]
            and reviewed_match(candidate.text, exact, short) and han_length(candidate.text) == length then
            return candidate
        end
    end
end

function M.init(env)
    local language = env.engine.schema.config:get_string("grammar/language")
    if language and language ~= "" then
        env.alternatives = Component.ScriptTranslator(env.engine, "suishen_sentence_variants", "script_translator")
        env.homophones = Component.ScriptTranslator(env.engine, "suishen_homophone_variants", "script_translator")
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
    local can_extend = env.alternatives and segment and segment.start == 0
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
            if length >= 5 then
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
            if env.homophones and length >= 4 and length <= 12 and #raw <= 72
                and not ctx:get_option("traditionalization") and segment:has_tag("abc") then
                local alternative = reviewed_choice(env, raw, segment, cand, length, added)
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
