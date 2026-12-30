-- SPDX-License-Identifier: GPL-3.0-or-later
-- Keep each abbreviation. One letter can be replaced by a whole syllable.
-- Also allow two spelled-out syllables. No cursor or text field access.
local M = {}
local syllables
local function options(s,a,b)
    local choices = {}
    for first=a-2,a-1 do
        if first>=1 then
            for last=math.min(b+2,#s),b,-1 do
                local chars=syllables[s:sub(first,last)]
                if chars then
                    choices[#choices+1]={first,last,chars}
                end
            end
        end
    end
    return choices
end

function M.variants(s)
    if #s<6 or #s>19 or not s:match("^[a-z]+$") then return end
    local a,b=s:find("[aeiouv]+")
    if not a or a==1 or b-a>=3 then return end
    local c,d=s:find("[aeiouv]+",b+1)
    if c and (a>3 or d<#s-2 or c<b+5 or d-c>=3 or s:find("[aeiouv]",d+1)) then return end
    if not syllables then syllables=require("suishen_chat_syllables") end
    local result={}
    local function take(x,y)
        local prefix=s:sub(1,x[1])
        local key=prefix..s:sub(x[2]+1,y and y[1] or #s)
        if #key<5 or #key>9 then return end
        local mask={[#prefix]=x[3]}
        if y then mask[#key]=y[3] end
        result[#result+1]={key=key,mask=mask}
    end
    if c then
        local ends=options(s,c,d)
        for _,x in ipairs(options(s,a,b)) do
            if x[1]==1 then
                for _,y in ipairs(ends) do
                    if y[2]==#s and y[1]-x[2]>=4 then take(x,y) end
                end
            end
        end
    else
        for _,x in ipairs(options(s,a,b)) do take(x) end
    end
    if #result>0 and #result<=4 then return result end
end

-- Spell out two positions in a 5-9 character reply. Keep only the initial
-- of each other character. Try complete syllables, never fragments of a vowel.
-- The older single / end-to-end forms have priority.
function M.two(s)
    if #s<7 or #s>19 then return end
    local a,b=s:find("[aeiouv]+")
    if not a or a==1 or b-a>=3 then return end
    local c,d=s:find("[aeiouv]+",b+1)
    if not c or d-c>=3 or s:find("[aeiouv]",d+1) then return end
    if not syllables then syllables=require("suishen_chat_syllables") end
    local left,right=options(s,a,b),options(s,c,d)
    local result={}
    for _,x in ipairs(left) do
        for _,y in ipairs(right) do
            if x[2]<y[1] then
                local i,j=x[1],x[1]+y[1]-x[2]
                local key=s:sub(1,i)..s:sub(x[2]+1,y[1])..s:sub(y[2]+1)
                if #key>=5 and #key<=9 then
                    result[#result+1]={key=key,mask={[i]=x[3],[j]=y[3]}}
                end
            end
        end
    end
    if #result>0 then return result end
end

-- The first letter of 儿, 安, 啊 or 哦 is itself a vowel. It may sit
-- right beside a fully typed word. Try these splits against the book only.
local zero={a="啊",o="哦",an="安按案",er="儿"}
function M.withVowelInitial(s,book)
    if not syllables then syllables=require("suishen_chat_syllables") end
    local pieces={}
    for i=1,#s do
        for j=i,math.min(i+5,#s) do
            local part=s:sub(i,j)
            local chars=zero[part] or syllables[part]
            if chars then
                pieces[#pieces+1]={i,j,chars}
                if #pieces>24 then return end
            end
        end
    end
    local matches={}
    for a,x in ipairs(pieces) do
        for b=a+1,#pieces do
            local y=pieces[b]
            if x[2]<y[1] then
                local i,j=x[1],x[1]+y[1]-x[2]
                local key=s:sub(1,i)..s:sub(x[2]+1,y[1])..s:sub(y[2]+1)
                if #key>=5 and #key<=9 and key:find("[aeo]") and not key:find("[iuv]")
                    and book[key:sub(1,2)] then
                    matches[#matches+1]={key=key,mask={[i]=x[3],[j]=y[3]}}
                end
            end
        end
    end
    local line,ambiguous=M.listed(matches,book)
    if line or ambiguous then return line,ambiguous end
    -- In "yihezfgn", "e" can be the initial of 儿 after the abbreviated
    -- "h". Test a single expansion against the existing book before
    -- treating "he" as another full syllable. Never guess a vowel initial.
    local singles={}
    for _,x in ipairs(pieces) do
        if x[2]>x[1] then
            local key=s:sub(1,x[1])..s:sub(x[2]+1)
            if #key>=5 and #key<=9 and not key:find("[iuv]")
                and book[key:sub(1,2)] then
                singles[#singles+1]={key=key,mask={[x[1]]=x[3]}}
            end
        end
    end
    return M.listed(singles,book)
end

function M.listed(variants,book)
    local match
    for _,v in ipairs(variants) do
        local key=v.key
        local group=book[key:sub(1,2)]
        local _,i
        if group then _,i=group:find("|"..key:sub(3).."=",1,true) end
        if i then
            local line=group:sub(i+1,group:find("|",i+1,true)-1)
            local valid=(#line==3*#key)
            for at,chars in pairs(v.mask) do
                if not chars:find(line:sub(3*at-2,3*at),1,true) then valid=false end
            end
            if valid then
                if match and match~=line then return nil,true end
                match=line
            end
        end
    end
    return match
end
return M
