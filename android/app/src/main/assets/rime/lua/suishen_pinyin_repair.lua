-- SPDX-License-Identifier: GPL-3.0-or-later
-- One-key recovery for long Mandarin sentences. Only public model bytes
-- survive an invocation. Exact spellings and saved choices retain priority.
local M = {}
local function u32(s,i)
    local a,b,c,d=s:byte(i,i+3)
    return a+b*256+c*65536+d*16777216
end

local function load_model(env)
    if env.model ~= nil then return env.model end
    env.model=false
    local f=io.open(rime_api.get_user_data_dir().."/lua/suishen_data/pinyin.syp","rb")
    if not f then return end
    local data=f:read("*a")
    f:close()
    local meta=require("suishen_syllables")
    local n=meta.n
    local start=12+n*n
    local base=start+4*2049
    if not data or #data<base or data:sub(1,8)~="SYP001\r\n" or u32(data,9)~=n
            or u32(data,start+1)~=0 or u32(data,base-3)~=#data-base then return end
    env.model={data=data,base=base,start=start,n=n,id=meta.id,cost=meta.cost}
    return env.model
end

local function variants(m,fragment)
    local h=0
    for i=1,#fragment do h=(h*131+fragment:byte(i))%2048 end
    local i=m.start+4*h+1
    local a,b=u32(m.data,i),u32(m.data,i+4)
    if b<=a+1 or b-a>4096 then return end
    local block=m.data:sub(m.base+a+1,m.base+b)
    local _,at=block:find("|"..fragment.."=",1,true)
    local last=at and block:find("|",at+1,true)
    if last then return block:sub(at+1,last-1) end
end

local function link(m,a,b)
    if not a or not b then return 0 end
    return m.data:byte(12+(a-1)*m.n+b)
end

-- Best partial paths from either end. A single spelling edit only affects
-- the intervening syllable or the two sides of a transposition.
local function paths(m,raw)
    local n=#raw
    local left,right={[0]={cost=0,count=0}},{[n]={cost=0,count=0}}
    for i=0,n-1 do
        local l=left[i]
        if l then
            for j=i+1,math.min(n,i+6) do
                local id=m.id[raw:sub(i+1,j)]
                if id then
                    local c=l.cost+m.cost[id]-link(m,l.id,id)
                    if not left[j] or c<left[j].cost then left[j]={cost=c,count=l.count+1,id=id} end
                end
            end
        end
        local k=n-i
        local r=right[k]
        if r then
            for j=math.max(0,k-6),k-1 do
                local id=m.id[raw:sub(j+1,k)]
                if id then
                    local c=r.cost+m.cost[id]-link(m,id,r.id)
                    if not right[j] or c<right[j].cost then right[j]={cost=c,count=r.count+1,id=id} end
                end
            end
        end
    end
    return left,right
end

local function proposals(m,raw)
    local n=#raw
    local l,r=paths(m,raw)
    local exact=l[n]
    -- Keep only three distinct repairs. Exact input never admits extra spellings.
    local first,second,third
    local function offer(i,j,change,cost,count)
        if count<4 or count>14 or (exact and cost+96>exact.cost)
                or (third and third.cost<=cost) then return end
        local code=raw:sub(1,i)..change..raw:sub(j+1)
        if code==raw then return end
        if first and first.code==code then
            if cost<first.cost then first.cost=cost end
        elseif not first or cost<first.cost or (cost==first.cost and code<first.code) then
            if not second or second.code~=code then third=second end
            second,first=first,{code=code,cost=cost}
        elseif second and second.code==code then
            if cost<second.cost then second.cost=cost end
        elseif not second or cost<second.cost or (cost==second.cost and code<second.code) then
            third,second=second,{code=code,cost=cost}
        else
            third={code=code,cost=cost}
        end
    end
    for i=0,n-1 do
        local a=l[i]
        if a then
            for j=i+1,math.min(n,i+7) do
                local b=r[j]
                if b and a.count+b.count>=3 then
                    local options=variants(m,raw:sub(i+1,j))
                    if options then
                        for s,p in options:gmatch("([a-z]+)(%d+)") do
                            local id=m.id[s]
                            if id then
                                local cost=a.cost+b.cost+m.cost[id]+tonumber(p)-80
                                    -link(m,a.id,id)-link(m,id,b.id)
                                offer(i,j,s,cost,a.count+b.count+1)
                            end
                        end
                    end
                end
            end
        end
    end
    for cut=1,n-1 do
        if raw:byte(cut)~=raw:byte(cut+1) then
            for i=math.max(0,cut-6),cut-1 do
                local a=l[i]
                if a then
                    local one=raw:sub(i+1,cut-1)..raw:sub(cut+1,cut+1)
                    local x=m.id[one]
                    if x then
                        for j=cut+1,math.min(n,cut+6) do
                            local b=r[j]
                            if b then
                                local two=raw:sub(cut,cut)..raw:sub(cut+2,j)
                                local y=m.id[two]
                                if y then
                                    local c=a.cost+b.cost+m.cost[x]+m.cost[y]-link(m,a.id,x)
                                        -link(m,x,y)-link(m,y,b.id)-31
                                    offer(i,j,one..two,c,a.count+b.count+2)
                                end
                            end
                        end
                    end
                end
            end
        end
    end
    if not first then return end
    local gap=second and second.cost-first.cost or 999
    if exact and gap<22 then return end
    -- Never autocorrect an exact syllable sequence or an unfinished final initial.
    local promote=not exact and gap>=32 and not (l[n-1] and raw:find("[bcdfghjklmnpqrstvwxyz]$"))
    return first.code, not exact and gap<108 and second and second.code, promote, not exact,
        not exact and third and third.cost-first.cost<108 and third.code, gap>=42
end

local function eligible(env,seg)
    local ctx=env.engine.context
    local raw=ctx.input
    if not env.active or not seg or seg.start~=0 or not seg:has_tag("abc")
        or #raw<9 or #raw>40 or ctx.caret_pos~=#raw or seg._end~=#raw
        or not raw:match("^[a-z]+$") or raw:sub(1,2)=="pp" or raw:sub(1,2)=="dm"
        or ctx:get_option("ascii_mode") or ctx:get_option("_suishen_private")
        or ctx:get_option("traditionalization") or ctx:get_option("_suishen_disable_sentence_alternatives")
        or ctx:get_option("_suishen_disable_lexicon") then return end
    local _,runs=raw:gsub("[aeiouv]+","")
    return runs>=3 and runs<=15
end

local initials = require("suishen_whole_initials")
function M.init(env)
    env.active=env.engine.schema.schema_id=="rime_ice"
    if env.active then initials.init(env) end
end
function M.fini(env)
    if env.active then initials.fini(env) end
    if env.reader then env.reader:disconnect(); env.reader=nil end
    env.model=nil
end
-- Pure initials are a separate path through this same late spelling pass.
-- This path never loads the spelling repair model.
function M.tags_match(seg,env)
    return env.active and (initials.tags_match(seg,env) or not not eligible(env,seg))
end

local function whole(env,code)
    if not env.reader then
        env.reader=Component.ScriptTranslator(env.engine,"suishen_recovery","script_translator")
    end
    if not env.reader then return end
    local segment=Segment(0,#code)
    segment.tags=Set({"abc"})
    local stream=env.reader:query(code,segment)
    if not stream then return end
    local count,first=0,nil
    for item in stream:iter() do
        if item.start==0 and item._end==#code and (item.type=="sentence" or item.type=="phrase")
                and (item.comment or ""):gsub(" ","")==code then
            local n=utf8.len(item.text)
            if n and n>=4 and n<=14 then
                if not first then first=item.text
                elseif first~=item.text then return first,item.text end
            end
        end
        count=count+1
        if count>=3 then break end
    end
    return first
end

-- At most the old first page can be displaced by the phonetic repairs.
-- Prefer a complete catalog hit to a partial fallback in slot seven.
-- Never overtake a saved phrase or move any of the first six choices.
local function protected(c, n)
    local kind=c.type
    if c.start==0 and c._end==n and (kind=="suishen_lexicon"
            or kind=="suishen_exact_catalog") then return true end
    if kind=="suishen_shortcut" or kind=="custom_phrase" or kind:find("^user_") then return true end
    local genuine=c:get_genuine()
    return genuine and (genuine.type=="custom_phrase" or genuine.type:find("^user_"))
end

function M.func(input,env)
    local ctx=env.engine.context
    local raw=ctx.input
    local seg=ctx.composition:back()
    if env.active and initials.tags_match(seg,env) then return initials.func(input,env) end
    local ready=eligible(env,seg)
    local index,extra=0,{}
    local pressure,waiting=0,nil
    for c in input:iter() do
        if index==0 and ready then
            local real=c:get_genuine()
            local regular=real and (real.type=="sentence" or (real.type=="phrase" and c._end<#raw))
            local model=regular and load_model(env)
            if model then
                local one,two,promote,invalid,third,strong=proposals(model,raw)
                local comment=ctx:get_option("_suishen_hide_origin") and "" or "\31sentence"
                local function add(text)
                    if text and text~=c.text and not extra[text] then
                        extra[text]=true
                        pressure=pressure+1
                        local item=Candidate("suishen_pinyin_repair",0,#raw,text,comment)
                        item.preedit=raw
                        yield(item)
                    end
                end
                local best,alternative
                if one then best,alternative=whole(env,one) end
                -- A native sentence covering this exact repair wins any homophone tie.
                -- Never replace it simply because a second pass orders the readings differently.
                if promote and c._end==#raw and (alternative==c.text
                        or (real.comment or ""):gsub(" ","")==one) then promote=false end
                if promote then add(best) end
                yield(c)
                if not promote then add(best) end
                -- Keep close spellings in their original order. A wider margin
                -- gives the second homophone of the better reading priority.
                if two then
                    local other,next_reading=whole(env,two)
                    if strong then add(alternative) end
                    add(other)
                    if not strong then add(alternative) end
                    add(next_reading)
                    if third then add(whole(env,third)) end
                elseif invalid then
                    add(alternative)
                end
            else yield(c) end
        elseif extra[c.text] then
            pressure=pressure-1
        elseif pressure>0 and index<=6 and index+pressure>=6 then
            if protected(c,#raw) then
                yield(c)
                for _,item in ipairs(waiting or {}) do yield(item) end
                waiting=nil
                pressure=0
            else
                waiting=waiting or {}
                waiting[#waiting+1]=c
            end
        else yield(c) end
        index=index+1
        if waiting and index==7 then
            for _,item in ipairs(waiting) do yield(item) end
            waiting=nil
        end
    end
    if waiting then for _,item in ipairs(waiting) do yield(item) end end
end
return M
