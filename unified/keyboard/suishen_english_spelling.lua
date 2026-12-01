-- SPDX-License-Identifier: GPL-3.0-or-later
local M = {}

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

local function publish_completions(raw, rows, priorities)
    local emitted = {}
    local function publish(candidate)
        if candidate and not emitted[candidate] then
            emitted[candidate] = true
            yield(candidate)
        end
    end

    -- Keep the exact spelling and learned choices. Reorder existing Rime
    -- candidates so their selection still goes through the normal user dictionary.
    local known = {}
    for _, candidate in ipairs(rows) do
        if learned(candidate) or candidate.text:lower() == raw then publish(candidate) end
        if not known[candidate.text] then known[candidate.text] = candidate end
    end
    for word in priorities:gmatch("[a-z]+") do publish(known[word]) end
    for _, candidate in ipairs(rows) do publish(candidate) end
end

function M.func(input, env)
    local ctx = env.engine.context
    local raw = ctx.input
    local segment = ctx.composition:back()
    local correct, prefixes
    if segment and segment.start == 0 and segment._end == #raw and ctx.caret_pos == #raw
        and (raw:match("^[A-Za-z][a-z]+$") or raw == "WERE") and not ctx:get_option("ascii_mode") then
        local lower = raw:lower()
        local spelling = env.spelling[lower]
        -- A self-mapping protects a valid spelling missing from the base table.
        -- Keep it available even when speculative corrections are disabled.
        if spelling == lower then
            correct = raw
        elseif not ctx:get_option("_suishen_disable_english_correction") then
            correct = spelling
            if correct and raw:match("^[A-Z]") then
                correct = correct:sub(1, 1):upper() .. correct:sub(2)
            end
        end
        if not correct then
            -- The apostrophe-free alias for "we're" shares its code with "were".
            -- Put the existing exact candidate first while retaining learned choices and the alias.
            if lower == "were" then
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
                publish_completions(raw, candidates, prefixes)
                prefixes = nil
            end
        else
            yield(candidate)
        end
        first = false
    end
    if correct then publish_correction(raw, correct) end
    if prefixes then publish_completions(raw, candidates, prefixes) end
end

return M
