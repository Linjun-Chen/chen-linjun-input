-- SPDX-License-Identifier: GPL-3.0-or-later
-- Resolve one or two spelled syllables among 5..8 initials. Use the
-- native sentence length to reject incompatible n/ng and zh/ch/sh splits.
-- This parser never sees or retains text from the editor.
local M = {}
function M.parse(raw, length)
    if length < 5 or length > 8 or #raw <= length or #raw > length + 10
        or not raw:match("^[a-z]+$") or not raw:find("[aeiou]") then return end
    local _, runs = raw:gsub("[aeiou]+", "")
    if runs > 2 then return end
    local sounds = require("suishen_readings")
    local key, pin, scratch, conflict = nil, nil, {}, false
    local function split(at, code, remaining)
        if conflict then return end
        local left = length - #code
        local extra = #raw - at + 1 - left
        if extra < 0 or extra > 5 * remaining then return end
        if left == 0 then
            if extra ~= 0 or remaining == 2 then return end
            if key then conflict = true; return end
            key, pin = code, {}
            for i, choices in pairs(scratch) do pin[i] = choices end
            return
        end
        local initial = raw:sub(at, at)
        if not initial:match("[bcdfghjklmnpqrstvwxyz]") then return end
        local next_code = code .. initial
        split(at + 1, next_code, remaining)
        if remaining > 0 and extra > 0 then
            for last = at + 1, at + math.min(5, extra) do
                local syllable = sounds[raw:sub(at, last)]
                if syllable then
                    scratch[#next_code] = syllable
                    split(last + 1, next_code, remaining - 1)
                    scratch[#next_code] = nil
                end
            end
        end
    end
    split(1, "", 2)
    -- An excluded zh/ch/sh reading still vetoes a competing segmentation.
    if key and not conflict and not key:find("[zcs]h") then return key, pin end
end
function M.matches(text, code, pin)
    if #text ~= 3 * #code then return false end
    for i, chars in pairs(pin) do
        if not chars:find(text:sub(i * 3 - 2, i * 3), 1, true) then return false end
    end
    return true
end
function M.rank(code, pin)
    local model = require("suishen_compose")
    local checkpoint = {}
    local text, gap, cost = model.rank(code, pin, checkpoint)
    if text and gap >= 240 and cost <= 140 * (#code + 1) then return text end
    -- Filtering can leave a single path without a measured runner-up.
    -- Reuse only a confident original prediction verified letter by letter.
    if not text then
        text, gap, cost = model.rank(code, nil, checkpoint)
        if text and gap >= 240 and cost <= 140 * (#code + 1)
            and M.matches(text, code, pin) then return text end
    end
end
return M
