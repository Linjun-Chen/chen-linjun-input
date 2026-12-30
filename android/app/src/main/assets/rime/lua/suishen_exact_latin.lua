-- SPDX-License-Identifier: GPL-3.0-or-later
-- Only complete multi-word spellings in the public tables. No inference
-- from the current editor, initials, punctuation, or an unfinished suffix.
local M = {}
function M.multi(word)
    return word:match("^[A-Za-z]+ [A-Za-z ]*[A-Za-z]$") and not word:find("  ",1,true)
end

local function examine(c, raw, word)
    local g = c:get_genuine()
    if not g or c.start ~= 0 or c._end <= 0 or g.start ~= 0 or g._end ~= c._end
        or c.text ~= g.text or c.type ~= g.type then return end
    if c._end == #raw and c.text == word then
        if c.type == "table" or c.type == "phrase" or c.type == "sentence"
            or c.type == "suishen_lexicon" then return "exact" end
    elseif c._end < #raw and (c.type == "phrase" or c.type == "sentence")
        and #c.text > 0 and c.text:gsub("[\228-\233][\128-\191][\128-\191]", "") == "" then
        return "partial"
    end
end

-- Check the original page, including its final slot *before* a suggestion
-- takes that slot. Replay the same objects so selection and learning survive.
function M.inspect(input, ctx, raw, word, size)
    local seg = ctx.composition:back()
    if #raw < 10 or word:lower():gsub(" ","") ~= raw
        or not seg or (seg.selected_index or 0) ~= 0 or size < 5 or size > 9
        or not ctx:get_option("_suishen_mixed_first")
        or ctx:get_option("_suishen_disable_mixed_exact")
        or ctx:get_option("_suishen_disable_latin_rank")
        or ctx:get_option("_suishen_disable_english_completion") then return input, false end
    local page, safe, found, pos = {}, true, false, nil
    local step, state, last = input:iter()
    for c in step, state, last do
        page[#page+1] = c
        last = c
        local kind = examine(c, raw, word)
        if c.start == 0 and c._end == #raw and c.text == word then found = true end
        if kind == "exact" and not pos then pos = #page
        elseif kind ~= "partial" then safe = false end
        if #page == size then break end
    end
    if safe and pos and pos > 1 then table.insert(page, 1, table.remove(page, pos)) end
    local i = 0
    local function next_item()
        i = i + 1
        if i <= #page then return page[i] end
        if #page == size then
            last = step(state, last)
            return last
        end
    end
    local defer = not safe and #page == size and examine(page[size],raw,word) ~= "partial"
    return {iter=function() return next_item end}, safe, found, defer
end

return M
