-- SPDX-License-Identifier: GPL-3.0-or-later
-- Tap-only sentences for a fully spelled third-person pronoun. Keep all
-- native objects in order. Never infer the speaker's intended referent.
local M = {}
local pronouns = {"他", "她", "它"}

local function eligible(seg, env, practice)
    if not seg or seg.start ~= 0 or not seg:has_tag("abc") then return end
    local ctx = env.engine.context
    local raw = ctx.input
    if #raw < 6 or #raw > 54 or not raw:find("ta", 1, true) or not raw:match("^[a-z]+$")
        or seg._end ~= #raw or ctx.caret_pos ~= #raw then return end
    local schema = env.engine.schema
    local fly = schema.schema_id == "double_pinyin_flypy"
    if not fly and schema.schema_id ~= "rime_ice" then return end
    if fly and (#raw % 2 ~= 0 or #raw > 32) then return end
    local size = schema.config:get_int("menu/page_size") or 7
    if (size ~= 5 and size ~= 7 and size ~= 9)
        or ctx:get_option("ascii_mode") or (ctx:get_option("_suishen_private") and not practice)
        or ctx:get_option("traditionalization") or ctx:get_option("_suishen_disable_lexicon")
        or ctx:get_option("_suishen_disable_sentence_alternatives") then return end
    return raw, fly, size
end

function M.tags_match(seg, env)
    return eligible(seg, env) ~= nil
end

local function is_pronoun(c)
    return c == "他" or c == "她" or c == "它"
end

-- Do not split words such as 其他, 吉他, 利他, 他乡 or 他人.
local function compound(before, after)
    return (before and ("其吉排利无维犹非"):find(before, 1, true))
        or (after and ("人乡国处方日年山者物律杀校省地"):find(after, 1, true))
end

local function variants(first, raw, fly)
    if first.type ~= "sentence" or first.start ~= 0 or first._end ~= #raw then return end
    local base = first:get_genuine()
    if not base or base.type ~= "sentence" or base.text ~= first.text
        or base.start ~= 0 or base._end ~= #raw then return end
    local text, spelling = base.text, base.preedit
    local n = utf8.len(text)
    if not n or n < 3 or n > 16 or #raw < n*2 or (fly and #raw ~= n*2)
        or not spelling or not spelling:match("^[a-z]+[a-z ]*[a-z]$") then return end
    if not fly and spelling:gsub(" ", "") ~= raw then return end
    local chars, units = {}, {}
    for _, cp in utf8.codes(text) do
        if cp < 0x4e00 or cp > 0x9fff then return end
        chars[#chars+1] = utf8.char(cp)
    end
    for unit in spelling:gmatch("[a-z]+") do
        if #unit < 2 or #unit > 6 or (not fly and (unit == "zh" or unit == "ch" or unit == "sh")) then return end
        units[#units+1] = unit
    end
    if #units ~= n then return end
    local source, times
    for j, c in ipairs(chars) do
        if is_pronoun(c) then
            if units[j] ~= "ta" or (fly and raw:sub(j*2-1,j*2) ~= "ta")
                or compound(chars[j-1], chars[j+1]) or (source and source ~= c) then return end
            source, times = c, (times or 0)+1
        end
    end
    if not source or times > 2 then return end
    -- Only offer alternatives for the same reading, with explicit user selection.
    local choices = {}
    for _, other in ipairs(pronouns) do
        if other ~= source then choices[#choices+1] = text:gsub(source,other) end
    end
    return choices
end

local function prefix(cand, raw)
    if cand.type ~= "phrase" or cand.start ~= 0 or cand._end <= 0 or cand._end >= #raw then return false end
    local base = cand:get_genuine()
    return base and base.type == "phrase" and base.text == cand.text and base.start == 0
        and base._end == cand._end
end

local function offer(input, env, practice, emit)
    local ctx = env.engine.context
    local raw, fly, size = eligible(ctx.composition:back(), env, practice)
    local next_item, stream = input:iter()
    local first = next_item(stream)
    if not first then return end
    emit(first)
    local choices = raw and variants(first, raw, fly)
    if not choices then
        for item in next_item, stream do emit(item) end
        return
    end
    -- Keep the first three and every complete, learned, mixed or custom
    -- entry at its original rank. Only shift trailing ordinary prefixes.
    local page, seen, keep = {first}, {[first.text] = true}, 3
    for index = 2, size do
        local item = next_item(stream)
        if not item then break end
        page[index] = item
        seen[item.text] = true
        if index > keep and not prefix(item,raw) then keep = index end
    end
    for i=2,math.min(keep,#page) do emit(page[i]) end
    local slots, added = size - keep, {}
    local comment = (practice or ctx:get_option("_suishen_hide_origin")) and "\31reading-hidden" or "\31reading"
    for _, word in ipairs(choices) do
        if slots > 0 and not seen[word] then
            local item = Candidate("suishen_equal_reading",0,#raw,word,comment)
            item.preedit = first.preedit
            emit(item)
            added[word], slots = true, slots - 1
        end
    end
    for i=keep+1,#page do emit(page[i]) end
    for item in next_item, stream do
        if not added[item.text] or item._end ~= #raw or item.type:match("^user_") then emit(item) end
    end
end

function M.func(input, env)
    offer(input, env, false, yield)
end

-- Only the privacy filter calls this with its literal-only output callback.
function M.practice(input, env, literal)
    offer(input, env, true, literal)
end

return M
