-- SPDX-License-Identifier: GPL-3.0-or-later
-- Loaded only as the final melt_eng filter. Shared Lua helpers stay untouched.
local near = require("typo_keys")
-- A missing English menu is still a valid literal. Generate up to three
-- alternatives only when the spelling is one tap away from an existing word.
-- This path cannot be promoted by the spelling priority pass or by Space.
-- No text or proposed edit survives this call.
local function empty_choices(raw, env, segment)
    if not raw or #raw < 3 or #raw > 7 or not raw:match("^[a-z]+$") or raw:match("(.)%1%1") then return end
    local schema,ctx = env.engine.schema, env.engine.context
    if not schema or schema.schema_id ~= "melt_eng" or ctx.input ~= raw or ctx.caret_pos ~= #raw
        or ctx:get_option("ascii_mode") or ctx:get_option("_suishen_private")
        or ctx:get_option("_suishen_disable_english_correction")
        or ctx:get_option("_suishen_disable_lexicon") then return end
    segment = segment or ctx.composition:back()
    if not segment or segment.start ~= 0 or segment._end ~= #raw or not segment:has_tag("abc")
        or (segment.selected_index or 0) > 0 then return end
    local vocabulary = require("suishen_short_english")
    if vocabulary[raw] then return end
    -- Short consonant runs may be initials. Only show a common word
    -- with one missing vowel while keeping the exact spelling first.
    local initials = #raw==3 and not raw:find("[aeiouy]")
    local items, cost = {}, {}
    local function propose(s, weight)
        local n = vocabulary[s]
        if not n or (initials and (n<12 or #s~=4 or not s:find("[aeiouy]"))) then return end
        -- Count bins, not personal likelihood. Transpositions and repeated
        -- keys rank higher than an unrelated substitution of equal frequency.
        local score = math.log(n + 1) + weight
        if not cost[s] then items[#items+1]=s end
        cost[s] = math.max(cost[s] or 0, score)
    end
    local abc="abcdefghijklmnopqrstuvwxyz"
    for i=1,#raw+1 do
        local a,c,b = raw:sub(1,i-1),raw:sub(i,i),raw:sub(i+1)
        if i<=#raw then
            propose(a..b,(a:sub(-1)==c or c==b:sub(1,1)) and 3 or 1)
            if i<#raw and c~=b:sub(1,1) then propose(a..b:sub(1,1)..c..b:sub(2),3) end
        end
        for j=1,26 do
            local d=abc:sub(j,j)
            propose(a..d..c..b,1)
            if i<=#raw and d~=c then
                local close=near[c]:find(d,1,true)
                if close or #raw>=5 then propose(a..d..b,close and 2 or 0) end
            end
        end
    end
    if #items==0 then return end
    table.sort(items,function(a,b)
        if cost[a]==cost[b] then return a<b end
        return cost[a]>cost[b]
    end)
    return items
end

local function finish(input,env)
    local visible = false
    for candidate in input:iter() do
        visible = true
        yield(candidate)
    end
    if visible then return end
    local ctx = env.engine.context
    local raw = ctx.input
    local labels = empty_choices(raw,env)
    if not labels then return end
    yield(Candidate("suishen_literal",0,#raw,raw,""))
    for i=1,math.min(#labels,3) do
        yield(Candidate("suishen_tap_alternative",0,#raw,labels[i],""))
    end
end
return {func=finish}
