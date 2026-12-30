-- SPDX-License-Identifier: GPL-3.0-or-later
-- Bring one complete public suggestion within reach without changing Space.
-- Reorder an existing item on page one, or accept a high-confidence on-device
-- suggestion in an unfinished slot. Never move a saved shortcut or complete word.
local M = {}

local function eligible(ctx, seg)
    local raw = ctx.input
    if #raw < 5 or #raw > 10 or not raw:match("^[bcdfghjklmnpqrstvwxyz]+$")
        or raw:sub(1, 2) == "pp" or raw:sub(1, 2) == "dm"
        or not seg or seg.start ~= 0 or seg._end ~= #raw or seg.selected_index > 0
        or ctx.caret_pos ~= #raw or not seg:has_tag("abc")
        or ctx:get_option("ascii_mode") or ctx:get_option("traditionalization")
        or ctx:get_option("_suishen_private") or ctx:get_option("_suishen_disable_lexicon")
        or ctx:get_option("_suishen_hide_replies") or ctx:get_option("_suishen_reply_at_end")
        or ctx:get_option("_suishen_no_chat_guess") or ctx:get_option("suishen_addresses")
        or ctx:get_option("_suishen_disable_sentence_alternatives") then return end
    return #raw
end

local function han(text)
    if #text == 0 then return false end
    for _, cp in utf8.codes(text) do
        if cp < 0x4e00 or cp > 0x9fff then return false end
    end
    return true
end

local function placement(page, length)
    local result, prefix
    for rank, item in ipairs(page) do
        if item.start ~= 0 or item._end <= 0 or item._end > length or not han(item.text) then return end
        if (item.type == "suishen_frame_initials" or item.type == "suishen_chat")
                and item._end == length and utf8.len(item.text) == length then
            if result or rank <= 3 then return end
            result = rank
        else
            local real = item:get_genuine()
            if not real or item.type ~= real.type or real.text ~= item.text
                or real.start ~= 0 or real._end ~= item._end then return end
            if item.type == "phrase" and item._end < length then
                if not result then prefix = true end
            elseif item.type ~= "sentence" or item._end ~= length then
                return
            end
        end
    end
    if prefix then return result end
end

-- An ordinal is valid on one page of one composition only. No input text is
-- put in the property or any notification. A property change does not rebuild the menu.
local hintName = "_suishen_initials_slot"

local function clear(ctx)
    local old = ctx:get_property(hintName)
    if old and old ~= "" then ctx:set_property(hintName, "") end
end

function M.send(ctx, index)
    local seg = ctx.composition:back()
    if not eligible(ctx, seg) or seg.selected_index ~= 0 then return end
    ctx:set_property(hintName, tostring(index))
end

function M.init(env)
    local ctx = env.engine.context
    env.clearHint = ctx.commit_notifier:connect(clear)
    env.resetHint = ctx.update_notifier:connect(clear)
    env.optionHint = ctx.option_update_notifier:connect(clear)
end

function M.fini(env)
    if env.clearHint then env.clearHint:disconnect() end
    if env.resetHint then env.resetHint:disconnect() end
    if env.optionHint then env.optionHint:disconnect() end
end

local function offer(page, ctx, index, n)
    if not index or index < 1 or index > 4 or #page ~= 7 or utf8.len(page[1].text) ~= n
        or page[1].type ~= "sentence" or page[1]._end ~= n then return end
    local slots = {}
    for i, c in ipairs(page) do
        if c.start ~= 0 or c._end < 1 or c._end > n or not han(c.text) then return end
        local real = c:get_genuine()
        if not real or real.type ~= c.type or real.text ~= c.text or real.start ~= 0
            or real._end ~= c._end or (c.comment or ""):find("\30more\30", 1, true) then return end
        if c.type == "phrase" and c._end < n then
            if i >= 3 then slots[#slots + 1] = i end
        elseif c.type ~= "sentence" or c._end ~= n or utf8.len(c.text) ~= n then
            return
        end
    end
    if slots[#slots] ~= 7 then return end
    local text = require("suishen_chat_predict").hint(ctx.input, index)
    if not text or utf8.len(text) ~= n or not han(text) then return end
    for _, c in ipairs(page) do if c.text == text then return end end
    local mark = ctx:get_option("_suishen_hide_origin") and "" or "\31sentence"
    local item = Candidate("suishen_chat", 0, n, text, mark)
    item.preedit = page[1].preedit
    -- Rotate only partials. The previous seventh entry remains available.
    page[8] = page[7]
    for i = #slots, 2, -1 do page[slots[i]] = page[slots[i-1]] end
    page[slots[1]] = item
    return text
end

function M.tags_match(seg, env)
    return eligible(env.engine.context, seg) ~= nil
end

function M.func(input, env)
    local ctx = env.engine.context
    local length = eligible(ctx, ctx.composition:back())
    if not length then
        for item in input:iter() do yield(item) end
        return
    end
    local step, stream = input:iter()
    local page = {}
    for i = 1, 7 do
        local item = step(stream)
        if not item then break end
        page[i] = item
        -- Preserve instant access to the first and second candidates.
        if i < 3 then yield(item) end
    end
    local index = tonumber(ctx:get_property(hintName))
    if index then clear(ctx) end
    local rank = placement(page, length)
    if rank then table.insert(page, 3, table.remove(page, rank)) end
    local added = offer(page, ctx, index, length)
    for i = 3, #page do yield(page[i]) end
    for item in step, stream do
        if not added or item.text ~= added then yield(item) end
    end
end
return M
