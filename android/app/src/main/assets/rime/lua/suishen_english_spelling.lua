-- SPDX-License-Identifier: GPL-3.0-or-later
local M = {}

-- The base dictionary supplies both the contraction and the Windows product name.
-- Prefer the everyday spelling while keeping both choices available.
local reviewed_contractions = { shes = "she's" }
local case_collisions = { windows = true }

-- These everyday forms are missing from the base English candidate list.
-- A translator can supply them even when the table returns no candidates.
local contraction_forms = {}
for _, word in ipairs({
    "I'm", "I've", "could've", "would've", "should've", "might've", "must've",
    "who'd", "who've", "who'll", "y'all",
}) do
    contraction_forms[word:lower()] = word
    contraction_forms[word:lower():gsub("'", "")] = word
end

local function contraction_for(input)
    local folded = input:lower()
    local word = contraction_forms[folded]
    if not word then return end
    if input == folded:upper() and input:find("'", 1, true) then
        return word:upper()
    end
    if input == folded:sub(1, 1):upper() .. folded:sub(2) then
        return word:sub(1, 1):upper() .. word:sub(2)
    end
    -- Leave unpunctuated acronyms and mixed-case names to the English table.
    if input == folded then return word end
end

function M.contractions(input, segment, env)
    local ctx = env.engine.context
    if segment.start ~= 0 or segment._end ~= #ctx.input or ctx.caret_pos ~= #ctx.input
        or not segment:has_tag("abc") or ctx:get_option("ascii_mode")
        or ctx:get_option("_suishen_disable_english_correction") then return end

    local word = contraction_for(input)
    if not word then return end
    local candidate = Candidate("suishen_spelling", 0, #input, word, "")
    candidate.preedit = input
    yield(candidate)
    if word ~= input then
        local literal = Candidate("suishen_literal", 0, #input, input, "")
        literal.preedit = input
        yield(literal)
    end
end

-- The three packaged TSV assets have sorted, unique lowercase keys. Keep
-- the bytes private to this engine and look up only the keys actually typed.
-- No input history, shared dictionaries, index files or cached misses.
local function bundled_value(data, first, key)
    if not key:match("^[a-z]+$") then return end
    local lo, hi = first, #data + 1
    while lo < hi do
        local mid = math.floor((lo + hi - 1) / 2)
        local start = (data:find("\n", mid, true) or #data) + 1
        -- The midpoint may lie in the last line of the current interval.
        if start >= hi then start = lo end
        local tab = data:find("\t", start, true)
        if not tab or tab >= hi then return end
        local word = data:sub(start, tab - 1)
        if word < key then
            lo = (data:find("\n", tab + 1, true) or #data) + 1
        elseif key < word then
            hi = start
        else
            local tail = (data:find("\n", tab + 1, true) or (#data + 1)) - 1
            if data:byte(tail) == 13 then tail = tail - 1 end
            if tail > tab then return data:sub(tab + 1, tail) end
            return
        end
    end
end

local function load_table(path)
    local file = io.open(rime_api.get_user_data_dir() .. "/lua/" .. path, "rb")
    if not file then return {} end
    local data = file:read("*a")
    file:close()
    if not data then return {} end
    local first = 1
    while data:byte(first) == 35 do
        first = (data:find("\n", first, true) or #data) + 1
    end
    return setmetatable({}, {
        __index = function(_, key) return bundled_value(data, first, key) end
    })
end

function M.init(env)
    env.spelling = load_table("english_spelling.tsv")
    env.prefixes = load_table("english_prefix.tsv")
    env.ambiguous_exact = load_table("english_ambiguous_exact.tsv")
end

local function learned(candidate)
    local kind = candidate:get_genuine().type
    return kind == "user_table" or kind == "user_phrase" or kind == "user_entry"
end

local function publish_correction(raw, correct, fallback)
    if correct ~= raw then yield(Candidate("suishen_spelling", 0, #raw, correct, "")) end
    if fallback ~= raw then yield(Candidate("suishen_literal", 0, #raw, raw, "")) end
end

local function publish_single_letter(input, raw)
    local first = true
    for candidate in input:iter() do
        if first and candidate.text ~= raw then
            yield(Candidate("suishen_literal", 0, 1, raw, ""))
        end
        if first or candidate.text ~= raw then yield(candidate) end
        first = false
    end
    if first then yield(Candidate("suishen_literal", 0, 1, raw, "")) end
end

local function publish_completions(raw, rows, priorities, preferred, keep_literal, familiar_completion)
    local emitted = {}
    local exact = case_collisions[raw:lower()] and raw:lower() or raw
    local function publish(candidate)
        if not candidate then return end
        local text = candidate.text
        local key = keep_literal and (text == raw or text == preferred) and text or candidate
        if not emitted[key] then
            emitted[key] = true
            yield(candidate)
        end
    end

    -- Keep the exact spelling and learned choices. Reorder existing Rime
    -- candidates so their selection still goes through the normal user dictionary.
    local known = {}
    for _, candidate in ipairs(rows) do
        local text = candidate.text
        local prior = known[text]
        if not prior or (keep_literal and text == preferred and prior.type == "suishen_spelling") then
            known[text] = candidate
        end
    end
    -- Several new complete words are also prefixes for familiar completions.
    -- Keep the learned choice first and let a verified completion precede an
    -- unlearned new spelling, which the exact-match pass below still publishes.
    local first = preferred or (known[raw] and familiar_completion)
    if first then
        for _, candidate in ipairs(rows) do
            if learned(candidate) then publish(candidate) end
        end
        publish(known[first])
        if keep_literal then publish(known[raw] or Candidate("suishen_literal", 0, #raw, raw, "")) end
    end
    for _, candidate in ipairs(rows) do
        if learned(candidate) or candidate.text:lower() == exact then publish(candidate) end
    end
    for word in priorities:gmatch("[a-z]+") do publish(known[word]) end
    for _, candidate in ipairs(rows) do publish(candidate) end
end

-- Preserve the explicit initial capital in ordinary English completions.
-- Retain the genuine entry for learning. Never recase learned words or brands.
local function emit_capital(candidate, raw, prefix, seen, keep)
    local text = candidate.text
    local label = text
    if not keep and candidate.start == 0 and candidate._end == #raw and not learned(candidate)
        and text:sub(1, #raw) == prefix and text:match("^[a-z]+$") then
        label = raw:sub(1, 1) .. text:sub(2)
    end
    if seen[label] then return end
    seen[label] = true
    if label == text then
        yield(candidate)
    else
        yield(ShadowCandidate(candidate, candidate.type, label, candidate.comment))
    end
end

-- Reuse the same public prefix priorities as lowercase input. Only move
-- genuine, full-span alphabetic continuations between other eligible slots.
-- Leave the first visible item, learned words, exact words and brands in place.
local function rank_capitals(rows, raw, prefix, priorities)
    local eligible, order, known = {}, {}, {}
    for i = 2, #rows do
        local candidate = rows[i]
        local text = candidate.text
        if candidate.start == 0 and candidate._end == #raw and not learned(candidate)
            and #text > #raw and text:match("^[a-zA-Z][a-z]+$")
            and text:sub(1, #raw):lower() == prefix then
            eligible[#eligible + 1] = i
            known[text:lower()] = known[text:lower()] or i
        end
    end
    local used = {}
    for word in priorities:gmatch("[a-z]+") do
        local i = known[word]
        if i and not used[i] then
            order[#order + 1] = rows[i]
            used[i] = true
        end
    end
    if #order == 0 then return end
    for _, i in ipairs(eligible) do
        if not used[i] then order[#order + 1] = rows[i] end
    end
    for j, i in ipairs(eligible) do rows[i] = order[j] end
end

local function publish_initial_capital(input, raw, env)
    local prefix = raw:lower()
    local seen = {}
    local priorities = env.prefixes[prefix]
    local rows = {}
    local function flush()
        rank_capitals(rows, raw, prefix, priorities)
        for _, candidate in ipairs(rows) do
            emit_capital(candidate, raw, prefix, seen, false)
        end
    end
    for candidate in input:iter() do
        if priorities then
            rows[#rows + 1] = candidate
            if #rows == 32 then
                flush()
                priorities = nil
            end
        else
            emit_capital(candidate, raw, prefix, seen, false)
        end
    end
    if priorities then flush() end
end

function M.func(input, env)
    local ctx = env.engine.context
    local raw = ctx.input
    local segment = ctx.composition:back()
    local standalone = segment and segment.start == 0 and segment._end == #raw
        and ctx.caret_pos == #raw and not ctx:get_option("ascii_mode")
    if standalone and raw:match("^[A-Za-z]$") then
        -- Keep the typed case for initials and variables. Prefix candidates stay selectable.
        publish_single_letter(input, raw)
        return
    end

    local correct, prefixes, preferred, keep_literal
    local correction_enabled = standalone and not ctx:get_option("_suishen_disable_english_correction")
    local alias = correction_enabled and contraction_for(raw)
    if standalone and (alias or raw:match("^[A-Za-z][a-z]+$") or raw == "WERE") then
        local lower = raw:lower()
        local spelling = env.spelling[lower]
        local contraction = alias or (correction_enabled and raw == lower and reviewed_contractions[raw])
        if contraction then
            preferred, keep_literal = contraction, true
        elseif spelling == lower then
            -- Protected spellings stay available even with corrections disabled.
            correct = raw
        elseif correction_enabled then
            correct = spelling
            if correct and raw:match("^[A-Z]") then
                correct = correct:sub(1, 1):upper() .. correct:sub(2)
            end
        end
        if not correct then
            -- The apostrophe-free alias for "we're" shares its code with "were".
            -- Put the existing exact candidate first while retaining learned choices and the alias.
            if case_collisions[lower] then preferred = raw end
            if lower == "were" or preferred then
                prefixes = ""
            elseif not ctx:get_option("_suishen_disable_english_completion") then
                prefixes = env.prefixes[raw]
            end
        end
    end

    if standalone and not correct and not prefixes and not preferred
        and raw:match("^[A-Z][a-z][a-z]+$")
        and not ctx:get_option("_suishen_disable_english_completion") then
        publish_initial_capital(input, raw, env)
        return
    end

    -- A protected spelling or a possible typo can also be a word prefix.
    -- Keep the correction, literal and exact labels. Only longer alternatives
    -- inherit the capital. For typos require an attested completion family.
    local protected = correct and (correct == raw or env.prefixes[raw:lower()])
        and raw:match("^[A-Z][a-z][a-z]+$")
        and not ctx:get_option("_suishen_disable_english_completion")
    local seen = protected and {}
    local prefix = protected and raw:lower()
    local candidates = {}
    local first = true
    for candidate in input:iter() do
        if correct then
            local known_literal = candidate.text:lower() == raw:lower()
                and (candidate:get_genuine().type ~= "sentence" or correct == raw)
            if first and not learned(candidate) and not known_literal then
                -- Rime can assemble an unknown spelling from short fragments.
                publish_correction(raw, correct, candidate.text)
            end
            correct = nil
        end
        if prefixes then
            candidates[#candidates + 1] = candidate
            if #candidates == 32 then
                publish_completions(raw, candidates, prefixes, preferred, keep_literal,
                                    env.ambiguous_exact[raw])
                prefixes = nil
            end
        elseif protected then
            -- If the first native item is longer, publish_correction has
            -- already emitted the typed literal. That is the visible first
            -- item. Learned labels are kept as-is by emit_capital.
            emit_capital(candidate, raw, prefix, seen, #candidate.text <= #raw)
        else
            yield(candidate)
        end
        first = false
    end
    if correct then publish_correction(raw, correct) end
    if prefixes then publish_completions(raw, candidates, prefixes, preferred, keep_literal,
                                    env.ambiguous_exact[raw]) end
end

return M
