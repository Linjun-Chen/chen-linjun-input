-- SPDX-License-Identifier: GPL-3.0-or-later
local M = {}

local function han_length(text)
    local count = 0
    for _, point in utf8.codes(text) do
        if point < 0x4e00 or point > 0x9fff then return 0 end
        count = count + 1
    end
    return count
end

function M.init(env)
    local language = env.engine.schema.config:get_string("grammar/language")
    if language and language ~= "" then
        env.alternatives = Component.ScriptTranslator(env.engine, "suishen_sentence_variants", "script_translator")
    end
end

function M.func(input, env)
    local ctx = env.engine.context
    local raw = ctx.input
    local segment = ctx.composition:back()
    local can_extend = env.alternatives and segment and segment.start == 0
        and segment._end == #raw and ctx.caret_pos == #raw
        and not ctx:get_option("ascii_mode") and not ctx:get_option("_suishen_private")
        and not ctx:get_option("_suishen_disable_sentence_alternatives")
        and raw:match("^[a-z][a-z']*$")
    local first = true
    local added
    for cand in input:iter() do
        if not added or not added[cand.text] then yield(cand) end
        -- Keep the normal first choice. Only extend a whole composed Han sentence.
        if first and can_extend and cand:get_genuine().type == "sentence"
            and cand.start == 0 and cand._end == #raw then
            local length = han_length(cand.text)
            if length >= 5 then
                local translation = env.alternatives:query(raw, segment)
                if translation then
                    added = {}
                    local examined, emitted = 0, 0
                    for alt in translation:iter() do
                        if alt.type == "sentence" and alt.start == 0 and alt._end == #raw
                            and alt.text ~= cand.text and not added[alt.text]
                            and han_length(alt.text) == length then
                            added[alt.text] = true
                            yield(alt)
                            emitted = emitted + 1
                        end
                        examined = examined + 1
                        if examined == 3 or emitted == 2 then break end
                    end
                end
            end
        end
        first = false
    end
end

return M
