-- SPDX-License-Identifier: GPL-3.0-or-later
local M = {}
local model_settings = "suishen_model_alternatives"
local grammar_key = "grammar/language"

function M.init(env)
    local config = env.engine.schema.config
    local model = config:get_string(model_settings .. "/language")
    if not model or model == "" or config:get_string(grammar_key) ~= "" then return end
    env.full_pinyin = env.engine.schema.schema_id == "rime_ice"
    -- The main translators are initialized before filters. Only this translator gets the model.
    if not config:set_string(grammar_key, model) then return end
    local ok, translator = pcall(Component.ScriptTranslator, env.engine, model_settings, "script_translator")
    assert(config:set_string(grammar_key, ""), "Could not restore the primary grammar configuration")
    if ok then env.translator = translator end
end

function M.fini(env)
    if env.translator then env.translator:disconnect() end
end

local function han_length(text)
    local count = 0
    for _, point in utf8.codes(text) do
        if point < 0x4e00 or point > 0x9fff then return 0 end
        count = count + 1
    end
    return count
end

local function whole_sentence(candidate, raw)
    return candidate and candidate:get_genuine().type == "sentence"
        and candidate.start == 0 and candidate._end == #raw
end

local function choices(env, segment, raw, first)
    if not whole_sentence(first, raw) then return {} end
    local length = han_length(first.text)
    local typed = raw:gsub("'", "")
    -- A double spelling is already complete after two keys. Preserve its
    -- original minimum and two challengers so an extra reading cannot change
    -- the model's first choice. Full spelling has its own stricter reading test.
    local minimum = env.full_pinyin and 4 or 5
    local limit = env.full_pinyin and 3 or 2
    if length < minimum or length > 14 or #typed < 2 * length then return {} end
    if not env.full_pinyin and #typed ~= 2 * length then return {} end
    local translation = env.translator:query(raw, segment)
    if not translation then return {} end
    local result, seen = {}, {[first.text] = true}
    for candidate in translation:iter() do
        if candidate.type ~= "sentence" then break end
        if candidate.start == 0 and candidate._end == #raw and not seen[candidate.text]
            and han_length(candidate.text) == length
            and (not env.full_pinyin or candidate.comment:gsub(" ", "") == typed) then
            result[#result + 1] = candidate
            seen[candidate.text] = true
            if #result == limit then break end
        end
    end
    return result
end

-- Skip the coroutine for unrelated keys. Recheck the live composition in func.
function M.tags_match(_, env)
    local raw = env.engine.context.input
    return env.translator ~= nil and #raw >= (env.full_pinyin and 8 or 10) and #raw <= 72
end

function M.func(input, env)
    local ctx = env.engine.context
    local raw = ctx.input
    local segment = ctx.composition:back()
    if not env.translator or not segment or segment.start ~= 0 or segment._end ~= #raw
        or not segment:has_tag("abc") or ctx.caret_pos ~= #raw
        or #raw < (env.full_pinyin and 8 or 10) or #raw > 72 or not raw:match("^[a-z][a-z']*$")
        or ctx:get_option("ascii_mode") or ctx:get_option("_suishen_private")
        or ctx:get_option("traditionalization") or ctx:get_option("_suishen_disable_sentence_alternatives") then
        for candidate in input:iter() do yield(candidate) end
        return
    end
    -- Offer actual whole sentences alongside the first one, before partial prefixes.
    -- Leave the original first choice and its learning object in place. A user phrase
    -- anywhere in the first three keeps its original slot ahead of all supplements.
    local iter, source = input:iter()
    local first = iter(source)
    if not first then return end
    yield(first)
    local pending = choices(env, segment, raw, first)
    if #pending == 0 then
        local seen = {[first.text] = true}
        for candidate in iter, source do
            if not seen[candidate.text] then
                yield(candidate)
                seen[candidate.text] = true
            end
        end
        return
    end
    local page, protected = {}, 0
    for i=1,2 do
        local item = iter(source)
        if not item then break end
        page[i] = item
        local native = item:get_genuine()
        -- On Flypy only move past prefixes. Complete native words and sentences
        -- stay in their original order, including a model match in slot 2 or 3.
        if not native or item.type:match("^user_") or native.type:match("^user_")
            or (not env.full_pinyin and item._end == #raw)
            or (item._end == #raw and item.start == 0 and item.type ~= "sentence") then
            protected = i
        end
    end
    local seen = {[first.text] = true}
    for i=1,protected do
        local item = page[i]
        if not seen[item.text] then yield(item) end
        seen[item.text] = true
    end
    local function offer(suggestion)
        if not seen[suggestion.text] then
            -- A native candidate with the same text keeps its own selection behavior.
            local duplicate
            for _,item in ipairs(page) do
                if item.text == suggestion.text then duplicate = item end
            end
            yield(duplicate or ShadowCandidate(suggestion, suggestion.type, suggestion.text, ""))
            seen[suggestion.text] = true
        end
    end
    offer(pending[1])
    if pending[2] then offer(pending[2]) end
    for i=protected+1,#page do
        local item = page[i]
        if not seen[item.text] then yield(item) end
        seen[item.text] = true
    end
    if pending[3] then offer(pending[3]) end
    for item in iter, source do
        if not seen[item.text] then
            yield(item)
            seen[item.text] = true
        end
    end
end

return M
