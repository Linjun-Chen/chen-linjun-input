-- SPDX-License-Identifier: GPL-3.0-or-later
-- Exact public road keys. No editor context, location, learning or history.
local M = {}
-- One pronunciation can have two forms. Store e.g. a first initial and a
-- complete second syllable once, with the rest of the first syllable as
-- a short prefix before the label. Both forms have the same shard.
local function focused(raw)
    local n=#raw
    if n<4 or not raw:find("[aeiouv]",2) then return end
    local h=raw:byte(1)%32
    for i=n-2,n do h=(131*h+raw:byte(i))%32 end
    local ok,block=pcall(require,"suishen_road_focus_"..h)
    if not ok or type(block)~="string" then return end
    local out,seen={},{}
    -- Match the complete first syllable before its abbreviation. A hash
    -- collision is never sufficient. Check both the key and pronunciation.
    for width=math.min(n-3,6),1,-1 do
        local tail=raw:sub(width+1)
        if tail:find("[aeiouv]") then
            local key=raw:sub(1,1)..tail
            local _,a=block:find("|"..key.."=",1,true)
            local b=a and block:find("|",a+1,true)
            if b then
                local lead=raw:sub(2,width)
                for rest,word in block:sub(a+1,b-1):gmatch("([a-z]*)([^a-z~]+)") do
                    if (width==1 or lead==rest) and not seen[word] then
                        out[#out+1]=word
                        seen[word]=true
                        if #out==2 then return table.concat(out,"~") end
                    end
                end
            end
        end
    end
    if #out>0 then return out[1] end
end

local function lookup(raw)
    if #raw < 3 or #raw > 11 or not raw:match("^[a-z]+[ljxntfdq]$") then return end
    local h = 0
    for i=1,#raw do h = (131*h+raw:byte(i))%32 end
    local ok,data = pcall(require,"suishen_road_keys_"..h)
    if not ok or type(data)~="string" then return end
    local _,p = data:find("|"..raw.."=",1,true)
    if not p then return focused(raw) end
    local q = data:find("|",p+1,true)
    if q then return data:sub(p+1,q-1) end
end
-- When only the last syllable is complete, keep using the bundled
-- street list. No new permission, input history or location is needed.
-- The first part must consist of initials. A complete spelling or
-- another mixed form handled by the earlier lookup still wins.
local lastChars = {
    lu="路", jie="街", xiang="巷", qiao="桥", long="弄", nong="弄",
    fang="坊", dao="道", di="堤", duan="段", tong="同",
    li="里", jing="径", lang="廊",
}
local function spelledEnding(raw)
    if #raw < 4 or #raw > 10 then return end
    local vowel = raw:find("[aeiouv]")
    if not vowel or vowel < 4 or vowel > 7 then return end
    local last = lastChars[raw:sub(vowel - 1)]
    if not last then return end
    local short = raw:sub(1, vowel - 1)
    local rows = lookup(short)
    if not rows then return end
    -- The short index may also contain a fully spelt first syllable.
    -- Require one initial per character and the exact ending character.
    local found
    for label in rows:gmatch("[^~]+") do
        if #label == 3 * #short and label:sub(-3) == last then
            if found then return found .. "~" .. label end
            found = label
        end
    end
    return found
end
local endings = {["路"]=1,["街"]=1,["巷"]=1,["桥"]=1,["弄"]=1,["坊"]=1,
    ["道"]=1,["堤"]=1,["段"]=1,["同"]=1,["里"]=1,["径"]=1,["廊"]=1}
local function free(c)
    local real = c:get_genuine()
    return real and not c.type:match("^user_") and not real.type:match("^user_")
        and c.type~="suishen_lexicon" and real.type~="suishen_lexicon"
        and not endings[c.text:sub(-3)] and c.text:match("^[\228-\233]")
        and not c.text:match("[%w%p]")
end
-- Never take over the first three choices or a learned entry. Keep displaced
-- candidates immediately after page one. Suppress later exact public copies only.
-- A personal phrase can also occur as a native word. Merging two copies
-- after this filter shifts the next visible position. Preserve the page.
local function personal(t)
    return t:match("^user") or t=="custom_phrase" or t=="suishen_shortcut"
end
local function stable(list)
    if #list<3 then return false end
    local seen={}
    for _,candidate in ipairs(list) do
        local actual=candidate:get_genuine()
        if not actual or personal(candidate.type) or personal(actual.type)
            or (candidate.comment or ""):find("\31user:",1,true)
            or (actual.comment or ""):find("\31user:",1,true)
            or seen[candidate.text] then return false end
        seen[candidate.text]=true
    end
    return true
end
function M.offer(list,raw,env)
    local limit = env.limit
    if limit<5 or limit>9 or #list==0 or #list>limit then return end
    local labels = lookup(raw) or spelledEnding(raw)
    if not labels or not stable(list) then return end
    local strong = env.engine.context:get_option("_suishen_street_first")
    local budget = strong and 2 or 1
    local present,slots,items = {},{},{}
    for i,c in ipairs(list) do
        present[c.text] = true
        if i>3 and free(c) then slots[#slots+1]=i end
    end
    for i=#list+1,limit do slots[#slots+1]=i end
    -- With seven results a second street may replace a partial match only
    -- if *both* trailing slots cover less than the letters typed. Preserve
    -- all complete candidates and the previous first street.
    if not strong and limit==7 and #list==7 and #slots>=2 and slots[#slots-1]==6 and slots[#slots]==7
        and list[6]._end<#raw and list[7]._end<#raw then budget=2 end
    local used,extra = 0,{}
    for word in labels:gmatch("[^~]+") do
        if used>=budget then break end
        if present[word] then
            used=used+1
        elseif #extra < #slots and #word>=9 and #word<=18 and endings[word:sub(-3)] then
            extra[#extra+1]=word
            used=used+1
        end
    end
    if #extra==0 then return end
    local added={}
    local original=#list
    if not strong then
        local p=original<limit and original+1 or slots[#slots]
        slots=#extra==2 and {6,7} or {p}
    end
    for _,i in ipairs(slots) do
        if i<=original then items[#items+1]=list[i] end
    end
    local j=1
    for a,i in ipairs(slots) do
        local text=extra[a]
        if text then
            local c=Candidate("suishen_lexicon",0,#raw,text,"")
            c.quality=-10000
            added[text]=true
            list[i]=c
        elseif j<=#items then
            list[i]=items[j]
            j=j+1
        else break end
    end
    while j<=#items do
        list[#list+1]=items[j]
        j=j+1
    end
    return added
end
function M.duplicate(c,raw,added)
    if not added or not added[c.text] or c.start~=0 or c._end~=#raw then return false end
    local real=c:get_genuine()
    return real and not real.type:match("^user_") and not c.type:match("^user_")
end
-- This pass runs after other lookups. It cannot reorder earlier candidates.
-- Only a one-letter-per-character street key is eligible, never a full
-- spelling, partially converted input or a private field.
function M.hintKey(env,seg)
    local ctx=env.engine.context
    if not ctx:get_option("_suishen_street_hint") or ctx:get_option("suishen_addresses")
        or ctx:get_option("_suishen_private") or ctx:get_option("_suishen_disable_lexicon")
        or ctx:get_option("ascii_mode") or ctx:get_option("traditionalization")
        or env.engine.schema.schema_id~="rime_ice" then return end
    local raw=ctx.input
    if not raw or #raw<3 or #raw>6 or not raw:match("^[bcdfghjklmnpqrstwxyz]+[ljxntfdq]$")
        or ctx.caret_pos~=#raw or not seg or seg.start~=0
        or seg._end~=#raw or not seg:has_tag("abc") or (seg.selected_index or 0)>0 then return end
    if (env.engine.schema.config:get_int("menu/page_size") or 7)~=7 then return end
    return raw
end

-- Never demote a complete idiom. Use the existing initial-pair index,
-- even if the optional science and sentence lookups are disabled.
local function reservedWord(raw,text)
    local words=require("suishen_idiom_keys")
    if words.preserved[text] then return true end
    if #text~=12 or #raw~=4 then return false end
    local group=words[raw:sub(1,2)]
    return group and group:find(":"..text..";",1,true)~=nil
end

local function lastWord(page,raw)
    if #page~=7 or not free(page[7]) or not stable(page) then return end
    local block=lookup(raw)
    if not block then return end
    local word=block:match("^[^~]+")
    if not word or #word~=3*#raw or not endings[word:sub(-3)] then return end
    for _,c in ipairs(page) do
        if c.text==word or (#c.text==3*#raw and endings[c.text:sub(-3)] and c._end==#raw) then return end
    end
    if reservedWord(raw,page[7].text) then return end
    return word
end

function M.lastHint(env,raw,head,step,stream)
    -- The original first choice has already been yielded. Fetch six more
    -- only if requested. Return the displaced choice as the next item.
    local page={head}
    local added
    for c in step,stream do
        if page then
            page[#page+1]=c
            if #page==7 then
                local word=lastWord(page,raw)
                if word then
                    local mark=env.engine.context:get_option("_suishen_hide_origin") and "" or "\31dictionary"
                    local item=Candidate("suishen_lexicon",0,#raw,word,mark)
                    item.quality=-10000
                    added={[word]=true}
                    yield(item)
                end
                page=nil
            end
            yield(c)
        elseif not M.duplicate(c,raw,added) or personal(c.type) or personal(c:get_genuine().type) then
            yield(c)
        end
    end
end
return M
