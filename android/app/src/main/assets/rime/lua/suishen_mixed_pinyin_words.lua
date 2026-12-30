-- SPDX-License-Identifier: GPL-3.0-or-later
local M = {}
local scan_limit = 16

local function pronunciation(candidate)
    local native = candidate:get_genuine()
    if (native.type ~= "phrase" and native.type ~= "completion")
        or candidate.text ~= native.text or candidate.text:find("[%z\1-\127]") then return end
    local reading = native.comment:match("^［([a-z ]+)］$") or native.comment:match("^%[([a-z ]+)%]$")
    if reading then return reading, native.start, native._end end
end

local function spelling_match(reading, raw)
    if reading:gsub(" ", "") == raw then return "full" end
    local positions = {[0] = false}
    for syllable in reading:gmatch("[a-z]+") do
        local next_positions = {}
        local initial = syllable:sub(1, 1)
        local onset = syllable:match("^([zcs]h)")
        for offset, has_full in pairs(positions) do
            if raw:sub(offset + 1, offset + 1) == initial then
                next_positions[offset + 1] = next_positions[offset + 1] or has_full
                if onset and raw:sub(offset + 1, offset + 2) == onset then
                    next_positions[offset + 2] = next_positions[offset + 2] or has_full
                end
            end
            local finish = offset + #syllable
            if #syllable > 1 and raw:sub(offset + 1, finish) == syllable then
                next_positions[finish] = true
            end
        end
        if not next(next_positions) then return end
        positions = next_positions
    end
    if positions[#raw] ~= nil then
        return positions[#raw] and "mixed" or "initials"
    end
end

local function eligible_code(ctx, raw, page_size)
    local segment = ctx.composition:back()
    return (page_size == 7 or page_size == 9) and #raw >= 5 and #raw <= 16
        and raw:match("^[a-z]+$") and raw:find("[aeiouv]")
        and ctx.caret_pos == #raw and segment and segment.start == 0 and segment._end == #raw
        and segment:has_tag("abc") and not ctx:get_option("ascii_mode")
        and not ctx:get_option("traditionalization") and not ctx:get_option("_suishen_private")
end

function M.init(env)
    env.page_size = env.engine.schema.config:get_int("menu/page_size") or 7
end

-- Skip the coroutine for unrelated keys. Recheck the live composition in func.
function M.tags_match(_, env)
    local raw = env.engine.context.input
    return #raw >= 5 and #raw <= 16 and raw:find("[aeiouv]") ~= nil
end

function M.func(input, env)
    local ctx = env.engine.context
    local raw, page_size = ctx.input, env.page_size
    local advance, stream = input:iter()
    if not eligible_code(ctx, raw, page_size) then
        for candidate in advance, stream do yield(candidate) end
        return
    end

    local page, readings = {}, {}
    local leading = page_size - 2
    local protected = leading
    for rank = 1, page_size do
        local candidate = advance(stream)
        if not candidate then
            for index = leading + 1, #page do yield(page[index]) end
            return
        end
        page[rank] = candidate
        local reading, start, finish = pronunciation(candidate)
        if reading then readings[reading] = true end
        if rank <= leading then
            yield(candidate)
        elseif not reading or (start == 0 and finish == #raw and spelling_match(reading, raw)) then
            protected = rank
        end
    end

    -- Only a trailing partial or fuzzy dictionary candidate can move down.
    local delayed, promoted = {}, {}
    if protected < page_size then
        for _ = page_size + 1, scan_limit do
            local candidate = advance(stream)
            if not candidate then break end
            local reading, start, finish = pronunciation(candidate)
            local length = utf8.len(candidate.text)
            if reading and not readings[reading] and start == 0 and finish == #raw
                and length and length >= 4 and length <= 8 and spelling_match(reading, raw) == "mixed" then
                readings[reading] = true
                promoted[#promoted + 1] = candidate
                if #promoted == page_size - protected then break end
            else
                delayed[#delayed + 1] = candidate
            end
        end
    end
    for rank = leading + 1, protected do yield(page[rank]) end
    for _, candidate in ipairs(promoted) do yield(candidate) end
    for rank = protected + 1, page_size do yield(page[rank]) end
    for _, candidate in ipairs(delayed) do yield(candidate) end
    for candidate in advance, stream do yield(candidate) end
end

return M
