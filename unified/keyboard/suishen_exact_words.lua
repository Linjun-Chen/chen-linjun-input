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
    for rank = 1, protected do yield(originals[rank]) end

    local added
    for candidate in translation:iter() do
        if candidate.start == 0 and candidate._end == length and not seen[candidate.text] then
            added = candidate.text
            yield(ShadowCandidate(candidate, "suishen_exact_catalog", candidate.text, candidate.comment))
            break
        end
    end
    for rank = protected + 1, #originals do yield(originals[rank]) end
    for candidate in next_candidate, stream do
        if candidate.text ~= added then yield(candidate) end
    end
end

return M
