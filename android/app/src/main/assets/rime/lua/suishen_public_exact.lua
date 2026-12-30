-- SPDX-License-Identifier: GPL-3.0-or-later
-- Exact, fully typed dictionary matches. Keep learned and mixed candidates in place.
local M = {}
local words = require("suishen_public_exact_index")
local scope = "suishen_public_exact"

function M.init(env)
    env.paired = env.engine.schema.schema_id == "double_pinyin_flypy"
    env.spellings = env.paired and words.xiaohe or words.full
    env.existing = env.paired and words.xiaohe_existing or words.full_existing
    env.page_size = env.engine.schema.config:get_int("menu/page_size") or 7
end

function M.fini(env)
    if env.lookup then env.lookup:disconnect() end
end

-- A prefix bucket is a single string with explicit record boundaries. No
-- per-entry Lua objects are needed while the user types unrelated prefixes.
local function includes(spellings, key)
    local group = spellings[key:sub(1, 2)]
    return group and group:find("|" .. key .. "|", 1, true) ~= nil
end

local function reading_for(text)
    -- Registered terms contain only three-byte Han characters.
    local list = words.readings[text:sub(1, 3)]
    if not list or text:find("[|=]") then return end
    local _, pos = list:find("|" .. text .. "=", 1, true)
    if not pos then return end
    local unique = list:byte(pos + 1) == 43 -- '+' means both layouts passed the collision checks
    local first = pos + (unique and 2 or 1)
    return list:sub(first, list:find("|", first, true) - 1), unique
end

local function exact_input(ctx, segment, spellings)
    local raw = ctx.input
    if #raw < 4 or #raw > 72 or not segment or segment.start ~= 0
        or segment._end ~= #raw or ctx.caret_pos ~= #raw or not segment:has_tag("abc") then return end
    local key = raw
    if raw:find("'", 1, true) then
        if raw:sub(1, 1) == "'" or raw:sub(-1) == "'" or raw:find("''", 1, true) then return end
        key = raw:gsub("'", "")
    end
    if not includes(spellings, key) or key:find("[^a-z]") then return end
    if ctx:get_option("ascii_mode") or ctx:get_option("traditionalization")
        or ctx:get_option("_suishen_private") then return end
    return raw, key
end

function M.tags_match(segment, env)
    return exact_input(env.engine.context, segment, env.spellings) ~= nil
end

local function exact_words(env, segment, raw, key)
    if not env.lookup then
        env.lookup = Component.ScriptTranslator(env.engine, scope, "script_translator")
    end
    if not env.lookup then return end
    local matches = env.lookup:query(raw, segment)
    if not matches then return end
    local checked, found, seen = 0, {}, {}
    local unique = false
    for item in matches:iter() do
        if item._end < #raw or checked >= 64 then break end
        checked = checked + 1
        local reading, unambiguous = reading_for(item.text)
        if reading and not seen[item.text] and item.type == "phrase" and item.start == 0
            and item._end == #raw and reading == item.comment
            and item.preedit:gsub("[' ]", "") == key
            and (not env.paired or #key == 2 * utf8.len(item.text)) then
            local comment = env.engine.context:get_option("_suishen_hide_origin") and "" or "\31dictionary"
            found[#found + 1] = ShadowCandidate(item, item.type, item.text, comment)
            seen[item.text] = true
            unique = #found == 1 and unambiguous
        end
    end
    if #found > 0 then return found, unique end
end

local function can_move(tail, raw, unique, protected, complete, existing, length, page_size)
    if page_size < 2 or not tail or tail.start ~= 0 or tail._end <= 0 or tail._end >= #raw
        or tail.text:find("[A-Za-z0-9]") or tail.type:find("^user_") then return false end
    local kind = tail:get_genuine().type
    if kind:find("^user_") then return false end
    if not protected and complete < 2 then return true end
    -- Never demote a complete answer. A homophone, composed sentence or mixed
    -- answer earlier on the page is safe because its position is unchanged.
    return unique and not existing and kind == "phrase" and utf8.len(tail.text) < length
end

function M.func(input, env)
    local ctx = env.engine.context
    local segment = ctx.composition:back()
    local raw, key = exact_input(ctx, segment, env.spellings)
    local additions, unique
    if raw then additions, unique = exact_words(env, segment, raw, key) end
    if not additions then
        for item in input:iter() do yield(item) end
        return
    end

    local step, stream = input:iter()
    local page, shown = {}, {}
    local word_length = utf8.len(additions[1].text)
    local existing = includes(env.existing, key)
    local complete, protected = 0, existing
    for rank = 1, env.page_size do
        local item = step(stream)
        if not item then break end
        page[rank] = item
        shown[item.text] = true
        if item.text:find("[A-Za-z0-9]") then
            protected = true
        elseif item.start == 0 and item._end == #raw and utf8.len(item.text) == word_length then
            complete = complete + 1
            local kind = item:get_genuine().type
            protected = protected or kind == "phrase" or kind == "user_phrase"
        end
    end
    local last = page[env.page_size]
    local preferred = additions[1]
    local move = not shown[preferred.text] and
        can_move(last, raw, unique, protected, complete, existing, word_length, env.page_size)
    -- Reserve the first six positions. In Flypy, a single native public match
    -- can replace a short incomplete tail even after multiple composed homophones.
    -- Leave mixed, personal, partial-code, symbol and ambiguous public matches alone.
    if not move and env.paired and not protected and not existing and not shown[preferred.text]
        and #additions==1 and word_length>=4 and #raw==2*word_length and raw==key
        and env.page_size==7 and complete>=2 and last and last.start==0
        and last.type=="phrase" and last:get_genuine().type=="phrase"
        and last.text==last:get_genuine().text and last.text:match("^[^%w%p%s]+$")
        and last._end>=2 and last._end<=4 and last._end==2*utf8.len(last.text) then
        local safe=true
        for _,candidate in ipairs(page) do
            if candidate.type:find("^user_") or candidate:get_genuine().type:find("^user_") then
                safe=false break
            end
        end
        if safe then
            for _,cp in utf8.codes(last.text) do
                if cp<0x4e00 or cp>0x9fff then safe=false break end
            end
        end
        move=safe
    end
    -- A fully typed public term is better than a second speculative sentence.
    -- Do not displace a learned, mixed or native complete word. This path only
    -- applies to one exact, verified reading and an otherwise all-Han page.
    local offer_exact = false
    if not protected and not existing and not env.paired and #additions == 1
        and word_length >= 4 and #key >= 2 * word_length and raw == key
        and not shown[preferred.text] and page[1] and env.page_size == 7
        and page[1].start == 0 and page[1]._end == #raw
        and page[1]:get_genuine().type == "sentence" and utf8.len(page[1].text) == word_length then
        offer_exact = true
        for _, item in ipairs(page) do
            local kind = item:get_genuine().type
            if (kind ~= "sentence" and kind ~= "phrase") or item.type:match("^user_")
                or item.start ~= 0 or (item._end == #raw and kind ~= "sentence")
                or item.text:find("[%w%p%s]") then
                offer_exact = false
                break
            end
        end
    end
    if offer_exact then
        yield(page[1])
        yield(preferred)
        for i = 2, #page do yield(page[i]) end
        for item in step, stream do
            if item.text ~= preferred.text then yield(item) end
        end
        return
    end
    for rank, item in ipairs(page) do
        if not move or rank ~= env.page_size then yield(item) end
    end
    local inserted = {}
    if move then
        yield(preferred)
        inserted[preferred.text] = true
        yield(last)
    end
    for _, item in ipairs(additions) do
        if not shown[item.text] and not inserted[item.text] then
            yield(item)
            inserted[item.text] = true
        end
    end
    for item in step, stream do
        if not inserted[item.text] then yield(item) end
    end
end

return M
