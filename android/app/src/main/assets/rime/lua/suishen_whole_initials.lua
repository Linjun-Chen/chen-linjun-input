-- SPDX-License-Identifier: GPL-3.0-or-later
-- Bring one complete public suggestion within reach without changing Space.
-- Reorder an existing item on page one, or accept a high-confidence on-device
-- suggestion in an unfinished slot. Never move a saved shortcut or complete word.
local M = {}

local function eligible(ctx, seg)
    local raw = ctx.input
    if #raw < 5 or #raw > 12 or not raw:match("^[bcdfghjklmnpqrstvwxyz]+$")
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
    if not index or index < 1 or index > 4 or #page ~= 7
        or page[1].type ~= "sentence" or page[1]._end ~= n then return end
    -- A native sentence may read sh, ch or zh as one initial. Leave every
    -- complete reading in place. The proposed alternative still needs one Han
    -- character for every letter and a separate high-confidence decision.
    local joined = 0
    if n > 10 then
        local _, count = ctx.input:gsub("[scz]h", "")
        joined = count
    end
    local slots = {}
    for i, c in ipairs(page) do
        if c.start ~= 0 or c._end < 1 or c._end > n or not han(c.text) then return end
        local real = c:get_genuine()
        if not real or real.type ~= c.type or real.text ~= c.text or real.start ~= 0
            or real._end ~= c._end or (c.comment or ""):find("\30more\30", 1, true) then return end
        if c.type == "phrase" and c._end < n then
            if i >= 3 then slots[#slots + 1] = i end
        elseif c.type ~= "sentence" or c._end ~= n then
            return
        else
            local length = utf8.len(c.text)
            if not length or length < n - joined or length > n then return end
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

-- Only when a long string of initials has no high-confidence whole reading.
-- Extra initials may help disambiguate a short opening. They MUST remain
-- editable after selection, so the span uses the character count of the text.
local function opening(ctx, n)
    local raw = ctx.input
    if raw:find("[ln]v") or ctx:get_option("_suishen_writing_initials") then return end
    local words = require("suishen_frequent_starts")
    for size = math.min(5, n-1), 2, -1 do
        local text = words[raw:sub(1,size)]
        if text then
            local count = utf8.len(text)
            -- Do not cut through an initial with two possible readings.
            if count and count >= 2 and count <= size and han(text)
                and not raw:sub(1,count+1):find("[csz]h") then return text end
            return
        end
    end
end

local function insertOpening(page, ctx, text, n)
    if not text or #page ~= 7 or page[1].type ~= "sentence" then return end
    -- Keep the top three intact and shift only native, unmodified partials.
    -- A seventh entry with the same first character may already contain
    -- a more useful continuation. Leave that page alone.
    if page[7].text:sub(1,3) == text:sub(1,3) then return end
    for i, c in ipairs(page) do
        if c.start ~= 0 or c._end < 1 or c._end > n or c.text == text or not han(c.text)
            or (c.comment or ""):find("\30more\30", 1, true) then return end
        local real = c:get_genuine()
        if not real or real.text ~= c.text or real.type ~= c.type
            or real.start ~= 0 or real._end ~= c._end then return end
        if c.type == "sentence" then
            if i > 3 or c._end ~= n or utf8.len(c.text) ~= n then return end
        elseif c.type ~= "phrase" or c._end >= n then
            return
        end
    end
    local count = utf8.len(text)
    -- Use the keyboard's language-aware partial indicator. It is a comment only.
    local item = Candidate("suishen_opening", 0, count, text, "\30more\30")
    item.preedit = ctx.input:sub(1, count)
    table.insert(page, 4, item)
    return count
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
    local page, head = {}, nil
    for i = 1, 7 do
        -- Rime may fetch the first two candidates before the scorer has
        -- supplied an ordinal. Check only when the first flexible slot is read.
        if i == 3 and length > 10 and not tonumber(ctx:get_property(hintName)) then
            head = opening(ctx, length)
            if not head then
                for item in step, stream do yield(item) end
                return
            end
        end
        local item = step(stream)
        if not item then break end
        page[i] = item
        -- Preserve instant access to the first and second candidates.
        if i < 3 then yield(item) end
    end
    local index = tonumber(ctx:get_property(hintName))
    if index then clear(ctx) end
    local rank = length <= 10 and placement(page, length)
    if rank then table.insert(page, 3, table.remove(page, rank)) end
    local added = offer(page, ctx, index, length)
    local consumed
    if not index and not rank and #page == 7 and page[1].type == "sentence"
        and length == eligible(ctx, ctx.composition:back()) then
        head = head or opening(ctx, length)
        consumed = insertOpening(page, ctx, head, length)
    end
    for i = 3, #page do yield(page[i]) end
    for item in step, stream do
        local duplicate = consumed and item.text == head and item._end == consumed
            and item.type == "phrase" and item.start == 0 and (item.comment or "") == ""
        if duplicate then
            local base = item:get_genuine()
            duplicate = base and base.type == "phrase" and base.text == head
                and base.start == 0 and base._end == consumed
        end
        if not duplicate and (not added or item.text ~= added) then yield(item) end
    end
end
return M
