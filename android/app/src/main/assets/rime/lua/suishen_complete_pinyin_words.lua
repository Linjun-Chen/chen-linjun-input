-- SPDX-License-Identifier: GPL-3.0-or-later
local M = {}
local search_limit = 16

local function fuzzy_key(syllable)
    return syllable:gsub("^([zcs])h", "%1"):gsub("ing$", "in")
end

local function shortened_nasal(typed, canonical)
    return typed:sub(-2) == "in" and typed .. "g" == canonical
end

local function reading(candidate, raw)
    local native = candidate:get_genuine()
    if native.type ~= "phrase" or native.start ~= 0 or native._end ~= #raw
        or utf8.len(candidate.text) ~= 2 then return end

    -- The full-Pinyin translator includes canonical syllables in its native comment.
    local canonical = native.comment:match("^［([a-z ]+)］$") or native.comment:match("^%[([a-z ]+)%]$")
    if not canonical then return end
    local first, second = native.preedit:match("^([a-z]+)[ ']+([a-z]+)$")
    local expected_first, expected_second = canonical:match("^([a-z]+) ([a-z]+)$")
    if not first or not expected_first or first .. second ~= raw then return end
    if first == expected_first and second == expected_second then return canonical, true end
    if (first == expected_first and shortened_nasal(second, expected_second))
        or (second == expected_second and shortened_nasal(first, expected_first)) then
        return canonical, false, true
    end
    if fuzzy_key(first) == fuzzy_key(expected_first) and fuzzy_key(second) == fuzzy_key(expected_second) then
        return canonical, false
    end
end

-- Change the order only when the translator attests both pronunciations.
-- No synthetic candidates, segment rewrites, learning or text insertion here.
local saved = require("suishen_shortcuts")

local function contrast(typed, sound)
    if typed:sub(-2) == "in" and typed .. "g" == sound then return true end
    if sound:sub(-2) == "in" and sound .. "g" == typed then return true end
    if typed:match("^[zcs]h") and typed:sub(1,1) .. typed:sub(3) == sound then return true end
    if sound:match("^[zcs]h") and sound:sub(1,1) .. sound:sub(3) == typed then return true end
    return false
end

local function longReading(c, raw, width)
    if c.type ~= "phrase" or c.start ~= 0 or c._end ~= #raw or #c.text ~= width * 3 then return end
    local item = c:get_genuine()
    if item.type ~= "phrase" or item.text ~= c.text or item.start ~= 0 or item._end ~= #raw then return end
    local sound = item.comment:match("^［([a-z ]+)］$") or item.comment:match("^%[([a-z ]+)%]$")
    if not sound then return end
    local typed = item.preedit:gsub("'", " ")
    if typed:gsub(" ", "") ~= raw then return end
    local pieces = typed:gmatch("[a-z]+")
    local different, count = 0, 0
    for syllable in sound:gmatch("[a-z]+") do
        count = count + 1
        local key = pieces()
        if not key or #key < 2 then return end
        if syllable ~= key then
            if different > 0 or not contrast(key, syllable) then return end
            different = 1
        end
    end
    if count == width and not pieces() then return different, typed end
end

local function exactFirst(first, raw, seg, env, advance, stream)
    if #raw < 6 or first.type ~= "phrase" or #first.text < 9 or #first.text > 15
        or (seg.selected_index or 0) ~= 0 or env.engine.schema.schema_id ~= "rime_ice" then return false end
    local width = utf8.len(first.text)
    if not width or width < 3 or width > 5 then return false end
    local ctx = env.engine.context
    if ctx:get_option("_suishen_keep_fuzzy_order") or ctx:get_option("suishen_addresses")
        or ctx:get_option("_suishen_disable_lexicon") then return false end
    local diff, spelling = longReading(first, raw, width)
    if diff ~= 1 then return false end
    if saved.allowed(ctx, "_suishen_full_shortcuts") then
        local hits = saved.lookup(env, ctx, raw, seg)
        if hits and not hits.exhausted then
            for hit in hits:iter() do
                if hit.start == 0 and hit._end == #raw then return false end
            end
        end
    end
    local held = {first}
    for rank = 2, 5 do
        local candidate = advance(stream)
        if not candidate then break end
        local delta, letters = longReading(candidate, raw, width)
        if letters == spelling and delta == 0 and candidate.text ~= first.text then
            yield(candidate)
            break
        end
        held[#held + 1] = candidate
        if letters ~= spelling or delta ~= 1 or candidate.text == first.text then break end
    end
    for _, candidate in ipairs(held) do yield(candidate) end
    return true
end

function M.fini(env)
    saved.fini(env)
end

function M.init(env)
    env.page_size = env.engine.schema.config:get_int("menu/page_size") or 7
end

-- Skip the coroutine for unrelated keys. Recheck the live composition in func.
function M.tags_match(_, env)
    local raw = env.engine.context.input
    return #raw >= 4 and #raw <= 24 and (raw:find("[zcs]") or raw:find("in", 1, true)) ~= nil
end

function M.func(input, env)
    local ctx = env.engine.context
    local raw = ctx.input
    local segment = ctx.composition:back()
    local next_candidate, stream = input:iter()
    local page_size = env.page_size
    if (page_size ~= 5 and page_size ~= 7 and page_size ~= 9) or #raw < 4 or #raw > 24 or not raw:match("^[a-z]+$")
        or not (raw:find("[zcs]") or raw:find("in", 1, true))
        or ctx.caret_pos ~= #raw or not segment or segment.start ~= 0 or segment._end ~= #raw
        or not segment:has_tag("abc") or ctx:get_option("ascii_mode") or ctx:get_option("traditionalization")
        or ctx:get_option("_suishen_private") then
        for candidate in next_candidate, stream do yield(candidate) end
        return
    end

    local first = next_candidate(stream)
    if not first then return end
    if exactFirst(first, raw, segment, env, next_candidate, stream) then
        for candidate in next_candidate, stream do yield(candidate) end
        return
    end
    yield(first)
    if page_size == 5 or #raw > 12 then
        for candidate in next_candidate, stream do yield(candidate) end
        return
    end
    local first_spelling, first_is_exact, shortened = reading(first, raw)
    if not first_is_exact and not shortened then
        for candidate in next_candidate, stream do yield(candidate) end
        return
    end

    local rank, fuzzy_counts, has_exact = 1, {}, first_is_exact
    if not first_is_exact then fuzzy_counts[first_spelling] = 1 end
    for candidate in next_candidate, stream do
        rank = rank + 1
        local spelling, exact = reading(candidate, raw)
        if rank == page_size then
            -- Preserve the earlier positions and keep candidates for the fuzzy reading.
            -- If an "ing" reading occupies all but one slot for a typed "in",
            -- give the final slot to an exact match that was just off the page.
            local following = {}
            local count = fuzzy_counts[spelling] or 0
            local crowded = not first_is_exact and spelling == first_spelling
                and has_exact and count == page_size - 2
            local limit = first_is_exact and search_limit or page_size + 1
            if spelling and not exact and ((first_is_exact and count > 0) or crowded) then
                for later in next_candidate, stream do
                    local later_spelling, later_is_exact = reading(later, raw)
                    if later_is_exact then
                        yield(later)
                        break
                    end
                    following[#following + 1] = later
                    if not later_spelling or rank + #following == limit then break end
                end
            end
            yield(candidate)
            for _, later in ipairs(following) do yield(later) end
            break
        end
        if exact then
            has_exact = true
        elseif spelling then
            fuzzy_counts[spelling] = (fuzzy_counts[spelling] or 0) + 1
        end
        yield(candidate)
    end
    for candidate in next_candidate, stream do yield(candidate) end
end

return M
