-- SPDX-License-Identifier: GPL-3.0-or-later
-- Optional English alternatives for a complete input. No history,
-- no nested guesses. The English-only priority filter below runs after all dictionaries.
local M = {}
local near = require("typo_keys")
local words, checks
local function bundled_value(data, first, key)
    if not key:match("^[a-z]+$") then return end
    local lo, hi = first, #data + 1
    while lo < hi do
        local mid = math.floor((lo + hi - 1) / 2)
        local start = (data:find("\n", mid, true) or #data) + 1
        -- The midpoint may lie in the last line of the current interval.
        if start >= hi then start = lo end
        local tab = data:find("\t", start, true)
        if not tab or tab >= hi then return end
        local word = data:sub(start, tab - 1)
        if word < key then
            lo = (data:find("\n", tab + 1, true) or #data) + 1
        elseif key < word then
            hi = start
        else
            local tail = (data:find("\n", tab + 1, true) or (#data + 1)) - 1
            if data:byte(tail) == 13 then tail = tail - 1 end
            if tail > tab then return data:sub(tab + 1, tail) end
            return
        end
    end
end


-- Prefix offsets refer to public tables only. Never cache a typed key.
-- Avoid decoding every English word before showing the first suggestion.
local function ready()
    if words ~= nil then return words ~= false end
    words = false
    local file = io.open(rime_api.get_user_data_dir() .. "/lua/typo_labels.tsv", "rb")
    if not file then return false end
    local data = file:read("*a")
    file:close()
    if not data or #data ~= near.sizes[1] then return false end
    words, checks = data, {}
    return true
end

local function word(w)
    local range = near.labels[w:sub(1,2)]
    if not range then return end
    -- Cache slices of the public lexicon, never misses or query strings.
    if not range[3] then range[3] = "\n" .. words:sub(range[1]+1,range[2]) end
    local data = range[3]
    local _,last = data:find("\n"..w.."\t",1,true)
    if last then return data:sub(last+1,data:find("\n",last+1,true)-1) end
end

local function slice(raw)
    local key = raw:sub(1,2)
    local range = near.checks[key]
    if not range then return "" end
    if checks[key] then return checks[key] end
    local file = io.open(rime_api.get_user_data_dir() .. "/lua/typo_checks.tsv", "rb")
    if not file then return end
    local size = range[2]-range[1]
    local data
    if file:seek("end") == near.sizes[2] and file:seek("set",range[1]) == range[1] then
        data = file:read(size)
    end
    file:close()
    if not data or #data ~= size then return end
    checks[key] = data
    return data
end

local function suggest(raw)
    if not ready() then return end
    local part = slice(raw)
    if not part then return end
    local found = bundled_value(part, 1, raw)
    if found == "-" then return end
    -- The TSV already supplies missing letters. Resolve collisions with
    -- extra letters, transpositions and QWERTY neighbors at query time.
    local function visit(w)
        if not word(w) then return true end
        if found and found ~= w then return false end
        found = w
        return true
    end
    for i=1,#raw do
        local a, c, b = raw:sub(1,i-1), raw:sub(i,i), raw:sub(i+1)
        if not visit(a..b) then return end
        if i < #raw and b:sub(1,1) ~= c and not visit(a..b:sub(1,1)..c..b:sub(2)) then return end
        local neighbors = near[c]
        for j=1,#neighbors do
            if not visit(a..neighbors:sub(j,j)..b) then return end
        end
    end
    return found and word(found)
end

-- One extra press in a lowercase English word. Only called after both
-- earlier spellers declined. A mask protects exact words, prefixes,
-- brand names, collisions and existing alternatives. No per-input cache.
local function repeat_word(raw,ctx,schema)
    if schema.schema_id ~= "melt_eng" or ctx:get_option("_suishen_disable_lexicon")
        or (schema.config:get_int("menu/page_size") or 7) ~= 7 then return end
    local match
    for i=1,#raw-1 do
        if raw:byte(i)==raw:byte(i+1) and (i==1 or raw:byte(i-1)~=raw:byte(i)) then
            local word=raw:sub(1,i)..raw:sub(i+2)
            local bucket=require("suishen_repeat_words")[word:sub(1,2)]
            if bucket then
                local _,p=bucket:find("|"..word:sub(3)..":",1,true)
                if p then
                    local last=bucket:find("|",p+1,true)
                    local denied=(last==p+1) and 0 or tonumber(bucket:sub(p+1,last-1),16)
                    if denied and (denied & (1 << (i-1)))==0 then
                        if match then return end
                        match=word
                    end
                end
            end
        end
    end
    return match
end

-- Called at the end of a literal-first page with one free slot.
M.repeat_word=repeat_word
function M.lookup(raw,env,segment)
    if not raw or #raw < 4 or #raw > 17 or not raw:match("^[A-Za-z][a-z]+$") then return false end
    local ctx, schema = env.engine.context, env.engine.schema
    if ctx.input ~= raw or not schema or (schema.schema_id ~= "melt_eng" and schema.schema_id ~= "wanxiang_english")
        or ctx.caret_pos ~= #raw or ctx:get_option("ascii_mode") or ctx:get_option("_suishen_private")
        or ctx:get_option("_suishen_disable_english_correction") then return false end
    segment = segment or ctx.composition:back()
    if not segment or segment.start ~= 0 or segment._end ~= #raw or not segment:has_tag("abc") then return false end
    local capital = raw:match("^[A-Z]")
    if not capital then
        local exact = suggest(raw)
        if exact then return exact end
    end
    if #raw < 6 then return end
    local best, second, third = require("suishen_fragments").suggest(raw:lower())
    if not best then
        if not capital then
            local word=repeat_word(raw,ctx,schema)
            if word then return word,false,nil,nil,true end
        end
        return
    end
    if capital then
        -- Only recase ordinary words. Keep established brand spelling intact.
        local function initial(w)
            if w:match("^[a-z]+$") then return w:sub(1,1):upper() .. w:sub(2) end
            return w
        end
        best = initial(best)
        if second then second = initial(second) end
        if third then third = initial(third) end
    end
    return best, true, second, third
end

function M.seed(raw,segment,env)
    if M.lookup(raw,env,segment) then
        local marker = Candidate("suishen_tap_seed",0,#raw,raw,"")
        marker.quality = -200
        yield(marker)
    end
end

function M.apply(input,env,raw,send)
    local label, extra, second, third, empty_only = M.lookup(raw,env)
    if not label then return false end
    if empty_only then
        -- Use the existing invisible typo marker. A second seed from the
        -- supplement would be counted as a real candidate by this filter.
        local empty,marked=true,false
        for c in input:iter() do
            if c.type=="suishen_tap_seed" then
                marked=true
            else
                empty=false
                send(c)
            end
        end
        if empty and marked then
            send(Candidate("suishen_literal",0,#raw,raw,""))
            send(Candidate("suishen_tap_spelling",0,#raw,label,""))
        end
        return true
    end
    -- For less certain alternatives, append after all native choices.
    -- A full page, a learned entry or a native correction wins outright.
    if extra then
        local n, skip = 0, false
        local alternate = second and second:lower()
        local last = third and third:lower()
        for c in input:iter() do
            if c.type ~= "suishen_tap_seed" then
                n = n + 1
                if n < 7 then
                    local kind = c:get_genuine().type
                    local lower = c.text:lower()
                    if kind == "user_table" or kind == "user_phrase" or kind == "user_entry"
                        or c.type == "suishen_spelling" or lower == label:lower() or lower == alternate or lower == last then skip = true end
                end
                send(c)
            end
        end
        if n == 0 then send(Candidate("suishen_literal",0,#raw,raw,"")) end
        -- Keep ties together. If space is tight, leave out the whole group.
        if not skip and n <= (third and 4 or second and 5 or 6) then
            send(Candidate("suishen_tap_spelling",0,#raw,label,""))
            if second then send(Candidate("suishen_tap_spelling",0,#raw,second,"")) end
            if third then send(Candidate("suishen_tap_spelling",0,#raw,third,"")) end
        end
        return true
    end
    -- Yield native first. Do not displace user entries or duplicate a
    -- visible choice. A spelling seed keeps an otherwise empty menu open.
    local offered, skip, n = false, false, 0
    for c in input:iter() do
        if c.type ~= "suishen_tap_seed" then
            n = n + 1
            if not offered and not skip then
                local kind = c:get_genuine().type
                if kind == "user_table" or kind == "user_phrase" or kind == "user_entry"
                    or c.type == "suishen_spelling" or c.text:lower() == label:lower() then
                    skip = true
                elseif n == 2 then
                    send(Candidate("suishen_tap_spelling",0,#raw,label,""))
                    offered = true
                end
            end
            if not offered or c.text:lower() ~= label:lower() then send(c) end
        end
    end
    if n == 0 then send(Candidate("suishen_literal",0,#raw,raw,"")) end
    if n <= 1 and not skip then send(Candidate("suishen_tap_spelling",0,#raw,label,"")) end
    return true
end

-- A single unambiguous tap error in an otherwise empty English menu.
-- Do not make the user choose again when a literal is the only alternative.
local function precise(raw, label)
    if #label < 5 or math.abs(#label-#raw) > 1 or not label:match("^[a-z]+$") then return false end
    if raw:byte(1) == raw:byte(2) or raw:byte(-1) == raw:byte(-2) then return false end
    if not ready() or word(label) ~= label then return false end
    local i = 1
    while i <= #raw and raw:byte(i) == label:byte(i) do i = i + 1 end
    if i > math.min(#label,#raw) then return false end -- completion, suffix or exact
    if #label == #raw then
        if raw:sub(i+1) == label:sub(i+1) then
            return near[raw:sub(i,i)]:find(label:sub(i,i),1,true) ~= nil
        end
        return raw:byte(i) == label:byte(i+1) and raw:byte(i+1) == label:byte(i)
            and raw:sub(i+2) == label:sub(i+2)
    end
    if #raw > #label then return raw:sub(i+1) == label:sub(i) end
    return label:sub(i+1) == raw:sub(i)
end

function M.priority(input,env)
    local ctx = env.engine.context
    local raw = ctx.input
    local page, eligible = {}, env.engine.schema.schema_id == "melt_eng"
        and #raw >= 5 and #raw <= 17 and raw:match("^[a-z]+$") and ctx.caret_pos == #raw
        and not ctx:get_option("ascii_mode") and not ctx:get_option("_suishen_private")
        and not ctx:get_option("_suishen_disable_english_correction")
        and not ctx:get_option("_suishen_disable_lexicon")
        and not ctx:get_option("_suishen_keep_english_literal")
    for c in input:iter() do
        if eligible then
            local wanted = (#page == 0 and c.type == "suishen_literal" and c.text == raw)
                or (#page == 1 and c.type == "suishen_tap_spelling")
            if wanted and c.start == 0 and c._end == #raw then
                page[#page+1] = c
            else
                eligible = false
                for _,item in ipairs(page) do yield(item) end
            end
        end
        if not eligible then yield(c) end
    end
    if not eligible then return end
    -- A complete dictionary name can itself be one tap from another word.
    -- Reuse the read-only bundled index only on a proposed promotion.
    -- Leave both the literal and the correction available in their original order.
    local promote = #page == 2 and precise(raw,page[2].text)
        and require("suishen_fragments").unprotected_word(raw)
    if promote then
        local exact = require("suishen_word_index")(raw)
        if exact and exact ~= raw and exact:lower() == raw then promote = false end
    end
    if promote then
        yield(page[2])
        yield(page[1])
    else
        for _,item in ipairs(page) do yield(item) end
    end
end

-- Keep Space literal for a plain prefix. A correction, a saved phrase and
-- an explicitly learned choice are stronger signals than our prefix rule.
local function plain_prefix(c, raw)
    if c.start ~= 0 or c._end ~= #raw or c.text:lower() == raw:lower()
        or not c.text:match("^[a-zA-Z0-9 ._/'-]+$") then return false end
    -- Dictionary aliases can complete an abbreviation with punctuation, digits
    -- or a second word. Respect explicit spellings such as googledrive.
    local key = raw:lower()
    local label = c.text:lower()
    if label:find("[ _/-]") and label:gsub("[ _/-]","") == key then return false end
    -- A plural ending in -ches/-shes/-ses/-xes/-zes can acquire a spurious
    -- apostrophe. Do not demote contractions such as he's, she's or there's.
    local inflected = #key >= 5 and (key:match("[cs]hes$") or key:match("[sxz]es$"))
        and label:match("^[a-z]+e's$") and label:gsub("'","") == key
    if label:sub(1,#key) ~= key and not label:find("%d")
        and not inflected and not (c.comment or ""):match("^~") then return false end
    local real = c:get_genuine()
    for _,kind in ipairs({c.type,real and real.type}) do
        if kind:find("^user_") or kind == "custom_phrase" or kind == "suishen_shortcut"
            or kind == "suishen_spelling" or kind == "suishen_tap_spelling" then return false end
    end
    return true
end

function M.finish(input,env)
    local ctx = env.engine.context
    local raw = ctx.input
    local seg = ctx.composition:back()
    local check = #raw >= 2 and #raw <= 40 and raw:match("^[A-Za-z]+$") and ctx.caret_pos == #raw
        and seg and seg.start == 0 and seg._end == #raw and seg:has_tag("abc")
        and not ctx:get_option("ascii_mode") and not ctx:get_option("_suishen_private")
        and not ctx:get_option("_suishen_disable_lexicon") and not ctx:get_option("_suishen_space_completion")
        and not (raw:byte(-2) == raw:byte(-1) and ctx:get_option("_suishen_allow_repeat_completion"))
    local buffered, protected
    local function publish(exact)
        protected = true
        yield(exact or Candidate("suishen_literal",0,#raw,raw,""))
        for _,candidate in ipairs(buffered) do yield(candidate) end
        buffered = nil
    end
    for c in input:iter() do
        if check then
            check = false
            if plain_prefix(c,raw) then buffered = {} end
        end
        if buffered then
            if c.text == raw then
                publish(c)
            else
                buffered[#buffered+1] = c
                if #buffered == 6 then publish() end
            end
        elseif not protected or c.text ~= raw then
            yield(c)
        end
    end
    if buffered then publish() end
end

function M.func(input,env)
    if not M.apply(input,env,env.engine.context.input,yield) then
        for c in input:iter() do if c.type ~= "suishen_tap_seed" then yield(c) end end
    end
end
return M
