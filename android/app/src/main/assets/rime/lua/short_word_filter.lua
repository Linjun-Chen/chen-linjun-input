-- SPDX-License-Identifier: GPL-3.0-or-later
local M = {}

function M.init(env)
    env.shards = {}
    env.directory = "short_word_data"
    env.translator = Component.ScriptTranslator(env.engine, "suishen_mixed_span", "script_translator")
end

function M.fini(env)
    if env.translator then env.translator:disconnect() end
end

local function lookup(env, code)
    local first = code:sub(1, 1)
    if env.shards[first] == nil then
        local path = rime_api.get_user_data_dir() .. "/lua/" .. env.directory .. "/" .. first .. ".txt"
        local file = io.open(path, "rb")
        env.shards[first] = file and ("\n" .. file:read("*a")) or ""
        if file then file:close() end
    end
    local data = env.shards[first]
    local _, last = data:find("\n" .. code .. "\t", 1, true)
    if not last then return end
    local line_end = data:find("\n", last + 1, true)
    if line_end then return data:sub(last + 1, line_end - 1):match("^([^\t]+)\t([a-z']+)$") end
end

local function expand(env, code, word, reading)
    local segment = Segment(0, #reading)
    segment.tags = Set({"abc"})
    local translation = env.translator:query(reading, segment)
    if not translation then return end
    local spelling = reading:gsub("'", "")
    local checked = 0
    for cand in translation:iter() do
        if cand._end < #reading or checked == 16 then break end
        if cand.type == "phrase" and cand.text == word and cand._end == #reading
            and cand.comment:gsub("[' ]", "") == spelling then
            -- Retain the real dictionary entry and consume precisely the initials typed.
            cand._end = #code
            cand.preedit = code
            return cand
        end
        checked = checked + 1
    end
end

local function code_for_lookup(ctx)
    local code = ctx.input
    if #code < 4 or #code > 8 or not code:match("^[bcdfghjklmnpqrstvwxyz]+$")
        or ctx.caret_pos ~= #code or ctx:get_option("ascii_mode") or ctx:get_option("_suishen_private") then
        return
    end
    local segment = ctx.composition:back()
    if segment and segment.start == 0 and segment._end == #code and segment:has_tag("abc") then
        return code
    end
end

-- A short word may already be available below the first seven.
-- Keep user entries, partial spans, different readings and other kinds.
local function same_dictionary_phrase(cand, inserted, code, reading)
    if cand.text ~= inserted or cand.type ~= "phrase"
        or cand.start ~= 0 or cand._end ~= #code then return false end
    local genuine = cand:get_genuine()
    if genuine.type ~= "phrase" or genuine.text ~= inserted
        or genuine.start ~= 0 or genuine._end ~= #code then return false end
    local note = genuine.comment
    local syllables = note:match("^［([a-z ']+)］$") or note:match("^%[([a-z ']+)%]$") or note
    return syllables:gsub(" ", "'") == reading and genuine.preedit:gsub("[' ]", "") == code
end

-- The normal translator can prefer a different syllable split for
-- initials (especially sh, zh, ch). Consult its first *learned* full
-- reading for this verified short word only. No secondary learning store.
local function selected_previously(env, code, word, reading, page)
    local ctx = env.engine.context
    if ctx:get_option("_suishen_private") or ctx:get_option("traditionalization")
        or ctx:get_option("ascii_mode") or env.engine.schema.schema_id ~= "rime_ice" then return false end
    for _, original in ipairs(page) do
        local real = original:get_genuine()
        if original.type:find("^user_") or real.type:find("^user_")
            or original.text:find("[%z\1-\127]") or original.start ~= 0
            or original._end ~= #code or real.text ~= original.text then return false end
    end
    local reader = Component.ScriptTranslator(env.engine, "translator", "script_translator")
    if not reader then return false end
    -- Never leave an additional translator listening for commits.
    local ok, learned = pcall(function()
        local segment = Segment(0, #reading)
        segment.tags = Set({"abc"})
        local result = reader:query(reading, segment)
        if not result then return false end
        for item in result:iter() do
            local entry = item:get_genuine()
            local note = entry.comment
            local syllables = note:match("^［([a-z ']+)］$") or note:match("^%[([a-z ']+)%]$") or note
            return entry.type == "user_phrase" and entry.text == word and item.text == word
                and entry.start == 0 and entry._end == #reading and syllables:gsub(" ", "'") == reading
        end
        return false
    end)
    reader:disconnect()
    return ok and learned
end

-- Skip the coroutine for unrelated keys. Recheck the live composition in func.
function M.tags_match(_, env)
    local raw = env.engine.context.input
    return #raw >= 4 and #raw <= 8 and raw:find("^[bcdfghjklmnpqrstvwxyz]+$") ~= nil
end

function M.func(input, env)
    local code = env.translator and code_for_lookup(env.engine.context)
    local word, reading
    if code then word, reading = lookup(env, code) end
    local first, inserted = {}, nil
    for cand in input:iter() do
        if word then
            if #first == 0 and cand.text:find("[%z\1-\127]") then
                word = nil
            else
                first[#first + 1] = cand
                if cand.text == word or #first == 7 then
                    local addition = cand.text ~= word and expand(env, code, word, reading)
                    local rank = addition and selected_previously(env, code, word, reading, first) and 1 or 5
                    for i, original in ipairs(first) do
                        if i == rank and addition then
                            inserted = word
                            yield(addition)
                        end
                        yield(original)
                    end
                    first, word = {}, nil
                    cand = nil
                end
            end
        end
        if not word and cand and (not inserted or not same_dictionary_phrase(cand, inserted, code, reading)) then
            yield(cand)
        end
    end
    for _, cand in ipairs(first) do yield(cand) end
    if word and #first > 0 then
        local addition = expand(env, code, word, reading)
        if addition then yield(addition) end
    end
end

local glossary = {fini = M.fini, tags_match = M.tags_match}

function glossary.init(env)
    env.shards = {}
    env.directory = "glossary_initials"
    env.page_size = env.engine.schema.config:get_int("menu/page_size") or 7
end

function glossary.func(input, env)
    local ctx = env.engine.context
    local code = code_for_lookup(ctx)
    local word, reading
    if code and not ctx:get_option("traditionalization") then word, reading = lookup(env, code) end
    local next_candidate, stream = input:iter()
    if not word then
        for candidate in next_candidate, stream do yield(candidate) end
        return
    end

    local page = {}
    for rank = 1, env.page_size do
        local candidate = next_candidate(stream)
        if not candidate then break end
        page[rank] = candidate
        if candidate.text == word or (rank == 1 and candidate.text:find("[%z\1-\127]")) then
            word = nil
            break
        end
    end

    local addition
    local tail = page[env.page_size]
    -- The initials identify one checked reading. Keep earlier candidates and learned phrases.
    if word and (not tail or (env.page_size > 1 and tail:get_genuine().type ~= "user_phrase")) then
        env.translator = env.translator or Component.ScriptTranslator(env.engine, "suishen_mixed_span", "script_translator")
        addition = expand(env, code, word, reading)
    end
    local preceding = addition and math.min(#page, env.page_size - 1) or #page
    for rank = 1, preceding do yield(page[rank]) end
    if addition then yield(addition) end
    for rank = preceding + 1, #page do yield(page[rank]) end
    for candidate in next_candidate, stream do
        if not addition or candidate.text ~= word then yield(candidate) end
    end
end

M.glossary = glossary

return M
