-- SPDX-License-Identifier: GPL-3.0-or-later
-- Run AFTER all prefix/word decoders. Offer complete homophones in the
-- final two slots only when the existing page ends in unfinished words.
local M = {}

function M.init(env)
    local schema = env.engine.schema
    local lang = schema.config:get_string("grammar/language")
    env.active = schema.schema_id == "rime_ice" and lang and lang ~= ""
        and (schema.config:get_int("menu/page_size") or 7) == 7
end

function M.fini(env)
    if env.decoder then env.decoder:disconnect() end
end

local function eligible(seg, env)
    if not env.active or not seg or seg.start ~= 0 or not seg:has_tag("abc") then return end
    local ctx = env.engine.context
    local raw = ctx.input
    if #raw >= 10 and #raw <= 36 and seg._end == #raw and ctx.caret_pos == #raw
        and raw:match("^[a-z]+$") and not ctx:get_option("ascii_mode")
        and not ctx:get_option("_suishen_private") and not ctx:get_option("traditionalization")
        and not ctx:get_option("_suishen_disable_sentence_alternatives") then return raw end
end

function M.tags_match(seg, env)
    return eligible(seg, env) ~= nil
end

local function han(text)
    for _, cp in utf8.codes(text) do
        if cp < 0x4e00 or cp > 0x9fff then return false end
    end
    return text ~= ""
end

local function complete(item, raw)
    if item.type ~= "sentence" or item.start ~= 0 or item._end ~= #raw then return false end
    local base = item:get_genuine()
    return base.type == "sentence" and base.text == item.text and han(item.text)
end

local function may_move(item, raw)
    if item.type ~= "phrase" or item.start ~= 0 or item._end <= 0 or item._end >= #raw then return false end
    local base = item:get_genuine()
    return base.type == "phrase" and base.text == item.text
end

local function append(env, seg, raw, first, size, seen, count, promoted)
    if not env.decoder then
        env.decoder = Component.ScriptTranslator(env.engine, "suishen_exact_pinyin_sentence", "script_translator")
    end
    local stream = env.decoder and env.decoder:query(raw, seg)
    if not stream then return end
    local label = env.engine.context:get_option("_suishen_hide_origin") and "" or "\31sentence"
    local head = first:sub(1, utf8.offset(first, -1) - 1)
    local index, agrees = 0, false
    for item in stream:iter() do
        if item.type ~= "sentence" then break end
        index = index + 1
        local word = item.text
        if complete(item, raw) and utf8.len(word) == size and item.comment:gsub(" ", "") == raw then
            if index == 1 then agrees = word == first end
            if not seen[word] and (not agrees or size == 4 or word:sub(1, #head) == head) then
                -- Preserve the genuine underlying sentence, spelling and input span.
                seen[word] = true
                promoted[word] = true
                yield(ShadowCandidate(item, item.type, word, label))
                count = count - 1
            end
        end
        if count == 0 or index == (agrees and 3 or 4) then break end
    end
end

function M.func(input, env)
    local seg = env.engine.context.composition:back()
    local raw = eligible(seg, env)
    local step, stream = input:iter()
    local first = step(stream)
    if not first then return end
    yield(first)
    local size = raw and complete(first, raw) and utf8.len(first.text)
    if not size or size < 4 or size > 12 then
        for c in step, stream do yield(c) end
        return
    end
    local page, seen, keep = {}, {[first.text] = true}, 5
    local skip = false
    for i = 2, 7 do
        local item = step(stream)
        if not item then break end
        page[i] = item
        if item.type:match("^user_") or item:get_genuine().type:match("^user_")
            or not han(item.text) or seen[item.text] then skip = true end
        seen[item.text] = true
        if i <= 5 then
            yield(item)
        elseif not may_move(item, raw) then
            keep = i
        end
    end
    if skip or not page[7] or keep == 7 then
        for i = 6, 7 do if page[i] then yield(page[i]) end end
        for c in step, stream do yield(c) end
        return
    end
    for i = 6, keep do yield(page[i]) end
    -- Suppress only newly promoted text lower down. Keep the existing
    -- tail intact if the exact decoder has nothing to add.
    local promoted = {}
    append(env, seg, raw, first.text, size, seen, 7 - keep, promoted)
    for i = keep + 1, 7 do yield(page[i]) end
    for c in step, stream do
        if not promoted[c.text] then yield(c) end
    end
end

return M
