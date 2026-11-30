-- SPDX-License-Identifier: GPL-3.0-or-later
local M = {}

local function initials_segment(ctx, code)
    if #code < 5 or #code > 8 or not code:match("^[bcdfghjklmnpqrstvwxyz]+$")
        or ctx.caret_pos ~= #code or ctx:get_option("ascii_mode")
        or ctx:get_option("_suishen_private") or ctx:get_option("_suishen_disable_sentence_alternatives") then
        return
    end
    local segment = ctx.composition:back()
    if segment and segment.start == 0 and segment._end == #code and segment:has_tag("abc") then
        return segment
    end
end

local function complete_sentence(candidate, length)
    if candidate.type ~= "sentence" or candidate.start ~= 0 or candidate._end ~= length
        or utf8.len(candidate.text) ~= length then
        return false
    end
    for _, point in utf8.codes(candidate.text) do
        if point < 0x4e00 or point > 0x9fff then return false end
    end
    return true
end

function M.init(env)
    local language = env.engine.schema.config:get_string("grammar/language")
    if language and language ~= "" then
        env.translator = Component.ScriptTranslator(env.engine, "suishen_initials_sentences", "script_translator")
    end
end

function M.func(input, env)
    local ctx = env.engine.context
    local code = ctx.input
    local segment = env.translator and initials_segment(ctx, code)
    if not segment then
        for candidate in input:iter() do yield(candidate) end
        return
    end

    local next_candidate, stream = input:iter()
    local originals, seen, additions = {}, {}, {}
    local protected = 0
    for candidate in next_candidate, stream do
        if not seen[candidate.text] then
            originals[#originals + 1] = candidate
            seen[candidate.text] = true
            local rank = #originals
            if rank <= 4 then
                yield(candidate)
                protected = rank
            elseif candidate.start == 0 and candidate._end == #code then
                -- Keep complete original matches in the first seven.
                protected = rank
            end
            if rank == 7 then break end
        end
    end
    for rank = 5, protected do yield(originals[rank]) end

    local slots = math.min(2, 7 - protected)
    if slots > 0 and originals[1] and not originals[1].text:find("[%z\1-\127]") then
        local translation = env.translator:query(code, segment)
        if translation then
            for candidate in translation:iter() do
                if candidate.type ~= "sentence" then break end
                if complete_sentence(candidate, #code) and not seen[candidate.text] then
                    -- Keep the engine's sentence and syllable boundaries for selection and learning.
                    additions[candidate.text] = true
                    yield(candidate)
                    slots = slots - 1
                    if slots == 0 then break end
                end
            end
        end
    end
    for rank = protected + 1, #originals do yield(originals[rank]) end
    for candidate in next_candidate, stream do
        if not additions[candidate.text] then yield(candidate) end
    end
end

return M
