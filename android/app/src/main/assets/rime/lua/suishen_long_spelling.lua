-- SPDX-License-Identifier: GPL-3.0-or-later
-- Three or more completed sounds. Every indexed spelling has exactly one
-- vowel run and starts with a consonant. Count paths up to two, memoizing
-- dead ends and conflicts too. All scratch state belongs to this request.
local M = {}
function M.parse(raw, expected)
    if #raw < 8 or #raw > 48 or not raw:match("^[a-z]+$") then return end
    local _, runs = raw:gsub("[aeiou]+", "")
    if runs < 3 or runs > 8 then return end
    local sounds = require("suishen_readings")
    local memo, hop = {}, {}
    local function paths(at, left)
        local remain = #raw + 1 - at
        if left == 0 then return remain == 0 and 1 or 0 end
        if remain < left or remain > left * 6 then return 0 end
        local key = 9 * at + left
        if memo[key] then return memo[key] end
        local count = 0
        if raw:sub(at, at):match("[bcdfghjklmnpqrstvwxyz]") then
            for last = at, math.min(at + 5, #raw + 1 - left) do
                if last == at or sounds[raw:sub(at, last)] then
                    local found = paths(last + 1, left - 1)
                    if found > 0 then
                        count = count + found
                        if count > 1 then count = 2; break end
                        hop[key] = last
                    end
                end
            end
        end
        memo[key] = count
        return count
    end
    -- A complete spelling supplies its own length, even if the native
    -- segmentation incorrectly split a syllable. Mixed input needs a length.
    local size = runs
    if runs < 5 or paths(1, runs) == 0 then
        if not expected or expected < 5 or expected > 8 or expected <= runs then return end
        size = expected
    end
    if paths(1, size) ~= 1 then return end
    local code, pin, at = "", {}, 1
    for i = 1, size do
        local last = hop[9 * at + size + 1 - i]
        code = code .. raw:sub(at, at)
        if last > at then pin[i] = sounds[raw:sub(at, last)] end
        at = last + 1
    end
    if not code:find("[zcs]h") then return code, pin, runs end
end

function M.rank(code, pin, runs)
    local full = runs == #code
    local guess, gap, cost = require("suishen_compose").rank(code, pin, nil, full)
    if not guess or not require("suishen_constrained").matches(guess, code, pin) then return end
    if full then
        if gap == nil then
            if cost <= 190 * (#code + 1) then return guess end
        elseif gap >= 160 and cost <= 220 * (#code + 1) then return guess end
    elseif gap and gap >= 240 and cost <= 140 * (#code + 1) then
        return guess
    end
end
return M
