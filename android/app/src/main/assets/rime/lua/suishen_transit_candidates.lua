-- SPDX-License-Identifier: GPL-3.0-or-later
local M = {}
local station_suffix = "站"
local dictionary = "/cn_dicts/suishen_transit_zouzou.dict.yaml"

function M.init(env)
    env.page_size = env.engine.schema.config:get_int("menu/page_size") or 7
end

local function shortened(raw)
    return #raw >= 3 and raw:match("^[a-z]+$") and raw:match("zh?$")
end

function M.tags_match(_, env)
    return shortened(env.engine.context.input)
end

local function eligible(ctx, raw, width)
    if not shortened(raw) or (width ~= 7 and width ~= 9) or ctx.caret_pos ~= #raw
        or ctx:get_option("ascii_mode") or ctx:get_option("traditionalization")
        or ctx:get_option("_suishen_private") then return false end
    local segment = ctx.composition:back()
    return segment and segment.start == 0 and segment._end == #raw and segment:has_tag("abc")
end

local function imported_stations(env)
    if env.imported_stations then return env.imported_stations end
    local file = io.open(rime_api.get_user_data_dir() .. dictionary, "r")
    local names = {}
    if file then
        for line in file:lines() do
            local text = line:match("^([^\t]+)\t")
            if text and text:sub(-#station_suffix) == station_suffix then names[text] = true end
        end
        file:close()
    end
    env.imported_stations = names
    return names
end

local function dictionary_phrase(candidate, raw)
    local native = candidate:get_genuine()
    return (native.type == "phrase" or native.type == "completion")
        and native.start == 0 and native._end == #raw and native.text == candidate.text
end

local function station(candidate, raw)
    return candidate.text:sub(-#station_suffix) == station_suffix and dictionary_phrase(candidate, raw)
end

function M.func(input, env)
    local ctx = env.engine.context
    local raw, width = ctx.input, env.page_size
    local advance, stream = input:iter()
    if not eligible(ctx, raw, width) then
        for candidate in advance, stream do yield(candidate) end
        return
    end

    local page = {}
    local has_existing_station, defer = false, nil
    for rank = 1, width do
        local candidate = advance(stream)
        if not candidate then break end
        page[rank] = candidate
        if station(candidate, raw) then
            if not imported_stations(env)[candidate.text] then
                has_existing_station = true
            elseif rank > 1 and has_existing_station and not defer then
                defer = rank
            end
        end
    end

    local following
    if #page == width and defer then following = advance(stream) end
    local swap = following and not station(following, raw) and dictionary_phrase(following, raw)
    for rank, candidate in ipairs(page) do
        if not swap or rank ~= defer then yield(candidate) end
    end
    if following then yield(following) end
    if swap then yield(page[defer]) end
    for candidate in advance, stream do yield(candidate) end
end

return M
