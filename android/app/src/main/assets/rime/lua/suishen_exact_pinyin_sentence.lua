-- SPDX-License-Identifier: GPL-3.0-or-later
local M = {}

local function has_in_ing_conflict(preedit, canonical)
    local typed = preedit:gmatch("[a-z]+")
    local changed = false
    for spelling in canonical:gmatch("[a-z]+") do
        local syllable = typed()
        if syllable ~= spelling then
            if not syllable then return false end
            if not ((syllable:sub(-2) == "in" and syllable .. "g" == spelling)
                or (spelling:sub(-2) == "in" and spelling .. "g" == syllable)) then
                return false
            end
            changed = true
        end
    end
    return changed and typed() == nil
end

local function alternatives(translator, segment, raw, first, length)
    local translation = translator:query(raw, segment)
    if not translation then return end
    local typed = raw:gsub("'", "")
    local fuzzy_first, found, seen = false, {}, {}
    for candidate in translation:iter() do
        if candidate.type ~= "sentence" then break end
        if candidate.start == 0 and candidate._end == #raw then
            if candidate.text == first.text then
                fuzzy_first = has_in_ing_conflict(candidate.preedit, candidate.comment)
                if not fuzzy_first then return end
            elseif #found < 2 and not seen[candidate.text] and utf8.len(candidate.text) == length
                and candidate.comment:gsub(" ", "") == typed then
                found[#found + 1] = candidate
                seen[candidate.text] = true
            end
        end
        if fuzzy_first and #found == 2 then break end
    end
    if fuzzy_first then return found end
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

-- Skip the coroutine for unrelated keys. Recheck the live composition in func.
function M.tags_match(_, env)
    local raw = env.engine.context.input
    return env.translator ~= nil and #raw >= 8 and #raw <= 72 and raw:find("in", 1, true) ~= nil
end

function M.func(input, env)
    local ctx = env.engine.context
    local raw = ctx.input
    local segment = ctx.composition:back()
    if not env.translator or not segment or segment.start ~= 0 or segment._end ~= #raw
        or not segment:has_tag("abc") or ctx.caret_pos ~= #raw
        or #raw < 8 or #raw > 72 or not raw:find("in", 1, true) or not raw:match("^[a-z][a-z']*$")
        or ctx:get_option("ascii_mode") or ctx:get_option("_suishen_private")
        or ctx:get_option("traditionalization") or ctx:get_option("_suishen_disable_sentence_alternatives") then
        for candidate in input:iter() do yield(candidate) end
        return
    end

    local first, position, emitted = nil, 0, {}
    for candidate in input:iter() do
        if not emitted[candidate.text] then
            if position == 0 then first = candidate end
            yield(candidate)
            emitted[candidate.text] = true
            position = position + 1
        end
        if position == 3 and first then
            local length = utf8.len(first.text)
            if length and length >= 5 and length <= 12 and first:get_genuine().type == "sentence"
                and first.start == 0 and first._end == #raw then
                local suggestions = alternatives(env.translator, segment, raw, first, length) or {}
                local comment = ctx:get_option("_suishen_hide_origin") and "" or "\31sentence"
                for _, suggestion in ipairs(suggestions) do
                    if not emitted[suggestion.text] then
                        yield(ShadowCandidate(suggestion, suggestion.type, suggestion.text, comment))
                        emitted[suggestion.text] = true
                    end
                end
            end
            first = nil
        end
    end
end

return M
