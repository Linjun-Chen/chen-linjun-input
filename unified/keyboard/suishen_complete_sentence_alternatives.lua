-- SPDX-License-Identifier: GPL-3.0-or-later
local M = {}

local function full_sentence(candidate, width)
    return candidate and candidate.start == 0 and candidate._end == width
        and candidate:get_genuine().type == "sentence"
end

-- Sentence variants that differ only in the last Han character share a prefix.
local function family(text)
    local last = utf8.offset(text, -1)
    return last and text:sub(1, last - 1) or text
end

local function recover(env, segment, raw, length, seen, heads, families, clustered, slots)
    local translation = env.translator:query(raw, segment)
    if not translation then return {} end
    local typed = raw:gsub("'", "")
    local fuzzy_head = false
    local alternatives, added = {}, {}
    for candidate in translation:iter() do
        if candidate.type ~= "sentence" then break end
        if candidate.start == 0 and candidate._end == #raw and utf8.len(candidate.text) == length then
            local text = candidate.text
            local spelling = candidate.comment:gsub(" ", "")
            if spelling == typed then
                local prefix = family(text)
                if #alternatives < slots and not seen[text] and not families[prefix] then
                    alternatives[#alternatives + 1] = candidate
                    families[prefix] = true
                    added[text] = true
                end
            elseif heads[text] then
                fuzzy_head = true
            end
        end
    end

    if clustered or fuzzy_head then
        local comment = env.engine.context:get_option("_suishen_hide_origin") and "" or "\31sentence"
        for _, candidate in ipairs(alternatives) do
            yield(ShadowCandidate(candidate, candidate.type, candidate.text, comment))
        end
        return added
    end
    return {}
end

function M.init(env)
    local language = env.engine.schema.config:get_string("grammar/language")
    if language and language ~= "" then
        env.translator = Component.ScriptTranslator(env.engine, "suishen_exact_pinyin_sentence", "script_translator")
    end
end

function M.fini(env)
    if env.translator then env.translator:disconnect() end
end

function M.func(input, env)
    local ctx = env.engine.context
    local raw = ctx.input
    local segment = ctx.composition:back()
    if not env.translator or #raw < 16 or #raw > 72 or not raw:match("^[a-z][a-z']*$")
        or not segment or segment.start ~= 0 or segment._end ~= #raw
        or not segment:has_tag("abc") or ctx.caret_pos ~= #raw
        or ctx:get_option("ascii_mode") or ctx:get_option("_suishen_private")
        or ctx:get_option("traditionalization") or ctx:get_option("_suishen_disable_sentence_alternatives") then
        for candidate in input:iter() do yield(candidate) end
        return
    end

    local next_candidate, stream = input:iter()
    local first = next_candidate(stream)
    if not first then return end
    local length = full_sentence(first, #raw) and utf8.len(first.text)
    if not length or length < 8 or length > 24 then
        yield(first)
        for candidate in next_candidate, stream do yield(candidate) end
        return
    end

    local originals, seen, heads = {first}, {[first.text] = true}, {[first.text] = true}
    local families = {[family(first.text)] = true}
    local clustered, protected = false, 1
    for candidate in next_candidate, stream do
        local text = candidate.text
        if not seen[text] then
            originals[#originals + 1] = candidate
            seen[text] = true
            local rank = #originals
            if rank <= 3 or (candidate.start == 0 and candidate._end == #raw) then
                protected = rank
            end
            if full_sentence(candidate, #raw) then
                local prefix = family(text)
                clustered = clustered or families[prefix] == true
                families[prefix] = true
                if rank <= 3 then heads[text] = true end
            end
            if rank == 7 then break end
        end
    end

    for rank = 1, protected do yield(originals[rank]) end
    local slots = math.min(2, 7 - protected)
    local added = {}
    if slots > 0 then
        added = recover(env, segment, raw, length, seen, heads, families, clustered, slots)
    end
    for rank = protected + 1, #originals do yield(originals[rank]) end
    for candidate in next_candidate, stream do
        if not added[candidate.text] then yield(candidate) end
    end
end

return M
