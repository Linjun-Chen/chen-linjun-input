-- SPDX-License-Identifier: GPL-3.0-or-later
-- A mixed spelling can recover an optional whole sentence. Reuse the
-- initials translator without editing its segment or learning a rejected path.
local M = {}
function M.accept(ctx, schema)
    if schema.schema_id ~= "rime_ice" then return false end
    local raw = ctx.input
    if #raw < 6 or #raw > 48 or ctx.caret_pos ~= #raw
        or not raw:find("[aeiou]") or not raw:match("^[a-z]+$") then return false end
    for _, name in ipairs({"ascii_mode", "traditionalization", "_suishen_private",
                           "_suishen_disable_sentence_alternatives"}) do
        if ctx:get_option(name) then return false end
    end
    local seg = ctx.composition:back()
    return seg and seg.start == 0 and seg._end == #raw and seg:has_tag("abc")
end

local function safe(item, finish)
    if item.start ~= 0 then return false end
    if item.type == "sentence" then
        if item._end ~= finish then return false end
    elseif item.type == "phrase" then
        if item._end >= finish or utf8.len(item.text) > 4 then return false end
    else
        return false
    end
    local base = item:get_genuine()
    if not base or base.type ~= item.type or item.text ~= base.text
        or base.start ~= 0 or base._end ~= item._end then return false end
    for _, cp in utf8.codes(item.text) do
        if cp < 0x4e00 or cp > 0x9fff then return false end
    end
    return true
end

local function propose(env, code, pin)
    local check = require("suishen_constrained")
    local segment = Segment(0, #code)
    segment.tags = Set({"abc"})
    local stream = env.lookup:query(code, segment)
    local exact
    if stream then
        for item in stream:iter() do
            if item.start == 0 and item._end == #code and check.matches(item.text, code, pin) then
                exact = item.text
                break
            end
        end
    end
    if exact then
        local row = require("suishen_dialogue_evidence").levels[code:sub(1, 2)]
        if row and row:find("|" .. code:sub(3) .. "[123]|") then return exact end
        if require("suishen_dialogue_heads")[code] then return exact end
    end
    local ranked = check.rank(code, pin)
    if exact and ranked ~= exact then return end
    return ranked
end

local function position(page, guess)
    if not guess or guess:find("其他", 1, true) or guess:find("其它", 1, true) then return end
    for _, c in ipairs(page) do
        if c.text == guess then return end
    end
    -- Never demote a whole sentence. Keep the rest of the original first
    -- page in order, including the displaced prefix as the eighth choice.
    local slot = 7
    for i = 6, 2, -1 do
        if page[i].type ~= "phrase" then break end
        if i <= 3 then slot = i end
    end
    return slot
end

function M.run(input, env)
    local raw = env.engine.context.input
    local step, stream = input:iter()
    local first = step(stream)
    if not first then return end
    yield(first)
    local code, pin, runs
    if first.type == "sentence" and safe(first, #raw) then
        local length = utf8.len(first.text)
        code, pin = require("suishen_constrained").parse(raw, length)
        if not code then
            code, pin, runs = require("suishen_long_spelling").parse(raw, length)
        end
    end
    if not code then
        for item in step, stream do yield(item) end
        return
    end
    local page, ok = {first}, true
    for item in step, stream do
        page[#page + 1] = item
        if not safe(item, #raw) then ok = false; break end
        if #page == 8 then break end
    end
    local guess, slot
    if ok and #page >= 7 and page[7].type == "phrase" then
        if runs then
            guess = require("suishen_long_spelling").rank(code, pin, runs)
        else
            guess = propose(env, code, pin)
        end
        slot = position(page, guess)
    end
    for i = 2, #page do
        if i == slot then
            local extra = Candidate("suishen_spelling", 0, #raw, guess, "")
            extra.preedit = first.preedit
            yield(extra)
        end
        yield(page[i])
    end
    for item in step, stream do
        if not slot or item.text ~= guess then yield(item) end
    end
end
return M
