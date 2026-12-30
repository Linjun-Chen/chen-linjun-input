-- SPDX-License-Identifier: GPL-3.0-or-later
-- One optional continuation after the ordinary menu has settled. Never write to
-- a learning dictionary, and never replace a complete or personalised entry.
local M = {}
local dialogue = require("suishen_dialogue_heads")

local function lookup(ctx, env)
    local code = ctx.input
    if #code < 5 or #code > 8 or not code:match("^[bcdfghjklmnpqrstvwxyz]+$")
        or ctx.caret_pos ~= #code or ctx:get_option("ascii_mode")
        or ctx:get_option("traditionalization") or ctx:get_option("_suishen_private")
        or ctx:get_option("_suishen_disable_sentence_alternatives") then return end
    local seg = ctx.composition:back()
    if not seg or seg.start ~= 0 or seg._end ~= #code or not seg:has_tag("abc") then return end
    local stream = env.lookup:query(code, seg)
    if not stream then return nil, code end
    for item in stream:iter() do
        if item.start == 0 and item._end == #code and utf8.len(item.text) == #code then
            return ShadowCandidate(item, "suishen_frame_initials", item.text, "")
        end
    end
    return nil, code
end

local function partial(item, finish)
    if item.type ~= "phrase" or item.start ~= 0 or item._end >= finish then return false end
    local base = item:get_genuine()
    if not base or base.type ~= "phrase" or base.text ~= item.text or base._end ~= item._end then return false end
    local len = utf8.len(item.text)
    if not len or len < 1 or len > 4 then return false end
    for _, point in utf8.codes(item.text) do
        if point < 0x4e00 or point > 0x9fff then return false end
    end
    return true
end

function M.init(env)
    env.enabled = (env.engine.schema.config:get_int("menu/page_size") or 7) == 7
    env.lookup = Component.TableTranslator(env.engine, "suishen_frame_initials", "table_translator")
end

function M.fini(env)
    env.lookup:disconnect()
end

-- Only a verified whole-code suggestion can challenge a composed sentence.
-- The model is local and initialized only after a successful phrase lookup.
local function confidence(code)
    local index = require("suishen_dialogue_evidence")
    local bucket = index.levels[code:sub(1, 2)]
    if not bucket then return end
    local level = bucket:match("|" .. code:sub(3) .. "([123])|")
    if level then return tonumber(level), index.pairs end
end

-- Several ordinary Mandarin endings, day names and pronouns have the
-- same initials. Keep an ambiguous suggestion selectable, below the default.
local ambiguous_end = {
    ["吗"] = true, ["么"] = true, ["吧"] = true, ["呗"] = true,
    ["啦"] = true, ["了"] = true, ["哟"] = true, ["呀"] = true,
    ["怎样"] = true, ["咋样"] = true, ["在哪了"] = true, ["在哪里"] = true,
}

local function ambiguous(text)
    if ambiguous_end[text:sub(-3)] or ambiguous_end[text:sub(-6)]
        or ambiguous_end[text:sub(-9)] then return true end
    for _, stem in ipairs({ "周", "星期", "礼拜" }) do
        if text:find(stem .. "三", 1, true) or text:find(stem .. "四", 1, true) then return true end
    end
    return text:find("她", 1, true) or text:find("它", 1, true) or text:find("他", 1, true)
end

-- Retain an already plausible default. A weak match or a single spelling
-- difference is not enough to displace it. The caller checks plain Han text.
local function lead(first, extra, level, pairs)
    if not level or level < 2 or extra._end < 6 then return false end
    local same, gaps = 0, 0
    local a, b = first.text, extra.text
    if ambiguous(b) then return false end
    if a:sub(1, 3) ~= b:sub(1, 3) then return false end
    -- Both strings contain only U+4E00..U+9FFF (three UTF-8 bytes per glyph).
    for i = 1, #a, 3 do
        local char = a:sub(i, i + 2)
        if char == b:sub(i, i + 2) then same = same + 1 end
        if i < #a - 2 then
            local row = pairs[char]
            if not row or not row:find(a:sub(i + 3, i + 5), 1, true) then gaps = gaps + 1 end
        end
    end
    if gaps == 0 or same >= extra._end - 1 then return false end
    return same >= 2 and (level == 3 or gaps >= 2)
end

-- Compare before emitting. A personalised result, literal, translated entry
-- or deliberate word never loses its place to a proposed leading sentence.
local function repeated(input, extra, level, pairs, legacy)
    local step, stream = input:iter()
    local page, safe, preserve = {}, true, false
    -- A second spelling of the same phrase does not merit a second slot.
    -- Compare whole strings only. Never rewrite the original text or its commit.
    local alternate
    if extra.text:find("其它", 1, true) then
        alternate = extra.text:gsub("其它", "其他")
    elseif extra.text:find("其他", 1, true) then
        alternate = extra.text:gsub("其他", "其它")
    end
    for item in step, stream do
        page[#page + 1] = item
        local base = item:get_genuine()
        if not base or item.text == extra.text or item.text == alternate
            or item.text:find("[A-Za-z0-9]") or item.type:find("^user_")
            or base.type:find("^user_") then preserve = true end
        if not base or item.text == extra.text or item.text == alternate
            or item.start ~= 0 or base.start ~= 0
            or base.text ~= item.text or base.type ~= item.type or base._end ~= item._end then
            safe = false
        elseif item.type == "sentence" then
            if item._end ~= extra._end or utf8.len(item.text) ~= extra._end then safe = false end
            for _, point in utf8.codes(item.text) do
                if point < 0x4e00 or point > 0x9fff then safe = false end
            end
        elseif not partial(item, extra._end) then
            safe = false
        end
        if #page == 7 then break end
    end
    local position
    if #page == 7 and not preserve and partial(page[7], extra._end) then
        if safe and page[1].type == "sentence" then
            position = 2
            if lead(page[1], extra, level, pairs) then position = 1 end
        elseif not legacy then
            -- Same tail rule as the unranked frame table. Previous high
            -- priority items keep the stricter no-insert fallback.
            position = 7
        end
    end
    for slot, item in ipairs(page) do
        if slot == position then yield(extra) end
        yield(item)
    end
    for item in step, stream do
        if not position or item.text ~= extra.text then yield(item) end
    end
end

-- Try composition only when the registered phrase table has no full match.
-- Keep the original Candidate objects. Never synthesize a user entry or commit text.
local function ordinary(item, finish)
    if partial(item, finish) then return true end
    if item.type ~= "sentence" or item.start ~= 0 or item._end ~= finish
        or utf8.len(item.text) ~= finish then return false end
    local base = item:get_genuine()
    if not base or base.type ~= item.type or base.text ~= item.text
        or base.start ~= 0 or base._end ~= finish then return false end
    for _, cp in utf8.codes(item.text) do
        if cp < 0x4e00 or cp > 0x9fff then return false end
    end
    return true
end

local function select_slot(page, text, code, gap, cost)
    if gap < 200 or cost > 155 * (#code + 1) then return end
    if text:find("其他", 1, true) or text:find("其它", 1, true) then return end
    for _, c in ipairs(page) do
        if c.text == text then return end
    end
    -- A real word, a personal entry and a translated entry have already vetoed
    -- insertion. A coherent third sentence keeps its place above a new guess.
    local pairs = require("suishen_dialogue_evidence").pairs
    local function gaps(s)
        local count = 0
        for i = 1, #s - 3, 3 do
            local row = pairs[s:sub(i, i + 2)]
            if not row or not row:find(s:sub(i + 3, i + 5), 1, true) then count = count + 1 end
        end
        return count
    end
    if page[3].type == "sentence" and gaps(page[3].text) == 0 then return 7 end
    if gap >= 400 and cost <= 120 * (#code + 1) and gaps(page[1].text) >= 2
        and lead(page[1], {text = text, _end = #code}, 2, pairs) then return 1 end
    if page[2].type == "sentence" and gaps(page[2].text) == 0 then return 3 end
    return 2
end

local function compose(input, code)
    local step, stream = input:iter()
    local page, eligible = {}, true
    for c in step, stream do
        page[#page + 1] = c
        if #page == 8 then
            local native = c:get_genuine()
            if not native or c.type:find("^user_") or native.type:find("^user_") then eligible = false end
            break
        end
        if not ordinary(c, #code) or (#page == 1 and c.type ~= "sentence") then
            eligible = false
            break
        end
    end
    local slot, text
    if eligible and #page >= 7 and partial(page[7], #code) then
        local gap, cost
        text, gap, cost = require("suishen_compose").rank(code)
        if text then slot = select_slot(page, text, code, gap, cost) end
    end
    for i, c in ipairs(page) do
        if i == slot then
            local alt = Candidate("suishen_char_completion", 0, #code, text, "")
            alt.preedit = page[1].preedit
            yield(alt)
        end
        yield(c)
    end
    for c in step, stream do
        if not slot or c.text ~= text then yield(c) end
    end
end

local spelling = require("suishen_spelling")
function M.func(input, env)
    if env.enabled and spelling.accept(env.engine.context, env.engine.schema) then
        return spelling.run(input, env)
    end
    local extra, code_to_compose
    if env.enabled then extra, code_to_compose = lookup(env.engine.context, env) end
    if code_to_compose and not code_to_compose:match("[zcs]h") then
        compose(input, code_to_compose)
        return
    end
    if not extra then
        for item in input:iter() do yield(item) end
        return
    end

    local code = env.engine.context.input
    local level, pairs = confidence(code)
    local legacy = dialogue[code]
    if legacy or level then
        repeated(input, extra, level, pairs, legacy)
        return
    end

    -- Yield immediately so the upstream uniquifier still sees every item.
    local pos, inserted, preserve = 0, false, false
    for item in input:iter() do
        pos = pos + 1
        if pos <= 7 then
            local real = item:get_genuine()
            if item.text == extra.text or item.text:find("[A-Za-z0-9]") or not real
                or item.type:find("^user_") or real.type:find("^user_") then preserve = true end
            if pos == 7 and not preserve and partial(item, extra._end) then
                yield(extra)
                inserted = true
            end
        end
        -- A displaced prefix remains available immediately after the suggestion.
        if not inserted or item.text ~= extra.text then yield(item) end
    end
end

return M
