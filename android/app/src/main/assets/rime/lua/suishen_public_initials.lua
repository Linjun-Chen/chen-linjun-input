-- SPDX-License-Identifier: GPL-3.0-or-later
-- Only query the extra phrase packs for a complete, registered abbreviation.
-- The returned phrase is native so its span, preedit and dictionary code agree.
local M = {}
local keys = require("suishen_public_initials_index")
local prefixes = require("suishen_longer_prefixes")

local function shares_longer_word(code)
    local group = prefixes[code:sub(1, 2)]
    return group and group:find("|" .. code .. "|", 1, true)
end

-- Public phrase packs are separate from the everyday translator. A typed
-- syllable among initials needs that same native lookup, with stricter
-- checks than either a fuzzy prefix or a plain completion.
local public = require("suishen_public_exact_index")

local function hybrid_code(ctx, seg)
    local code = ctx.input
    if #code < 5 or #code > 48 or not code:find("[aeiouv]") or not seg
        or seg.start ~= 0 or seg._end ~= #code or ctx.caret_pos ~= #code
        or not seg:has_tag("abc") or not code:match("^[a-z][a-z']+[a-z]$")
        or code:find("''", 1, true) or ctx:get_option("ascii_mode")
        or ctx:get_option("traditionalization") or ctx:get_option("_suishen_private")
        or ctx:get_option("_suishen_disable_sentence_alternatives") then return end
    local flat = code:gsub("'", "")
    local bucket = flat:sub(1, 2)
    local exact = public.full[bucket]
    local common = public.full_existing[bucket]
    local token = "|" .. flat .. "|"
    if (exact and exact:find(token, 1, true)) or (common and common:find(token, 1, true)) then return end
    return code
end

local function matching_reading(item, raw)
    if item.type ~= "phrase" or item.start ~= 0 or item._end ~= #raw then return false end
    local text = item.text
    local list = public.readings[text:sub(1, 3)]
    if not list or text:find("[|=]") then return false end
    local _, last = list:find("|" .. text .. "=", 1, true)
    if not last then return false end
    local reading = item.comment
    local start = last + (list:byte(last + 1) == 43 and 2 or 1)
    if list:sub(start, list:find("|", start, true) - 1) ~= reading then return false end
    -- The native preedit provides actual segment boundaries. Each typed
    -- part must be the full syllable, the initial, or its zh/ch/sh onset.
    local parts = item.preedit:gmatch("[a-z]+")
    local pos, count, spelled, short = 1, 0, 0, false
    for syllable in reading:gmatch("[a-z]+") do
        local part = parts()
        if not part or raw:sub(pos, pos + #part - 1) ~= part then return false end
        if part == syllable then
            if #part > 1 then spelled = spelled + 1 end
        elseif part == syllable:sub(1, 1) or part == syllable:match("^([zcs]h)") then
            short = true
        else
            return false
        end
        pos = pos + #part
        if raw:sub(pos, pos) == "'" then pos = pos + 1 end
        count = count + 1
    end
    -- With four letters' worth of initials, one expanded syllable alone
    -- still competes with common conversation. Require two for first place.
    return count >= 4 and count <= 8 and spelled > 0 and short and count == utf8.len(text)
        and not parts() and pos == #raw + 1,
        list:byte(last + 1) == 43 and (count >= 5 or spelled >= 2)
end

local function eligible(ctx, seg)
    local code = ctx.input
    if #code >= 5 and code:find("[aeiouv]") then return hybrid_code(ctx, seg) end
    if #code < 4 or #code > 8 or not seg or seg.start ~= 0 or seg._end ~= #code
        or not seg:has_tag("abc") or ctx.caret_pos ~= #code then return end
    local group = keys[code:sub(1, 2)]
    if not group or not code:match("^[bcdfghjklmnpqrstvwxyz]+$") then return end
    local _, last = group:find("|" .. code .. "=", 1, true)
    if not last or ctx:get_option("ascii_mode") or ctx:get_option("traditionalization")
        or ctx:get_option("_suishen_private") or ctx:get_option("_suishen_disable_sentence_alternatives") then return end
    return code, group:sub(last + 1, group:find("|", last, true) - 1)
end

function M.init(env)
    local schema = env.engine.schema
    env.enabled = schema.schema_id == "rime_ice" and (schema.config:get_int("menu/page_size") or 7) == 7
end

function M.fini(env)
    env.hybrid = nil
    if env.alt then env.alt:disconnect() end
end

function M.tags_match(seg, env)
    return env.enabled and eligible(env.engine.context, seg) ~= nil
end

local function lookup(env, seg, code)
    if not env.alt then
        env.alt = Component.ScriptTranslator(env.engine, "suishen_public_initials", "script_translator")
    end
    if not env.alt then return end
    return env.alt:query(code, seg)
end

local function native(env, seg, code, term)
    local matches = lookup(env, seg, code)
    if not matches then return end
    local checked = 0
    for item in matches:iter() do
        if item._end < #code or checked >= 32 then break end
        checked = checked + 1
        if item.type == "phrase" and item.start == 0 and item._end == #code
            and item.text == term and utf8.len(term) == #code
            and item.preedit:gsub("[' ]", "") == code
            and item.comment:gsub("([a-z])[a-z]* *", "%1") == code then
            local label = env.engine.context:get_option("_suishen_hide_origin") and "" or "\31dictionary"
            return ShadowCandidate(item, item.type, term, label)
        end
    end
end

local function partial(item, size)
    if not item or item.start ~= 0 or item._end <= 0 or item._end >= size
        or item.type ~= "phrase" or utf8.len(item.text) >= size then return false end
    local real = item:get_genuine()
    if real.type ~= "phrase" or real.text ~= item.text then return false end
    for _, cp in utf8.codes(item.text) do
        if cp < 0x4e00 or cp > 0x9fff then return false end
    end
    return true
end

-- Negative-only filter. All permitted full/short/zh/ch/sh paths are marked
-- by script/pack-hybrid.py. A hit is never a word or a ranking decision:
-- matching_reading and the native translator remain the authorities.
local masks = {1, 2, 4, 8, 16, 32, 64, 128}
local function possible(env, raw)
    if env.hybrid == nil then
        env.hybrid = false
        if public.hybrid_edition then
            local f = io.open(rime_api.get_user_data_dir().."/lua/suishen_data/hybrid.syh","rb")
            if f then
                local data = f:read(1048597)
                f:close()
                if data and #data == 1048596 and data:sub(1,20) == "SYH1"..public.hybrid_edition then
                    env.hybrid = data
                end
            end
        end
    end
    if not env.hybrid then return true end -- incomplete or older installation
    local a,b = 0,0
    for i=1,#raw do
        local c = raw:byte(i)
        if c ~= 39 then -- native syllable separators
            a,b = (a*131+c)%8388593,(b*257+c)%8388593
        end
    end
    for i=1,5 do
        local byte = env.hybrid:byte(21+math.floor(a/8))
        if math.floor(byte/masks[1+a%8])%2 == 0 then return false end
        a = (a+b)%8388593
    end
    return true
end

local function hybrid_phrase(env, seg, raw)
    if not possible(env,raw) then return end
    local hits = lookup(env, seg, raw)
    if not hits then return end
    local checked, match, unambiguous, truncated = 0, nil, false, false
    for item in hits:iter() do
        if item._end < #raw then break end
        if checked >= 24 then truncated = true break end
        checked = checked + 1
        local valid, unique = matching_reading(item, raw)
        if valid then
            if match and match.text ~= item.text then return end
            match, unambiguous = item, unique
        end
    end
    if match then
        local label = env.engine.context:get_option("_suishen_hide_origin") and "" or "\31dictionary"
        local letters = #raw - select(2, raw:gsub("'", ""))
        local strong = unambiguous and not truncated and letters >= utf8.len(match.text) + 2
        return ShadowCandidate(match, match.type, match.text, label), strong
    end
end

-- A generated sentence is a fallback. Only prefer the registered reading
-- when the complete competitors are all generated sentences. A completion,
-- native phrase, personal entry or mixed candidate keeps the original order.
local function generated(item, size)
    if item.type ~= "sentence" or item.start ~= 0 or item._end ~= size then return false end
    local original = item:get_genuine()
    if original.type ~= "sentence" or original.text ~= item.text then return false end
    for _, cp in utf8.codes(item.text) do
        if cp < 0x4e00 or cp > 0x9fff then return false end
    end
    return true
end

-- A learned sentence can have separate initials where the native search
-- picked a two-letter onset. Inspect one explicit split in that case only.
local function learned_split(env, raw)
    if raw:find("'", 1, true) then return end
    local index = raw:find("[zcs]h[bcdfghjklmnpqrstvwxyz]") or raw:find("[zcs]h$")
    if not index or raw:find("[zcs]h", index + 2) then return end
    local code = raw:sub(1, index) .. "'" .. raw:sub(index + 1)
    local reader = Component.ScriptTranslator(env.engine, "translator", "script_translator")
    if not reader then return end
    local ok, found = pcall(function()
        local seg = Segment(0, #code)
        seg.tags = Set({"abc"})
        local result = reader:query(code, seg)
        if not result then return end
        for item in result:iter() do
            local entry = item:get_genuine()
            if entry.type ~= "user_phrase" or item.text ~= entry.text
                or item.start ~= 0 or item._end ~= #code or entry._end ~= #code then return end
            local preedit = item.preedit
            if preedit:gsub("[' ]", "") ~= raw or not preedit:find("[zcs]'h") then return end
            for _, cp in utf8.codes(entry.text) do
                if cp < 0x4e00 or cp > 0x9fff then return end
            end
            local phrase = entry:to_phrase()
            local count = phrase and phrase.entry.commit_count or 0
            if count < 1 then return end
            local label = env.engine.context:get_option("_suishen_hide_origin") and "" or "\31user:" .. count
            -- The probe used an extra delimiter. Keep the learned dictionary
            -- entry, but account for only the user's actual keys on commit.
            entry._end = #raw
            entry.preedit = preedit:gsub("'", " ")
            if entry._end ~= #raw or entry.preedit:find("'", 1, true) then return end
            return ShadowCandidate(entry, "user_phrase", entry.text, label)
        end
    end)
    reader:disconnect()
    if ok then return found end
end

local function offer(input, candidate, size, strong, env)
    local advance, stream = input:iter()
    local page = {}
    -- Insert after the last protected slot by default. If eligible, move
    -- within the consecutive generated prefix only. Keep the whole menu.
    local keep, sentences = 1, 0
    for rank = 1, 7 do
        local item = advance(stream)
        if not item then break end
        page[rank] = item
        if item.text == candidate.text or item.type:find("^user_")
            or item:get_genuine().type:find("^user_") or item.text:find("[A-Za-z0-9]") then
            for _, buffered in ipairs(page) do yield(buffered) end
            for other in advance, stream do yield(other) end
            return
        end
        if not partial(item, size) then
            keep = rank
            if strong and rank == sentences + 1 and generated(item, size) then
                sentences = rank
            else
                strong = false
            end
        end
    end
    local prefer = strong and sentences > 0 and sentences < 7
    local personal = prefer and learned_split(env, env.engine.context.input)
    if personal and personal.text ~= candidate.text then yield(personal) end
    if prefer then yield(candidate) end
    for rank, item in ipairs(page) do
        if not personal or item._end ~= size or item.text ~= personal.text then yield(item) end
        if not prefer and rank == keep then yield(candidate) end
    end
    if #page == 0 then yield(candidate) end
    for item in advance, stream do
        local same_span = item.start == 0 and item._end == size
        local seen = same_span and ((item.text == candidate.text and item:get_genuine().type == "phrase")
            or (personal and item.text == personal.text))
        if not seen then yield(item) end
    end
end

-- Keep every completion at the same rank. Only move within the slots
-- occupied by partial words and generated sentences after the final
-- complete word. No dictionary weights, comments or spans are rewritten.
local function reorder(items, code, term, extra, learned)
    local size = #code
    local last = partial(items[7], size) and 7 or 8
    if last == 7 then items[8] = items[7] end
    items[last] = extra
    if learned then return end
    local supported = size >= 5
    local dest = last
    for i = last - 1, 1, -1 do
        local item = items[i]
        local genuine = item:get_genuine()
        if item.type ~= genuine.type or item.text ~= genuine.text or item.start ~= 0 then break end
        if item.type == "completion" and item._end == size and utf8.len(item.text) > size then
            -- Evidence for a short word, but never displace this completion.
            if item.text:sub(1, #term) == term then supported = true end
        elseif partial(item, size) or
            (item.type == "sentence" and item._end == size and utf8.len(item.text) == size) then
            -- Do not replace the default if this could be the start of a
            -- longer dictionary word, even if that word is beyond page one.
            if i == 1 and (not supported or item.type ~= "sentence" or shares_longer_word(code)) then break end
            items[dest] = item
            dest = i
        else
            break
        end
    end
    items[dest] = extra
end

function M.func(input, env)
    local ctx = env.engine.context
    local seg = ctx.composition:back()
    local code, term = eligible(ctx, seg)
    if code and not term and env.enabled then
        local match, strong = hybrid_phrase(env, seg, code)
        if match then return offer(input, match, #code, strong, env) end
    end
    if not term or not env.enabled then
        for item in input:iter() do yield(item) end
        return
    end

    local step, stream = input:iter()
    local items, seen = {}, {}
    local learned, skip = false, false
    -- Rime's upstream uniquifier cannot see prefetched candidates before
    -- they are yielded. Track this page explicitly across the stream.
    local page_size = 7
    while #items < page_size do
        local item = step(stream)
        if not item then
            for _, buffered in ipairs(items) do yield(buffered) end
            return
        end
        if not seen[item.text] then
            items[#items+1] = item
            seen[item.text] = true
            if item.text == term or item.text:find("[A-Za-z0-9]") then
                skip = true
                break
            end
            learned = learned or item.type:find("^user_") or item:get_genuine().type:find("^user_")
        end
    end
    if not skip and #items == page_size then
        local extra = native(env, seg, code, term)
        if extra then
            reorder(items, code, term, extra, learned)
            seen[term] = true
        end
    end
    for _, item in ipairs(items) do yield(item) end
    for item in step, stream do
        if not seen[item.text] then yield(item) end
    end
end
return M
