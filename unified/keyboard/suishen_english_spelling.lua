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

local function load_table(path)
    local rows = {}
    local file = io.open(rime_api.get_user_data_dir() .. "/lua/" .. path, "rb")
    if not file then return rows end
    for line in file:lines() do
        local key, line_words = line:match("^([a-z]+)\t(.+)$")
        if key then rows[key] = line_words end
    end
    file:close()
    return rows
end

function M.init(env)
    env.spelling = load_table("english_spelling.tsv")
    env.prefixes = load_table("english_prefix.tsv")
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

local function publish_completions(raw, rows, priorities, preferred, keep_literal)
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
    if preferred then
        for _, candidate in ipairs(rows) do
            if learned(candidate) then publish(candidate) end
        end
        publish(known[preferred])
        if keep_literal then publish(known[raw] or Candidate("suishen_literal", 0, #raw, raw, "")) end
    end
    for _, candidate in ipairs(rows) do
        if learned(candidate) or candidate.text:lower() == exact then publish(candidate) end
    end
    for word in priorities:gmatch("[a-z]+") do publish(known[word]) end
    for _, candidate in ipairs(rows) do publish(candidate) end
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
                publish_completions(raw, candidates, prefixes, preferred, keep_literal)
                prefixes = nil
            end
        else
            yield(candidate)
        end
        first = false
    end
    if correct then publish_correction(raw, correct) end
    if prefixes then publish_completions(raw, candidates, prefixes, preferred, keep_literal) end
end

return M
