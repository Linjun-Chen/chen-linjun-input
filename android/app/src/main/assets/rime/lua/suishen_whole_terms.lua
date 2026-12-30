-- SPDX-License-Identifier: GPL-3.0-or-later
-- Full-Pinyin initials only. Preserve the first six choices, their spans and Space.
-- Reuse the dictionary in the word finder, with no user data in that index.
local saved = require("suishen_shortcuts")
local M = {}
local dictionary

-- A single small table covers four initials and the four ways to
-- spell out just one syllable. Only use it after other lookups miss.
local idioms

local function one_idiom(raw, page)
    if #raw < 4 or #raw > 9 then return end
    if not idioms then idioms = require("suishen_idiom_keys") end
    if page and page[7] and idioms.preserved[page[7].text] then return end
    local seen = {}
    if page then
        for _, item in ipairs(page) do seen[item.text] = true end
    end
    local result
    local extra = #raw - 4
    for at = 1, (extra == 0 and 1 or 4) do
        local letters = raw:sub(1, at) .. raw:sub(at + extra + 1)
        local group = idioms[letters:sub(1, 2)]
        if group then
            local _, start = group:find("|" .. letters:sub(3) .. "=", 1, true)
            if start then
                local block = group:sub(start + 1, group:find("|", start + 1, true) - 1)
                for a,b,c,d,w in block:gmatch("([a-z]+)%.([a-z]+)%.([a-z]+)%.([a-z]+):([^;]+);") do
                    if extra == 0 or ({a,b,c,d})[at] == raw:sub(at + 1, at + extra) then
                        if not page then return true end
                        -- Don't replace a valid reading in the last position.
                        if page[7] and page[7].text == w then return end
                        if not seen[w] then
                            -- For four initials the rows are in dictionary order.
                            -- Still scan to protect a matching seventh choice. Spelling
                            -- one syllable out always requires a unique remaining word.
                            if result and result ~= w and extra > 0 then return end
                            result = result or w
                        end
                    end
                end
            end
        end
    end
    return result
end

-- Treat zh/ch/sh as an optional two-letter initial. This table contains
-- only spelled, unambiguous readings from the bundled word lists. It
-- takes no part in ASCII, double Pinyin or a four-key abbreviation.
local retroflex
local function with_h(raw)
    if #raw < 5 or #raw > 8 or not raw:find("[zcs]h") then return end
    if not retroflex then retroflex = require("suishen_retroflex_keys") end
    local group = retroflex[raw:sub(1,3)]
    if not group then return end
    local _, at = group:find("|" .. raw:sub(4) .. "=", 1, true)
    if at then return group:sub(at+1, group:find("|", at+1, true)-1) end
end

-- One full syllable helps distinguish words with the same initials.
-- Every six bytes give four verified syllable endings and one offset
-- into an existing word list. The last byte is a help marker for Settings.
-- Neither user data nor a second copy of the words is needed.
local readings
-- Only an actual spelling shown in the finder can reserve an existing
-- last match against a generated guess. Other valid readings do not.
local function recommended(group, p, want)
    local hint = tonumber(group:sub(p+5,p+5))
    if not hint or hint < 1 or hint > 8 then return false end
    local full = (hint-1)%4+1
    for i=1,4 do
        local tail = group:sub(p+i-1,p+i-1)
        local expected
        if i == full then expected = tail
        elseif hint > 4 and readings.retroflex[tail] then expected = true end
        if want[i] ~= expected then return false end
    end
    return true
end

local function refined(raw, hintOnly)
    local n = #raw
    if n < 5 or n > 12 or not raw:find("[aeiouvng]") then return end
    if not readings then readings = require("suishen_one_syllable") end
    local key, code, ambiguous, suggested
    local want = {}
    local function lookup(short)
        local group = readings[short:sub(1,2)]
        if not group then return end
        local _, at = group:find("|"..short:sub(3).."=", 1, true)
        if not at then return end
        for p = at+1, group:find("|",at+1,true)-2, 6 do
            local ok = true
            for j=1,4 do
                local need = want[j]
                if need then
                    local tail = group:sub(p+j-1,p+j-1)
                    if need ~= tail and not (need == true and readings.retroflex[tail]) then
                        ok = false
                        break
                    end
                end
            end
            if ok then
                local nextCode = group:sub(p+4,p+4)
                if code and (short ~= key or code ~= nextCode) then
                    ambiguous = true
                    return
                end
                key,code = short,nextCode
                if hintOnly and recommended(group,p,want) then suggested = true end
            end
        end
    end
    -- A literal h is also an initial. Check all four boundaries so
    -- neither interpretation is chosen when there are two readings.
    local function visit(pos, i, short, expanded)
        if ambiguous then return end
        if i == 5 then
            if expanded and pos == n+1 then lookup(short) end
            return
        end
        local left = 5-i
        local surplus = n-pos+1-left
        if surplus < (expanded and 0 or 1) or surplus > left+(expanded and 0 or 4) then return end
        local c = raw:sub(pos,pos)
        short = short..c
        want[i] = nil
        visit(pos+1,i+1,short,expanded)
        if surplus > 0 and (c=="z" or c=="c" or c=="s") and raw:sub(pos+1,pos+1)=="h" then
            want[i] = true
            visit(pos+2,i+1,short,expanded)
        end
        if not expanded then
            for length=math.max(1,surplus-left+1), math.min(surplus,5) do
                local mark = readings.tails[raw:sub(pos+1,pos+length)]
                if mark then
                    want[i] = mark
                    visit(pos+length+1,i+1,short,true)
                end
            end
        end
    end
    visit(1,1,"",false)
    if ambiguous or not code or (hintOnly and not suggested) then return end
    local offset = tonumber(code)
    local group, pattern
    if offset then
        if not dictionary then dictionary = require("suishen_whole_keys") end
        group = dictionary[key:sub(1,2)]
        pattern = "[^~]+"
    else
        if not idioms then idioms = require("suishen_idiom_keys") end
        offset = code:byte()-64
        group = idioms[key:sub(1,2)]
        pattern = ":([^;]+);"
    end
    local _, at = group:find("|"..key:sub(3).."=",1,true)
    local block = group:sub(at+1, group:find("|",at+1,true)-1)
    for word in block:gmatch(pattern) do
        offset = offset-1
        if offset == 0 then return word end
    end
end

-- The lookup screen and keyboard share the same six-byte records. For
-- three-character words, only accept the suggested full syllable and the
-- two literal initials. Fall through on any competing interpretation.
local function shorter(raw)
    local n = #raw
    if n < 5 or n > 8 or not raw:find("[aeiouv]") then return end
    if not readings then readings = require("suishen_one_syllable") end
    local key, offset
    for i = 1, 3 do
        local tail = readings.tails[raw:sub(i+1,i+n-3)]
        if tail then
            local letters = raw:sub(1,i)..raw:sub(i+n-2)
            local group = readings[letters:sub(1,2)]
            if group then
                local _, at = group:find("|"..letters:sub(3).."=",1,true)
                if at then
                    for p = at+1,group:find("|",at+1,true)-2,6 do
                        if group:sub(p+3,p+3) == "!" and group:byte(p+5) == 48+i
                            and group:sub(p+i-1,p+i-1) == tail then
                            if key then return end
                            key,offset = letters,tonumber(group:sub(p+4,p+4))
                        end
                    end
                end
            end
        end
    end
    if not key or not offset or offset < 1 or offset > 7 then return end
    if not dictionary then dictionary = require("suishen_whole_keys") end
    local group = dictionary[key:sub(1,2)]
    if not group then return end
    local _, at = group:find("|"..key:sub(3).."=",1,true)
    if not at then return end
    for word in group:sub(at+1,group:find("|",at+1,true)-1):gmatch("[^~]+") do
        offset = offset-1
        if offset == 0 then return word end
    end
end

-- Protect full readings on the last slot. Preserve opaque, personal and
-- longer matches. For three characters a fuzzy z/zh, c/ch or s/sh match
-- can move down only if its actual syllables cannot form the typed string.
local function room_for_short(last, raw)
    if not last or last.start ~= 0 then return false end
    if last._end < #raw then return true end
    if last._end ~= #raw or utf8.len(last.text) ~= 3 then return false end
    local comment = (last.comment or ""):match("^[^\31]*")
    local a,b,c = comment:match("^［([a-z]+) ([a-z]+) ([a-z]+)］$")
    if not a then return false end
    local x,y,z = a:sub(1,1),b:sub(1,1),c:sub(1,1)
    return raw ~= a..y..z and raw ~= x..b..z and raw ~= x..y..c
        and raw ~= a..b..z and raw ~= x..b..c and raw ~= a..y..c and raw ~= a..b..c
end
local function allowed(seg, env, fallback)
    if env.size ~= 7 or env.engine.schema.schema_id ~= "rime_ice" then return end
    local ctx = env.engine.context
    local raw = ctx.input
    if #raw < 3 or #raw > (fallback and 12 or 10) or not raw:match("^[a-z]+$") or not seg
        or seg.start ~= 0 or seg._end ~= #raw or ctx.caret_pos ~= #raw or not seg:has_tag("abc")
        or ctx:get_option("ascii_mode")
        or (ctx:get_option("_suishen_private") and not ctx:get_option("_suishen_word_practice"))
        or ctx:get_option("traditionalization") or ctx:get_option("suishen_addresses")
        or ctx:get_option("_suishen_disable_subject_initials")
        or ctx:get_option("_suishen_hide_whole_terms") or ctx:get_option("_suishen_disable_lexicon")
        or ctx:get_option("_suishen_disable_sentence_alternatives") then return end
    return raw
end

function M.keepReading(page, raw, env)
    local last = page[7]
    if not last or last._end ~= #raw or #raw < 5 or #raw > 12 or utf8.len(last.text) ~= 4 then return false end
    local seg = env.engine.context.composition:back()
    if not seg or (seg.selected_index or 0) > 0 or allowed(seg, env, true) ~= raw then return false end
    return last.text == refined(raw, true)
end

function M.match(seg, env, fallback, more)
    local raw = allowed(seg, env, fallback)
    if not raw then return end
    if fallback then return one_idiom(raw) or with_h(raw) or refined(raw) or shorter(raw) end
    if not dictionary then dictionary = require("suishen_whole_keys") end
    local group = dictionary[raw:sub(1,2)]
    if not group then return end
    local _, at = group:find("|"..raw:sub(3).."=",1,true)
    if at then
        local value = group:sub(at+1,group:find("|",at+1,true)-1)
        if #raw == 3 and value:find("~",1,true) then
            if more then return value end
            return
        end
        if not more then return value end
    end
end

local function reserved(c)
    local genuine = c:get_genuine()
    if not genuine then return true end
    for _, kind in ipairs({c.type, genuine.type}) do
        if kind:match("^user") or kind == "custom_phrase" or kind == "suishen_shortcut" then return true end
    end
    return (c.comment or ""):find("\30more\30",1,true)
        or (c.comment or ""):find("\31user:",1,true)
        or (genuine.comment or ""):find("\31user:",1,true)
end

-- Three initials can describe several different words. Only help after
-- the regular strip and its lookahead. Never replace a previously offered
-- dictionary match, a frequent spelling, or a user's own word.
local heads

function M.expanded(seg, env)
    local ctx = env.engine.context
    if #ctx.input ~= 3 or not ctx.input:match("^[bcdfghjklmnpqrstwxyz]+$")
        or not seg or (seg.selected_index or 0) ~= 0 or ctx:get_option("_suishen_private") then return end
    return M.match(seg, env, false, true)
end

local function additions(page, raw, choices, env)
    local ctx = env.engine.context
    local seg = ctx.composition:back()
    if ctx.input ~= raw or M.expanded(seg, env) ~= choices then return end
    local seen, keep, wanted = {}, {}, {}
    for _,c in ipairs(page) do
        if c.start ~= 0 or c._end ~= 3 or reserved(c) or c.text:find("[a-zA-Z0-9]") then return end
        seen[c.text] = true
    end
    for w in choices:gmatch("[^~]+") do
        keep[w] = true
        if not seen[w] and #wanted < 2 then wanted[#wanted+1] = w end
    end
    if #wanted == 0 then return end
    if saved.allowed(ctx, "_suishen_full_shortcuts") then
        local hits = saved.lookup(env, ctx, raw, seg)
        if hits and not hits.exhausted then
            for hit in hits:iter() do
                if hit.start == 0 and hit._end == 3 then return end
            end
        end
    end
    if not heads then heads = require("suishen_common_heads") end
    local block = heads[raw:sub(1,2)]
    if block then
        local _,at = block:find("|"..raw:sub(3).."=", 1, true)
        if at then
            local group = block:sub(at+1, block:find("|",at+1,true)-1)
            for w in group:gmatch("[^~]+") do keep[w] = true end
        end
    end
    local slots, pick = {}, 1
    for i=11,12 do
        if not keep[page[i].text] and wanted[pick] then
            slots[i] = wanted[pick]
            pick = pick + 1
        end
    end
    if pick > 1 then return slots end
end

function M.more(input, env, choices)
    local ctx = env.engine.context
    local raw = ctx.input
    local step, stream = input:iter()
    local page = {}
    for i=1,10 do
        local c = step(stream)
        if not c then return end
        page[i] = c
        yield(c)
    end
    page[11] = step(stream)
    if not page[11] then return end
    page[12] = step(stream)
    if not page[12] then yield(page[11]); return end
    local slots = additions(page, raw, choices, env)
    local promoted, later = {}, {}
    if slots then
        -- Reuse a nearby genuine candidate so it keeps its original
        -- annotations and selection behavior. Bound the lookahead.
        for i=13,24 do
            local c = step(stream)
            if not c then break end
            page[i] = c
            if reserved(c) then slots = nil; break end
            if c.start == 0 and c._end == 3 and not later[c.text] then later[c.text] = c end
        end
    end
    local tail = {}
    for i=11,12 do
        local w = slots and slots[i]
        if w then
            tail[#tail+1] = page[i]
            promoted[w] = true
            local note = ctx:get_option("_suishen_hide_origin") and "" or "\31dictionary"
            yield(later[w] or Candidate("suishen_lexicon",0,3,w,note))
        else
            yield(page[i])
        end
    end
    for _,c in ipairs(tail) do yield(c) end
    local function forward(c)
        if not promoted[c.text] or c.start ~= 0 or c._end ~= 3 or reserved(c) then yield(c) end
    end
    for i=13,#page do forward(page[i]) end
    for c in step,stream do forward(c) end
end

-- Do not displace a longer form with the same beginning as another
-- suggestion. Avoid spending another slot on a rearrangement of the
-- same characters. Neither test uses private data or specific words.
local function same_letters(word, extra)
    if #word ~= #extra then return false end
    local remainder = word
    for ch in extra:gmatch(utf8.charpattern) do
        local at = remainder:find(ch, 1, true)
        if not at then return false end
        remainder = remainder:sub(1, at - 1) .. remainder:sub(at + #ch)
    end
    return remainder == ""
end

local function keep_page(page, last, extra)
    if not last then return false end
    for i = 1, 6 do
        local earlier = page[i].text
        if #earlier < #last.text and #earlier >= 6 and last.text:sub(1, #earlier) == earlier then return true end
        if same_letters(earlier, extra) then return true end
    end
    return false
end

local function choose(page, raw, words, env, length)
    if #page == 0 then return end
    local shown, last = {}, page[7]
    for _,c in ipairs(page) do
        if c.start ~= 0 or reserved(c) or c.text:find("[a-zA-Z0-9]") then return end
        shown[c.text] = true
    end
    -- The privacy filter converts genuine results to literals before
    -- this stage. Only an explicit, no-learning finder trial can use one.
    local ctx = env.engine.context
    local practice = ctx:get_option("_suishen_private") and ctx:get_option("_suishen_word_practice")
    if last and last.type ~= "phrase" and last.type ~= "sentence" and last.type ~= "completion"
        and not (practice and last.type == "private") then return end
    -- A matching first choice already covers this group. Leave the
    -- remaining choices available for other meanings of the letters.
    if words:match("^[^~]+") == page[1].text then return end
    local extra
    for w in words:gmatch("[^~]+") do
        if last and last.text == w then return end
        if not extra and not shown[w] then extra = w end
    end
    if not extra or utf8.len(extra) ~= length or keep_page(page, last, extra) then return end
    if saved.allowed(ctx, "_suishen_full_shortcuts") then
        local hits = saved.lookup(env,ctx,raw,ctx.composition:back())
        if hits and not hits.exhausted then
            for hit in hits:iter() do
                if hit.start == 0 and hit._end == #raw then return end
            end
        end
    end
    return extra
end

-- Leave all exact matches on the first page. A second interpretation
-- cannot displace a seventh choice that already fits the typed initials.
local function last_resort(raw, page, env, occupied)
    if #page ~= 7 then return end
    local choices = with_h(raw)
    -- All existing abbreviation and idiom routes still have priority.
    if not choices and not occupied and not one_idiom(raw) then
        choices = refined(raw)
    end
    if not choices and not occupied and not one_idiom(raw) and room_for_short(page[7], raw) then
        local word = shorter(raw)
        if word then
            if not idioms then idioms = require("suishen_idiom_keys") end
            if not idioms.preserved[page[7].text] then return choose(page, raw, word, env, 3) end
        end
    end
    if not choices then return end
    if not idioms then idioms = require("suishen_idiom_keys") end
    if idioms.preserved[page[7].text] then return end
    return choose(page, raw, choices, env, 4)
end

-- A prediction can decline after looking at the real candidate page.
-- Only fill the last slot when it left the page unchanged.
function M.after_missed_guess(page, raw, env)
    if #page ~= 7 or #raw < 4 or #raw > 9 then return end
    local ctx = env.engine.context
    local seg = ctx.composition:back()
    if ctx.input ~= raw or not seg or (seg.selected_index or 0) > 0 then return end
    if not M.match(seg, env, true) then return end
    local word = one_idiom(raw, page)
    if word then return choose(page, raw, word, env, 4) end
    return last_resort(raw, page, env)
end

function M.func(input, env, words)
    local raw = env.engine.context.input
    local page, added = {}, nil
    local function flush()
        if words then added = choose(page,raw,words,env,#raw) end
        if not added then
            local remaining = one_idiom(raw,page)
            if remaining then
                added = choose(page,raw,remaining,env,4)
            else
                added = last_resort(raw, page, env, words)
            end
        end
        if added then
            local mark = env.engine.context:get_option("_suishen_hide_origin") and "" or "\31dictionary"
            local kind = env.engine.context:get_option("_suishen_private") and "private" or "suishen_lexicon"
            local item = Candidate(kind,0,#raw,added,mark)
            table.insert(page,math.min(#page+1,7),item)
        end
        for _,c in ipairs(page) do yield(c) end
        page = nil
    end
    for c in input:iter() do
        if page then
            page[#page+1] = c
            if #page == 7 then flush() end
        elseif not added or c.text ~= added or c.start ~= 0 or c._end ~= #raw or reserved(c) then
            yield(c)
        end
    end
    if page then flush() end
end
return M
