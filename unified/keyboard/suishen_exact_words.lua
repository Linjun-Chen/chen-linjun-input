-- SPDX-License-Identifier: GPL-3.0-or-later
local M = {}

function M.init(env)
    env.catalog = Component.TableTranslator(env.engine, "suishen_exact_catalog", "table_translator")
    local config = env.engine.schema.config
    if config:get_string("suishen_exact_prefix/user_dict") then
        env.prefixes = Component.TableTranslator(env.engine, "suishen_exact_prefix", "table_translator")
    end
    if config:get_string("suishen_township_initials/user_dict") then
        env.townships = Component.TableTranslator(env.engine, "suishen_township_initials", "table_translator")
    end
end

function M.fini(env)
    if env.catalog then env.catalog:disconnect() end
    if env.prefixes then env.prefixes:disconnect() end
    if env.townships then env.townships:disconnect() end
end

local function lookup(env)
    local ctx = env.engine.context
    local code = ctx.input
    local initials = env.townships and #code >= 4 and #code <= 8
        and code:match("^[bpmfdtnlgkhjqxzcsryw]+$") and not ctx:get_option("_suishen_private")
    -- Keep explicit syllable boundaries with the ordinary translator.
    if #code < 4 or #code > 48 or not code:match("^[a-z]+$") or ctx.caret_pos ~= #code
        or ctx:get_option("ascii_mode") or ctx:get_option("traditionalization") then
        return
    end
    local segment = ctx.composition:back()
    if segment and segment.start == 0 and segment._end == #code and segment:has_tag("abc") then
        return code, segment, initials
    end
end

local function unseen_candidate(translation, length, seen)
    for candidate in translation:iter() do
        if candidate.start == 0 and candidate._end == length and not seen[candidate.text] then
            return candidate
        end
    end
end

function M.func(input, env)
    local code, segment, initials = lookup(env)
    local translation, kind
    if segment then
        translation = env.catalog:query(code, segment)
        kind = "word"
        -- TableTranslator can return an exhausted stream even when there is no exact match.
        if #code >= 6 and (not translation or translation.exhausted) and env.prefixes then
            translation = env.prefixes:query(code, segment)
            kind = "prefix"
        end
    end
    if initials and (not translation or translation.exhausted) then
        translation = env.townships:query(code, segment)
        kind = "township"
    end
    if not translation or translation.exhausted then
        for candidate in input:iter() do yield(candidate) end
        return
    end

    local length = #code
    local next_candidate, stream = input:iter()
    local originals, seen = {}, {}
    local protected = 0
    for candidate in next_candidate, stream do
        if not seen[candidate.text] then
            local rank = #originals + 1
            originals[rank] = candidate
            seen[candidate.text] = true
            if rank <= 3 or (candidate.start == 0 and candidate._end == length) then
                protected = rank
            end
            if rank == 7 then break end
        end
    end
    local exact
    if kind ~= "prefix" or protected < 7 then
        exact = unseen_candidate(translation, length, seen)
    end

    if exact and kind == "word" then
        if protected == 7 then
            local tail = originals[7]:get_genuine().type
            -- A reviewed two-character spelling can also move the last static phrase down by one.
            if tail == "completion" or (utf8.len(exact.text) == 2 and tail == "phrase") then
                protected = 6
            end
        elseif length >= 6 and protected == 3 and originals[1]:get_genuine().type == "sentence"
            and originals[2]:get_genuine().type == "sentence" then
            local third = originals[3]
            if third:get_genuine().type == "sentence" or third._end < length then
                -- Preserve both leading sentence choices.
                protected = 2
            end
        end
    end

    for rank = 1, protected do yield(originals[rank]) end
    local added
    if exact then
        added = exact.text
        yield(ShadowCandidate(exact, "suishen_exact_catalog", exact.text, exact.comment))
    end
    for rank = protected + 1, #originals do yield(originals[rank]) end
    for candidate in next_candidate, stream do
        if candidate.text ~= added then yield(candidate) end
    end
end

return M
