-- SPDX-License-Identifier: GPL-3.0-or-later
local M = {}
local catalog = require("suishen_catalog_index")
local FIRST_PAGE = 7
local MAX_CANDIDATES = 32

local function has_catalog_spelling(code, index, paired, max_width)
    if paired and #code % 2 ~= 0 then return false end
    for i = 1, #code - 2, paired and 2 or 1 do
        local lengths = index[code:sub(i, i + 2)]
        if lengths then
            for width, spellings in pairs(lengths) do
                if width <= max_width and i + width - 1 <= #code then
                    local key = "|" .. code:sub(i, i + width - 1) .. "|"
                    if spellings:find(key, 1, true) then return true end
                end
            end
        end
    end
    return false
end

local function has_new_catalog_word(text, comment, marked, originals)
    local syllables, starts = {}, {}
    for unit in comment:gmatch("[a-z]+") do syllables[#syllables + 1] = unit end
    for offset, cp in utf8.codes(text) do
        if not ((cp >= 0x3400 and cp <= 0x4dbf) or (cp >= 0x4e00 and cp <= 0x9fff)) then
            return false
        end
        starts[#starts + 1] = offset
    end
    local size = #starts
    if size < 2 or size > 24 or size ~= #syllables then return false end
    starts[size + 1] = #text + 1
    local min_size = marked and 2 or 3
    for first = 1, size - 1 do
        for last = first + min_size - 1, math.min(size, first + 9) do
            if marked or last - first + 1 < size then
                local word = text:sub(starts[first], starts[last + 1] - 1)
                local reading = catalog.words[word]
                if reading and reading == table.concat(syllables, " ", first, last) then
                    local present = false
                    for _, original in ipairs(originals) do
                        if original:find(word, 1, true) then
                            present = true
                            break
                        end
                    end
                    if not present then return true end
                end
            end
        end
    end
end

function M.init(env)
    env.paired = env.engine.schema.schema_id == "double_pinyin_flypy"
    if env.paired then
        env.mixed = { engine = env.engine }
        env.exact = require("suishen_mixed_exact")
        env.exact.init(env.mixed)
    end
    env.spellings = env.paired and catalog.xiaohe or catalog.full
    env.clause_spellings = env.paired and catalog.xiaohe_clause or catalog.full_clause
end

function M.fini(env)
    if env.mixed then env.exact.fini(env.mixed) end
    if env.translator then env.translator:disconnect() end
end

local function lookup(env)
    local ctx = env.engine.context
    local raw = ctx.input
    local segment = ctx.composition:back()
    if #raw < 4 or #raw > 72 or not raw:match("^[a-z][a-z']*[a-z]$")
        or not segment or segment.start ~= 0 or segment._end ~= #raw
        or not segment:has_tag("abc") or ctx.caret_pos ~= #raw
        or ctx:get_option("ascii_mode") or ctx:get_option("traditionalization")
        or ctx:get_option("_suishen_private") then return end
    local compact = raw:gsub("'", "")
    if not raw:find("'", 1, true) then
        -- An unmarked addition must contain a catalog word of at least three
        -- syllables and at least one other syllable. Check the input before
        -- creating the auxiliary translation.
        local step = env.paired and 2 or 1
        if not has_catalog_spelling(compact, env.clause_spellings, env.paired, #compact - step) then return end
        if not env.paired then return segment, raw, compact end
        -- Xiaohe aliases can satisfy the new check. Keep the original gate
        -- as well so derived spellings do not widen the auxiliary ranking.
    end
    if has_catalog_spelling(compact, env.spellings, env.paired, #compact) then
        return segment, raw, compact
    end
end

local function complete_spelling(candidate, compact, paired)
    if candidate.preedit:gsub("[' ]", "") ~= compact then return false end
    if not paired then return candidate.comment:gsub(" ", "") == compact end
    for unit in candidate.preedit:gmatch("[a-z]+") do
        if #unit ~= 2 then return false end
    end
    return #compact == 2 * utf8.len(candidate.text)
end

local function find_alternative(env, segment, raw, compact, seen, originals)
    if not env.translator then
        env.translator = Component.ScriptTranslator(env.engine, "suishen_catalog_assist", "script_translator")
    end
    if not env.translator then return end
    local translation = env.translator:query(raw, segment)
    if not translation then return end
    local marked = raw:find("'", 1, true)
    local considered = 0
    for candidate in translation:iter() do
        if candidate._end < #raw then break end
        considered = considered + 1
        if considered > MAX_CANDIDATES then break end
        if candidate.start == 0 and candidate._end == #raw and not seen[candidate.text]
            and (candidate.type == "phrase" or candidate.type == "sentence")
            and complete_spelling(candidate, compact, env.paired)
            and has_new_catalog_word(candidate.text, candidate.comment, marked, originals) then
            local origin = candidate.type == "sentence" and "sentence" or "dictionary"
            local comment = env.engine.context:get_option("_suishen_hide_origin") and "" or "\31" .. origin
            return ShadowCandidate(candidate, candidate.type, candidate.text, comment)
        end
    end
end

local function has_whole_catalog_word(compact, index)
    local lengths = index[compact:sub(1, 3)]
    local spellings = lengths and lengths[#compact]
    return spellings and spellings:find("|" .. compact .. "|", 1, true)
end

local function marked_word_slot(leading, suggestion, raw)
    local native = suggestion:get_genuine()
    if catalog.words[suggestion.text] ~= native.comment
        or native.preedit:gsub("'", " ") ~= raw:gsub("'", " ") then return end

    -- A whole word with explicitly typed syllable breaks can go before partial
    -- matches. Keep the first choice and the position of every full or learned match.
    local slot = #leading + 1
    while slot > 1 do
        local previous = leading[slot - 1]
        if previous.start ~= 0 or previous._end == #raw or previous.text:find("[A-Za-z0-9]")
            or previous:get_genuine().type:find("^user_") then break end
        slot = slot - 1
    end
    if slot <= #leading then return slot end
end

function M.func(input, env)
    local segment, raw, compact = lookup(env)
    if not segment then
        -- Reuse this streaming pass on Xiaohe. An extra Lua iterator after
        -- uniquifier can read one item ahead and surface duplicate emoji.
        if env.mixed and env.exact.tags_match(env.engine.context.composition:back(), env.mixed) then
            return env.exact.func(input, env.mixed)
        end
        for candidate in input:iter() do yield(candidate) end
        return
    end

    local next_candidate, stream = input:iter()
    local seen, full_candidates = {}, {}
    local leading = raw:match("[a-z]'[a-z]+'[a-z]")
        and has_whole_catalog_word(compact, env.spellings) and {}
    local mixed = false
    local function remember(candidate)
        seen[candidate.text] = true
        if candidate.start == 0 and candidate._end == #raw then
            full_candidates[#full_candidates + 1] = candidate.text
            if candidate.text:find("[A-Za-z]") then mixed = true end
        end
    end
    for rank = 1, FIRST_PAGE - 1 do
        local candidate = next_candidate(stream)
        if not candidate then break end
        remember(candidate)
        if rank == 1 then
            -- Return the first candidate immediately. If it already is a full
            -- catalog word, keep the original streaming order for this input.
            if candidate.start == 0 and candidate._end == #raw and catalog.words[candidate.text] then
                leading = nil
            end
            yield(candidate)
        elseif leading then
            leading[#leading + 1] = candidate
        else
            yield(candidate)
        end
    end

    local tail = next_candidate(stream)
    if tail then remember(tail) end
    local suggestion
    if not mixed then suggestion = find_alternative(env, segment, raw, compact, seen, full_candidates) end
    local protected = tail and (tail.text:find("[A-Za-z0-9]") or tail.type:find("^user_")
        or (tail.start == 0 and tail._end == #raw and tail.type ~= "sentence" and tail.type ~= "completion"))
    local slot = leading and suggestion and not protected and marked_word_slot(leading, suggestion, raw)
    if leading then
        if slot then table.insert(leading, slot, suggestion) end
        for _, candidate in ipairs(leading) do yield(candidate) end
    end
    if tail and protected then yield(tail) end
    if suggestion and not slot then yield(suggestion) end
    if tail and not protected then yield(tail) end
    for candidate in next_candidate, stream do
        if not suggestion or candidate.text ~= suggestion.text then yield(candidate) end
    end
end

return M
