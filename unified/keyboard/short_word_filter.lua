-- Expand short codes through the Chinese translator so the selected phrase can be learned.
local M = {}

function M.init(env)
    env.shards = {}
    -- The lookup translator reads public entries. The main translator owns learning.
    env.translator = Component.ScriptTranslator(env.engine, "short_lookup", "script_translator")
end

function M.fini(env)
    if env.translator then env.translator:disconnect() end
end

local function suggestions(env, code)
    local first = code:sub(1, 1)
    if env.shards[first] == nil then
        local file = io.open(rime_api.get_user_data_dir() .. "/lua/short_word_data/" .. first .. ".txt", "rb")
        env.shards[first] = file and file:read("*a") or ""
        if file then file:close() end
    end
    local data = env.shards[first]
    local _, last = data:find("\n" .. code .. "\t", 1, true)
    if last then return data:sub(last + 1, data:find("\n", last, true) - 1) end
end

local function expand(env, word, reading, length)
    local segment = Segment(0, #reading)
    segment.tags = Set({"abc"})
    local translation = env.translator:query(reading, segment)
    if not translation then return end
    local count = 0
    for cand in translation:iter() do
        if cand.text == word and cand._end == #reading then
            cand._end = length
            return cand
        end
        count = count + 1
        if count == 16 then break end
    end
end

local function exact_initials(code, matches)
    -- Only reorder an unambiguous entry whose syllable initials account for the whole input.
    if #code < 4 or code:find("[aeiouv]") then return end
    local word, reading = matches:match("^([^\t|]+)|([^\t]+)$")
    if not reading then return end
    local initials = reading:gsub("([a-z])[a-z]*", "%1"):gsub("'", "")
    if initials == code then return word, reading end
end

function M.func(input, env)
    local ctx = env.engine.context
    local code = ctx.input
    local segment = ctx.composition:back()
    local matches
    if env.translator and segment and segment.start == 0 and segment._end == #code
        and segment:has_tag("abc") and ctx.caret_pos == #code
        and #code >= 3 and code:match("^[a-z]+$") then
        matches = suggestions(env, code)
    end
    if matches then
        local page, positions = {}, {}
        for cand in input:iter() do
            page[#page + 1] = cand
            positions[cand.text] = positions[cand.text] or #page
            if #page == 7 then break end
        end
        local word, reading = exact_initials(code, matches)
        local rank = positions[word]
        local preferred
        if word and rank ~= 1 then
            preferred = rank and page[rank] or expand(env, word, reading, #code)
        end
        -- Exact unambiguous initials outrank speculative sentences. An explicitly
        -- learned first choice still takes precedence over the shipped short code.
        local learned = page[1] and page[1].type == "user_phrase"
        local keep = math.min(preferred and (learned and 1 or 0) or 4, #page)
        for i = 1, keep do yield(page[i]) end
        if preferred then
            yield(preferred)
        else
            for entry, spelling in matches:gmatch("([^\t|]+)|([^\t]+)") do
                if not positions[entry] then
                    local cand = expand(env, entry, spelling, #code)
                    if cand then yield(cand) end
                end
            end
        end
        for i = keep + 1, #page do
            if not preferred or i ~= rank then yield(page[i]) end
        end
    end
    for cand in input:iter() do yield(cand) end
end

return M
