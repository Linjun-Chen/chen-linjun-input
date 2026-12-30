-- SPDX-License-Identifier: GPL-3.0-or-later
local chinese = require("suishen_inline_mixed")
local tag = "suishen_numeric_mixed"
local noop, accepted, rejected = 2, 1, 0

-- Lowercase Pinyin can precede or follow a Latin code. At least one
-- uppercase letter before the first digit makes the boundary explicit.
local function spans(input)
    return input:match("^([a-z']*)([A-Z][A-Za-z]*[0-9][A-Z0-9]*)([a-z']*)$")
end

local function process(key, env)
    local digit = key.keycode
    -- Private, non-printing Rime release. No ordinary key or digit can enter here.
    -- The app never forwards this synthetic event to an input connection.
    if digit == 0xffffff and key:release() then
        local rank = (key.modifier - 0x40000000) // 16
        local scheme = env.engine.schema.schema_id
        if key.modifier ~= 0x40000000 + rank * 16 then return noop end
        if rank >= 1 and rank <= 4 and scheme == "rime_ice" then
            require("suishen_whole_initials").send(env.engine.context, rank)
            return accepted
        elseif rank >= 10 and rank <= 15 and (scheme == "rime_ice" or scheme == "double_pinyin_flypy") then
            require("suishen_local_choice").send(env.engine.context, rank - 8)
            return accepted
        end
    end
    if digit < 48 or digit > 57 then return noop end
    -- Quick Symbols sends Control+Mod3 through Rime without editor fallback.
    -- This internal event must never act as a candidate-selection shortcut.
    local panel = key.modifier == 0x24
    if not panel and key.modifier ~= 0 and not (key.modifier == 2 and key:caps()) then return noop end
    local ctx = env.engine.context
    local raw = ctx.input
    local segment = ctx.composition:back()
    if not ctx:get_option("ascii_mode") and segment and ctx.caret_pos == #raw
        and segment._end == #raw and (segment:has_tag("abc") or segment:has_tag(tag)) then
        local character = string.char(digit)
        if spans(raw:sub(segment.start + 1) .. character) then
            ctx:push_input(character)
            return accepted
        end
    end
    return panel and rejected or noop
end

local function segment_input(segmentation)
    local first = segmentation:get_current_start_position()
    local input = segmentation.input
    if not spans(input:sub(first + 1)) then return true end
    -- Keep complete upstream matches, but allow an existing partial segment to grow.
    local current = segmentation:back()
    if current and current._end == #input and not current:has_tag("abc")
        and not current:has_tag("raw") and not current:has_tag(tag) then return true end
    local segment = Segment(first, #input)
    segment.tags = Set({tag})
    if not segmentation:add_segment(segment) then return true end
    return false
end

local function init(env)
    env.translator = Component.ScriptTranslator(env.engine, "suishen_mixed_span", "script_translator")
    env.full = env.engine.schema.schema_id == "rime_ice"
end

local function translate(input, segment, env)
    if not segment:has_tag(tag) then return end
    local prefix, token, suffix = spans(input)
    local function read(code)
        code = code:gsub("^'+", ""):gsub("'+$", "")
        if code == "" then return "" end
        if #code > 64 then return end
        return env.translator and chinese.read_chinese(env.translator, code, env.full)
    end

    local left, right = read(prefix), read(suffix)
    local suffix_code = suffix:gsub("^'+", ""):gsub("'+$", "")
    local preferred
    if suffix_code == (env.full and "zhi" or "vi") and token:match("^[AB][0-9]$") then
        preferred = "纸"
    elseif suffix_code == (env.full and "jiekou" or "jpkz") then
        preferred = "接口"
    end
    local function suggest(text)
        local candidate = Candidate(tag, segment.start, segment._end, text, "")
        candidate.preedit = input
        yield(candidate)
    end

    if left and right then
        local start = (left ~= "" and left .. " " or "") .. token
        if preferred and preferred ~= right then suggest(start .. " " .. preferred) end
        local mixed = start .. (right ~= "" and " " .. right or "")
        if mixed ~= input then suggest(mixed) end
    end
    -- Preserve every keystroke even when a surrounding syllable is incomplete.
    suggest(input)
end

return {
    processor = process,
    segmentor = segment_input,
    translator = {init = init, func = translate},
}
