-- SPDX-License-Identifier: GPL-3.0-or-later
local M = {}
local search_limit = 16

local function fuzzy_key(syllable)
    return syllable:gsub("^([zcs])h", "%1"):gsub("ing$", "in")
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
    if fuzzy_key(first) == fuzzy_key(expected_first) and fuzzy_key(second) == fuzzy_key(expected_second) then
        return canonical, false
    end
end

function M.init(env)
    env.page_size = env.engine.schema.config:get_int("menu/page_size") or 7
end

function M.func(input, env)
    local ctx = env.engine.context
    local raw = ctx.input
    local segment = ctx.composition:back()
    local next_candidate, stream = input:iter()
    local page_size = env.page_size
    if (page_size ~= 7 and page_size ~= 9) or #raw < 4 or #raw > 12 or not raw:match("^[a-z]+$")
        or not (raw:find("[zcs]") or raw:find("in", 1, true))
        or ctx.caret_pos ~= #raw or not segment or segment.start ~= 0 or segment._end ~= #raw
        or not segment:has_tag("abc") or ctx:get_option("ascii_mode") or ctx:get_option("traditionalization")
        or ctx:get_option("_suishen_private") then
        for candidate in next_candidate, stream do yield(candidate) end
        return
    end

    local first = next_candidate(stream)
    if not first then return end
    yield(first)
    local first_spelling, first_is_exact = reading(first, raw)
    if not first_spelling then
        for candidate in next_candidate, stream do yield(candidate) end
        return
    end

    local rank, seen_readings = 1, {}
    local only_fuzzy = not first_is_exact
    if only_fuzzy then seen_readings[first_spelling] = true end
    for candidate in next_candidate, stream do
        rank = rank + 1
        local spelling, exact = reading(candidate, raw)
        if rank == page_size then
            -- A fuzzy-only page can hide the typed spelling. Keep earlier positions
            -- and at least one candidate for each fuzzy reading.
            local following = {}
            if (first_is_exact or only_fuzzy) and spelling and not exact and seen_readings[spelling] then
                for later in next_candidate, stream do
                    local later_spelling, later_is_exact = reading(later, raw)
                    if later_is_exact then
                        yield(later)
                        break
                    end
                    following[#following + 1] = later
                    if not later_spelling or rank + #following == search_limit then break end
                end
            end
            yield(candidate)
            for _, later in ipairs(following) do yield(later) end
            break
        end
        if spelling and not exact then seen_readings[spelling] = true end
        only_fuzzy = only_fuzzy and spelling ~= nil and not exact
        yield(candidate)
    end
    for candidate in next_candidate, stream do yield(candidate) end
end

return M
