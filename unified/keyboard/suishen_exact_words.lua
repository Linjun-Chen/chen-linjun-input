-- SPDX-License-Identifier: GPL-3.0-or-later
local M = {}

function M.init(env)
    env.catalog = Component.TableTranslator(env.engine, "suishen_exact_catalog", "table_translator")
end

function M.fini(env)
    if env.catalog then env.catalog:disconnect() end
end

local function lookup(env)
    local ctx = env.engine.context
    local code = ctx.input
    -- Keep explicit syllable boundaries with the ordinary translator.
    if #code < 6 or #code > 48 or not code:match("^[a-z]+$") or ctx.caret_pos ~= #code
        or ctx:get_option("ascii_mode") or ctx:get_option("traditionalization") then
        return
    end
    local segment = ctx.composition:back()
    if segment and segment.start == 0 and segment._end == #code and segment:has_tag("abc") then
        return env.catalog:query(code, segment), #code
    end
end

function M.func(input, env)
    local translation, length = lookup(env)
    if not translation then
        for candidate in input:iter() do yield(candidate) end
        return
    end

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
    for candidate in translation:iter() do
        if candidate.start == 0 and candidate._end == length and not seen[candidate.text] then
            exact = candidate
            break
        end
    end

    if exact and protected == 7 and originals[7]:get_genuine().type == "completion" then
        -- An exact spelling can use one place ahead of the trailing prediction.
        protected = 6
    elseif exact and protected == 3 and originals[1]:get_genuine().type == "sentence"
        and originals[2]:get_genuine().type == "sentence" then
        local third = originals[3]
        if third:get_genuine().type == "sentence" or third._end < length then
            -- Keep both leading sentence choices and place the exact word before the weaker third choice.
            protected = 2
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
