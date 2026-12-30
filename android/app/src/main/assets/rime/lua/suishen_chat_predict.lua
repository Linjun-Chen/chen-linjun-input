-- SPDX-License-Identifier: GPL-3.0-or-later
-- Each letter stands for one glyph. A spelled syllable also restricts that glyph. The two special
-- characters are boundary markers. No field text or persistent input cache.
local M = {}
local data
local width = 24
local function read(s,i)
    local a,b = s:byte(i,i+1)
    return (a-35)*52 + b-535
end

local function best(paths,score,text,weak,rich,missing,unsafe)
    local lo,hi = 1,#paths+1
    while lo < hi do
        local mid = math.floor((lo+hi)/2)
        local p = paths[mid]
        if score < p.score or (score == p.score and text > p.text) then lo=mid+1
        else hi=mid end
    end
    if lo>width then return end
    local r
    if #paths == width then
        r=paths[width]
        paths[width]=nil
    else r={} end
    r.text,r.score,r.weak,r.rich,r.missing,r.unsafe=text,score,weak,rich,missing,unsafe
    table.insert(paths,lo,r)
end

local starts={}
for s in ("我 你 他 她 太 明天 今天 这 请 可以 别 不要 晚上 现在 怎么 能不能 咱们 大家 什么时候 等 还是 谢谢 没 好 不 为什么 有 那 真 能 让"):gmatch("%S+") do
    starts[s]=true
end
local function conversational(text)
    return starts[text:sub(1,3)] or starts[text:sub(1,6)] or starts[text:sub(1,9)]
        or starts[text:sub(1,12)] or ("呢吧呀啊啦吗了哦嘛"):find(text:sub(-3),1,true)
end

local function pathsFor(code,mask,ranked)
    if #code < 5 or #code > (mask and 9 or ranked and 12 or 10) or not code:match("^[bcdfghjklmnpqrstvwxyz]+$") then return end
    if not data then data=require("suishen_chat_costs") end
    local paths={{text="〇",score=0,weak=0,rich=0,missing=0,unsafe=false}}
    local letters=code.."~"
    for i=1,#letters do
        local letter=letters:sub(i,i)
        local key=letter:byte()
        local allowed=mask and mask[i]
        local next_paths={}
        for _,p in ipairs(paths) do
            local w=p.text
            local entry=data.follow[w:sub(-3)]
            local j=entry and entry:find(letter,1,true)
            if j then
                local two=i>1 and w:sub(-6)
                local three=two and data.near[two]
                local four=i>2 and data.span[two]
                local head=four and w:sub(-9,-7)
                repeat
                    local glyph=entry:sub(j+1,j+3)
                    if not allowed or allowed:find(glyph,1,true) then
                        local cost=read(entry,j+4)
                        local unsafe=p.unsafe or cost>=0
                        if cost>=0 then cost=cost-500 end
                        local a=three and three:find(glyph,1,true)
                        local b=four and four:find(head..glyph,1,true)
                        local extra=a and read(three,a+3) or 0
                        local plus=b and read(four,b+6) or 0
                        local step=cost+extra+plus
                        local tail=next_paths[width]
                        if not tail or p.score+step>=tail.score then
                            best(next_paths,p.score+step,w..glyph,math.min(p.weak,step),
                                p.rich+(extra>0 and 1 or 0)+(plus>0 and 1 or 0),
                                p.missing+(i>1 and not a and 1 or 0),unsafe)
                        end
                    end
                    j=j+6
                until entry:byte(j)~=key
            end
        end
        if #next_paths==0 then return end
        paths=next_paths
    end
    return paths
end

local function rank(code,page,mask)
    local paths=pathsFor(code,mask)
    if not paths then return end
    local present={}
    for _,item in ipairs(page) do present[item.text]=true end
    local top,second,phrase
    for i=1,math.min(#paths,10) do
        local text=paths[i].text:sub(4,-4)
        if not present[text] then
            if top then second=paths[i];break end
            top,phrase=paths[i],text
        end
    end
    if not top then return end
    local gap,loss=second and top.score-second.score or 120,paths[1].score-top.score
    local n=#code
    local cost=-top.score/(n+1)
    local confidence=gap-2*(cost-85)+4*(top.rich-n)+0.35*math.min(0,top.weak+160)-0.65*loss
    local chat=conversational(phrase)
    local old=second and not top.unsafe and top.missing<=1 and top.weak>=-210 and chat
        and gap>=12 and loss<=45 and cost<=90 and (cost<=84 or gap>=75) and top.rich>=n-3
        and confidence>=30+20*top.missing
    -- Long initials may form a complete sentence without a conversational
    -- opening. Admit only a unique high-support reading with no unseen links.
    if not mask and n>=6 then
        if not top.unsafe and top.missing==0 and top.rich>=n-1 and top.weak>=-220
                and second and gap>=20 and cost<=90 and loss==0 then return phrase end
        if n==10 then return end
    end
    if not mask and old then return phrase end
    -- New replies must win outright. Don't guess again if the best reading
    -- is already visible. Be stricter with competing ways of splitting the keys.
    if loss~=0 or top.unsafe or not chat or top.missing>1 or top.weak < -245
        or gap<16 or cost>86 or (cost>84 and gap<75) or top.rich<n-3
        or confidence<38+20*top.missing or (not mask and not second) then return end
    return phrase
end

-- The on-device scorer returns only an ordinal in this deterministic beam.
-- The same source table, width, tie order and confidence bounds are checked
-- independently before making an optional candidate in the active editor.
function M.hint(code, index)
    if not index or index < 1 or index > 6 or code:find("[ln]v") then return end
    local paths = pathsFor(code,nil,true)
    local p = paths and paths[index]
    if not p or p.unsafe or p.weak < -255 or p.missing > 3 or p.score < -115 * (#code + 1) then return end
    return p.text:sub(4,-4)
end

function M.choose(code,page,variants)
    if not variants then return rank(code,page) end
    local match
    for _,v in ipairs(variants) do
        local text=rank(v.key,page,v.mask)
        if text then
            if match and match~=text then return end
            match=text
        end
    end
    return match
end
return M
