-- SPDX-License-Identifier: GPL-3.0-or-later
-- A single unfinished syllable inside a mixed Pinyin sentence. The extra
-- prism receives only the current spelling. It never reads a previous menu.
local M = {}
local initials = "[bpmfdtnlgkhjqxrzcsyw]"
local vowel = "[aeiouv]"
local function prefix(s)
    return s:match("^" .. initials .. vowel .. "$") or s:match("^[zcs]h" .. vowel .. "$")
end

function M.init(env)
    local schema = env.engine.schema
    local language = schema.config:get_string("grammar/language")
    env.active = schema.schema_id == "rime_ice" and language and language ~= ""
        and (schema.config:get_int("menu/page_size") or 7) == 7
end

function M.fini(env)
    if env.reader then env.reader:disconnect() end
end

local function eligible(seg, env)
    if not env.active or not seg or seg.start ~= 0 or not seg:has_tag("abc") then return end
    local ctx = env.engine.context
    local s = ctx.input
    if #s < 6 or #s > 36 or seg._end ~= #s or ctx.caret_pos ~= #s
        or not s:match("^[a-z][a-z']+[a-z]$") or s:find("''", 1, true)
        or not s:find(initials .. vowel)
        or ctx:get_option("_suishen_private") or ctx:get_option("ascii_mode")
        or ctx:get_option("traditionalization")
        or ctx:get_option("_suishen_disable_sentence_alternatives") then return end
    return s
end

function M.tags_match(seg, env)
    return eligible(seg, env) ~= nil
end

local function han(s)
    for _, point in utf8.codes(s) do
        if point < 0x4e00 or point > 0x9fff then return false end
    end
    return true
end

local function layout(item, raw)
    if item.type ~= "sentence" or item.start ~= 0 or item._end ~= #raw then return end
    local base = item:get_genuine()
    local n = utf8.len(item.text)
    if base.type ~= "sentence" or base.text ~= item.text or n < 4 or n > 10 or not han(item.text) then return end
    local pre = item.preedit
    if pre:gsub(" ", "") ~= raw then return end
    local last, possible
    for part in pre:gmatch("[a-z]+") do
        if prefix(part) or (last and #last <= 2 and #part == 1 and prefix(last .. part)) then
            possible = true
            break
        end
        last = part
    end
    if possible then return pre end
end

-- Match every syllable to the translator's dictionary reading. Preserve all
-- boundaries except a single split onset + vowel. Never cross an apostrophe.
local function matches(item, raw, original)
    if item.start ~= 0 or item._end ~= #raw or (item.type ~= "sentence" and item.type ~= "phrase")
        or item.preedit:gsub(" ", "") ~= raw or not han(item.text) then return false end
    local typed, previous = item.preedit:gmatch("[a-z]+"), original:gmatch("[a-z]+")
    local count, expanded = 0, false
    for reading in item.comment:gmatch("[a-z]+") do
        local part, prior = typed(), previous()
        if not part or not prior or reading:sub(1, #part) ~= part then return false end
        local extend = part ~= reading and #part > 1 and not part:match("^[zcs]h$")
        if extend then
            if expanded or not prefix(part) then return false end
            expanded = true
        end
        if part ~= prior then
            if not extend or prior ~= part:sub(1,-2) or previous() ~= part:sub(-1) then return false end
        end
        count = count + 1
    end
    return expanded and not typed() and not previous() and count >= 4 and count <= 9
        and count == utf8.len(item.text)
end

local function protected(item)
    return item.type:find("^user_") or item:get_genuine().type:find("^user_")
        or item.text:find("[A-Za-z0-9]")
end

local function partial(item, size)
    if item.type ~= "phrase" or item.start ~= 0 or item._end <= 0 or item._end >= size then return false end
    local base = item:get_genuine()
    return base.type == "phrase" and base.text == item.text and han(item.text)
end

local function query(env, raw, seg)
    if not env.reader then
        env.reader = Component.ScriptTranslator(env.engine, "suishen_prefix_sentences", "script_translator")
    end
    return env.reader and env.reader:query(raw, seg)
end

-- A learned word can reappear under an initial ending one key early.
-- Only replace the span if the same public reading covers the entire
-- spelling. Keep the learned word's rank, visible label and source.
local function cover(item, env, raw, seg, original)
    if item.type ~= "user_phrase" or item.start ~= 0 or item._end ~= #raw-1
        or item.preedit:gsub(" ", "") ~= raw:sub(1,-2) or not han(item.text)
        or utf8.len(item.text) < 4 then return item end
    local last = item.preedit:match("([a-z]+)$")
    if not last or not prefix(last .. raw:sub(-1)) then return item end
    local result = query(env, raw, seg)
    if not result then return item end
    local step = 0
    for alt in result:iter() do
        if alt._end < #raw or step >= 6 then break end
        step = step + 1
        if alt.text == item.text and matches(alt, raw, original)
            and alt.preedit:gsub(" ", "") == raw
            and alt.preedit:match("([a-z]+)$") == last .. raw:sub(-1) then
            local expected = item.comment:match("([a-z]+[a-z ]*)］")
            if not expected or alt.comment:match("([a-z]+[a-z ]*)") == expected then
                return ShadowCandidate(alt, item.type, item.text, item.comment)
            end
        end
    end
    return item
end

-- A learned leading character remains in its exact slot. It should not
-- block a full-sentence option placed behind it in an available slot.
local function prefix_word(item, raw)
    return item.type == "user_phrase" and item.start == 0 and item._end > 0 and item._end < #raw
        and utf8.len(item.text) == 1 and han(item.text)
end

-- Only compare the current engine's last commit to an independently
-- generated candidate. Do not keep a second history or insert old text.
local function recent_prefix(item, raw, recent)
    return recent and item.type == "user_phrase" and item.start == 0
        and item._end > 0 and item._end < #raw and #item.text < #recent
        and recent:sub(1, #item.text) == item.text
end

local function supplement(env, raw, seg, original, seen, budget, best, recent, only_recent)
    local result = query(env, raw, seg)
    if not result then return end
    local label = env.engine.context:get_option("_suishen_hide_origin") and "" or "\31sentence"
    local added, steps = 0, 0
    local deferred
    for item in result:iter() do
        if item._end < #raw or steps >= 6 then break end
        steps = steps + 1
        -- Only defer guesses if both decoders agree on the leading text
        -- AND the dictionary confirms every syllable exactly as typed.
        -- A short initial or a different reading keeps the usual priority.
        if steps == 1 and best and item.text == best and item.start == 0
            and item._end == #raw and item.preedit == original and item.comment == original then
            deferred = {}
        end
        if (not only_recent or item.text == recent) and not seen[item.text]
            and matches(item, raw, original) then
            seen[item.text] = true
            -- Keep the genuine phrase, dictionary code and exact input span for selection.
            local alt = ShadowCandidate(item, item.type, item.text, label)
            if deferred and item.text ~= recent then
                deferred[#deferred+1] = alt
            else
                yield(alt)
            end
            added = added + 1
            if added >= budget then break end
        end
    end
    return deferred
end

function M.func(input, env)
    local seg = env.engine.context.composition:back()
    local raw = eligible(seg, env)
    local step, stream = input:iter()
    local first = step(stream)
    if not first then return end
    yield(first)
    local pre = raw and layout(first, raw)
    if not pre then
        for item in step, stream do yield(item) end
        return
    end
    local recent = env.engine.context.commit_history:latest_text()
    if not recent or #recent < 12 or #recent > 27 or not han(recent) then recent = nil end
    local only_recent = false
    local seen = {[first.text] = true}
    for i = 2, 3 do
        local item = step(stream)
        if not item then return end
        yield(cover(item, env, raw, seg, pre))
        if protected(item) and not prefix_word(item, raw) then
            if not recent_prefix(item, raw, recent) then
                for rest in step, stream do yield(rest) end
                return
            end
            only_recent = true
        end
        seen[item.text] = true
    end

    -- Keep the first three and every complete candidate in its original
    -- slot. Prefetch only the rest of page one, keeping partial words in
    -- order after any additions. The upstream uniquifier sees yielded
    -- candidates only, so also suppress duplicates inside this buffer.
    local page, keep, skip = {}, 0, false
    while #page < 4 do
        local item = step(stream)
        if not item then break end
        if not seen[item.text] then
            seen[item.text] = true
            page[#page+1] = cover(item, env, raw, seg, pre)
            if protected(item) and not prefix_word(item, raw) then
                if recent_prefix(item, raw, recent) then only_recent = true else skip = true end
            end
            if not partial(item, #raw) then keep = #page end
        end
    end
    for i = 1, keep do yield(page[i]) end
    local deferred
    if not skip and keep < 4 then
        -- Defer only on a full page, so there is never an empty slot.
        deferred = supplement(env, raw, seg, pre, seen, math.min(2,4-keep), #page == 4 and first.text, recent, only_recent)
    end
    for i = keep+1, #page do yield(page[i]) end
    if deferred then
        for _, item in ipairs(deferred) do yield(item) end
    end
    for item in step, stream do
        if not seen[item.text] then yield(item) end
    end
end
return M
