-- SPDX-License-Identifier: GPL-3.0-or-later
local M = {}
local heads = require("suishen_corpus_heads")

local function writable_slot(candidate, length)
    if not candidate or candidate.start ~= 0 or candidate._end >= length then return false end
    local count = utf8.len(candidate.text)
    if not count or count < 1 or count > 4 then return false end
    for _, point in utf8.codes(candidate.text) do
        if point < 0x4e00 or point > 0x9fff then return false end
    end
    return true
end

-- Preserve any deliberate word, completion or personalised candidate. Only
-- a generated sentence followed by more guesses or short prefixes qualifies.
local function head_slot(page, addition, code)
    if not heads[code] or #page ~= 7 or page[1].type ~= "sentence" then return end
    for _, item in ipairs(page) do
        local source = item:get_genuine()
        if not source or source.type ~= item.type or source.text ~= item.text
            or source.start ~= 0 or source._end ~= item._end or item.start ~= 0 then return end
        if item.type == "sentence" then
            if item._end ~= #code or utf8.len(item.text) ~= #code then return end
        elseif item.type ~= "phrase" or not writable_slot(item, #code) then
            return
        end
        for _, point in utf8.codes(item.text) do
            if point < 0x4e00 or point > 0x9fff then return end
        end
    end
    -- Keep the existing default if the two possible openings disagree.
    if utf8.codepoint(page[1].text) == utf8.codepoint(addition.text) then return 1 end
    return 2
end

local function phrase(env)
    local ctx = env.engine.context
    local code = ctx.input
    if #code < 5 or #code > 8 or not code:match("^[bcdfghjklmnpqrstvwxyz]+$")
        or ctx.caret_pos ~= #code or ctx:get_option("ascii_mode")
        or ctx:get_option("traditionalization") or ctx:get_option("_suishen_private")
        or ctx:get_option("_suishen_disable_sentence_alternatives") then
        return
    end
    local segment = ctx.composition:back()
    if not (segment and segment.start == 0 and segment._end == #code and segment:has_tag("abc")) then
        return
    end
    local translation = env.lookup:query(code, segment)
    if not translation then return end
    for candidate in translation:iter() do
        if candidate.start == 0 and candidate._end == #code and utf8.len(candidate.text) == #code then
            return ShadowCandidate(candidate, "suishen_corpus_initials", candidate.text, candidate.comment)
        end
    end
end

function M.init(env)
    env.lookup = Component.TableTranslator(env.engine, "suishen_corpus_initials", "table_translator")
    env.page_size = env.engine.schema.config:get_int("menu/page_size") or 7
end

function M.fini(env)
    env.lookup:disconnect()
end

-- Skip the coroutine for unrelated keys. Recheck the live composition in func.
function M.tags_match(_, env)
    local raw = env.engine.context.input
    return env.page_size == 7 and #raw >= 5 and #raw <= 8
        and raw:find("^[bcdfghjklmnpqrstvwxyz]+$") ~= nil
end

function M.func(input, env)
    local addition = env.page_size == 7 and phrase(env)
    if not addition then
        for candidate in input:iter() do yield(candidate) end
        return
    end

    local step, stream = input:iter()
    local first_page = {}
    local found = false
    for candidate in step, stream do
        first_page[#first_page + 1] = candidate
        found = found or candidate.text == addition.text
        if #first_page == 7 then break end
    end
    local first = first_page[1]
    if not first or found or first.text:find("[%z\1-\127]") then
        for _, candidate in ipairs(first_page) do yield(candidate) end
        for candidate in step, stream do yield(candidate) end
        return
    end

    local seventh = first_page[7]
    local replace_seventh = seventh and writable_slot(seventh, addition._end)
    -- Only reorder a suggestion that would already appear at position seven.
    local slot = replace_seventh and head_slot(first_page, addition, env.engine.context.input)
    if slot then
        for index, item in ipairs(first_page) do
            if index == slot then yield(addition) end
            yield(item)
        end
    else
        for index = 1, replace_seventh and 6 or #first_page do yield(first_page[index]) end
        yield(addition)
        if replace_seventh then yield(seventh) end
    end
    for candidate in step, stream do
        if candidate.text ~= addition.text then yield(candidate) end
    end
end

return M

