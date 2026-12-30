-- SPDX-License-Identifier: GPL-3.0-or-later
-- One optional suggestion. Never train from a preview or displace a full word.
local M = {}

function M.init(env)
    env.page = env.engine.schema.config:get_int("menu/page_size") or 7
end

local function enabled(seg, env)
    if env.page ~= 7 or env.engine.schema.schema_id ~= "rime_ice" then return false end
    local c = env.engine.context
    local raw = c.input
    local n = #raw
    if n < 4 or n > 14 or c.caret_pos ~= n or not seg or seg.start ~= 0 or seg._end ~= n
        or not seg:has_tag("abc") or not raw:match("^[a-z]+[bcdfghjklmnpqrstvwxyz][bcdfghjklmnpqrstvwxyz]$") then return false end
    return not (c:get_option("_suishen_private") or c:get_option("ascii_mode")
        or c:get_option("traditionalization") or c:get_option("suishen_addresses")
        or c:get_option("_suishen_street_first") or c:get_option("_suishen_disable_lexicon")
        or c:get_option("_suishen_disable_sentence_alternatives")
        or c:get_option("_suishen_hide_whole_terms") or c:get_option("_suishen_disable_subject_initials"))
end

function M.tags_match(seg, env)
    return enabled(seg, env)
end

local function lookup(raw)
    local chunk = require("suishen_pair_data")[raw:sub(1, 2)]
    if not chunk then return end
    local i = chunk:find("|" .. raw:sub(3), 1, true)
    if not i then return end
    -- A longer key can share the same prefix. Entries sort shorter keys first.
    local start = i + #raw - 1
    local split = tonumber(chunk:sub(start, start))
    if not split then return end
    return chunk:sub(start + 1, start + 12), split
end

local function partial(c, n)
    if c.start ~= 0 or c._end <= 0 or c._end >= n or c.type ~= "phrase" then return false end
    local real = c:get_genuine()
    if not real or real.type ~= "phrase" or real.start ~= 0 or real._end ~= c._end or real.text ~= c.text then return false end
    local len = utf8.len(c.text)
    if not len or len < 1 or len > 3 then return false end
    for _, code in utf8.codes(c.text) do
        if code < 0x4e00 or code > 0x9fff then return false end
    end
    return true
end

function M.func(input, env)
    local ctx = env.engine.context
    if not enabled(ctx.composition:back(), env) then
        for c in input:iter() do yield(c) end
        return
    end
    local raw = ctx.input
    local n = #raw
    local word, split = lookup(raw)
    if not word then
        for c in input:iter() do yield(c) end
        return
    end
    local pos, inserted, anchored = 0, false, false
    local head = word:sub(1, 6)
    for c in input:iter() do
        pos = pos + 1
        if pos <= 7 and word then
            local real = c:get_genuine()
            local kind = real and real.type or c.type
            if c.text == word or kind == "user_phrase" or kind == "user_table" or kind == "user_entry"
                or c.type == "user_table" or c.start ~= 0 or c.text:find("[A-Za-z0-9]") then
                word = nil
            elseif c.text:sub(1, 6) == head then
                anchored = true
            end
            if pos == 7 and word and (n == 4 or anchored) and partial(c, n) then
                local comment = ctx:get_option("_suishen_hide_origin") and "" or "\31sentence"
                local extra = Candidate("suishen_compound", 0, n, word, comment)
                extra.preedit = raw:sub(1, split) .. " " .. raw:sub(split + 1, n - 2)
                    .. " " .. raw:sub(n - 1, n - 1) .. " " .. raw:sub(n)
                yield(extra)
                inserted = true
            end
        end
        if not inserted or c.text ~= word or c.start ~= 0 or c._end ~= n then yield(c) end
    end
end
return M
