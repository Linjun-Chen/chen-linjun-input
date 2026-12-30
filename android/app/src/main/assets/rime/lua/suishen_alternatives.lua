-- SPDX-License-Identifier: GPL-3.0-or-later
-- Tap-only alternatives. No user history, reordering, or silent replacement.
local M = {}

-- First byte: offset starting at A. Lowercase inserts, uppercase
-- consumes a letter. '-' drops it, '~' swaps the following pair.
local function edit(raw, code)
    local letter, op = code:sub(1,1), code:sub(2)
    local p = letter:upper():byte() - 64
    local left = raw:sub(1,p-1)
    if op == "-" then return left..raw:sub(p+1) end
    if op == "~" then return left..raw:sub(p+1,p+1)..raw:sub(p,p)..raw:sub(p+2) end
    return left..op..raw:sub(letter:byte() >= 97 and p or p+1)
end

local function eligible(raw, ctx, schema, segment)
    if not schema or schema.schema_id ~= "melt_eng" or ctx.caret_pos ~= #raw
        or ctx:get_option("_suishen_private") or ctx:get_option("ascii_mode")
        or ctx:get_option("_suishen_disable_english_correction")
        or ctx:get_option("_suishen_disable_lexicon")
        or (schema.config:get_int("menu/page_size") or 7) ~= 7 then return false end
    local seg = segment or ctx.composition:back()
    return seg and seg.start == 0 and seg._end == #raw and seg:has_tag("abc")
end

local function find(raw)
    local block = require("suishen_edits")[raw:sub(1,3)]
    if not block then return end
    local _, pos = block:find("|"..raw:sub(4)..":", 1, true)
    if pos then return block, pos end
end

-- A translation with no results can stop before reaching the surface filter.
-- Reuse the invisible form marker only for keys with a verified alternative.
function M.opens(raw, ctx, schema, segment)
    return eligible(raw, ctx, schema, segment) and find(raw) ~= nil
end

local function whole(raw, kind, word, comment)
    local c = Candidate(kind, 0, #raw, word, comment or "")
    c.preedit = raw
    return c
end

function M.sink(raw, ctx, schema, output)
    if not eligible(raw, ctx, schema) then return end
    local seen, n, skip, literal = {}, 0, false, false
    local doubled = raw:sub(-1) == raw:sub(-2,-2)
    return function(c)
        if c then
            n = n+1
            if n == 1 then literal = c.text == raw and c.start == 0 and c._end == #raw end
            if n < 7 and not skip then
                local original = c:get_genuine()
                skip = not original or c.type:match("^user") or original.type:match("^user")
                seen[c.text:lower()] = true
                -- A dictionary prefix can look identical to the correction.
                -- Change only its tap span, never the first or a learned choice.
                if not skip and doubled and n > 1 and c.start == 0 and c._end == #raw-1
                    and c.text == raw:sub(1,-2) then
                    -- An exact public dictionary span is already evidence of
                    -- the displayed word. Do not require a second index entry.
                    local kind = original.type
                    if kind == "table" or kind == "phrase" or kind == "completion" or kind == "idiom" then
                        output(whole(raw,"suishen_tap_spelling",c.text,c.comment))
                        return
                    end
                    local block, pos = find(raw)
                    if block then
                        for j=pos+1,pos+3,2 do
                            if block:byte(j) == 124 then break end
                            if edit(raw,block:sub(j,j+1)) == c.text then
                                output(whole(raw,"suishen_tap_spelling",c.text,c.comment))
                                return
                            end
                        end
                    end
                end
            end
            output(c)
            return
        end
        if skip or n >= 7 then return end
        local block, pos = find(raw)
        if not block then
            if literal and #raw >= 6 and #raw <= 17 and raw:match("^[a-z]+$") then
                local word=require("suishen_typo").repeat_word(raw,ctx,schema)
                if word and not seen[word] then
                    output(whole(raw,"suishen_tap_spelling",word))
                end
            end
            return
        end
        if n == 0 then
            -- Keep Space literal even on an otherwise empty page.
            output(whole(raw,"suishen_literal",raw))
            n = 1
        end
        for j=pos+1,pos+3,2 do
            if n >= 7 or block:byte(j) == 124 then break end
            local word = edit(raw, block:sub(j,j+1))
            if not seen[word] then
                output(whole(raw,"suishen_tap_spelling",word))
                n = n+1
            end
        end
    end
end
return M
