-- SPDX-License-Identifier: GPL-3.0-or-later
-- A one-shot menu move, requested by the active local keyboard. The original
-- Candidate object, its learning path and every other rank stay intact.
local M = {}
local function eligible(ctx, seg)
    if not seg or seg.start ~= 0 or not seg:has_tag("abc") then return end
    local raw = ctx.input
    if #raw>=8 and #raw<=36 and ctx.caret_pos==#raw and seg._end==#raw
        and raw:match("^[a-z]+$") and not ctx:get_option("ascii_mode")
        and not ctx:get_option("_suishen_private") and not ctx:get_option("traditionalization")
        and not ctx:get_option("_suishen_disable_sentence_alternatives") then return raw end
end
-- The incumbent must be a composed sentence. A challenger can also be a
-- verified public Flypy dictionary entry from the exact-match last slot.
-- Check the native object and spelling even with origin captions hidden.
local function complete(c,raw,public_slot)
    if not c or c.start~=0 or c._end~=#raw then return false end
    local b=c:get_genuine()
    if not b or b.text~=c.text or b.type~=c.type then return false end
    if c.type=="sentence" then return true end
    if not public_slot or c.type~="phrase" or b.start~=0 or b._end~=#raw then return false end
    if #raw~=utf8.len(c.text)*2 or b.preedit:gsub("[' ]","")~=raw then return false end
    if not b.comment:match("^[a-z ]+$") or c.text:find("[|=]") then return false end
    local words=require("suishen_public_exact_index")
    local bucket=words.xiaohe[raw:sub(1,2)]
    local readings=words.readings[c.text:sub(1,3)]
    if not bucket or not bucket:find("|"..raw.."|",1,true) or not readings then return false end
    local head="|"..c.text.."="
    local tail=b.comment.."|"
    return readings:find(head..tail,1,true)~=nil or readings:find(head.."+"..tail,1,true)~=nil
end
local function protected(c)
    if not c then return true end
    local native=c:get_genuine()
    return not native or c.type:find("^user_") or native.type:find("^user_")
end
-- An option change would invalidate the entire page before the checks below.
-- A property carries a rank alone. Only a validated move rebuilds the page.
local channel="_suishen_sentence_slot"
function M.send(ctx,slot)
    local seg=ctx.composition:back()
    if not eligible(ctx,seg) or seg.selected_index~=0 then return end
    ctx:set_property(channel,tostring(slot))
end
function M.init(env)
    local ctx=env.engine.context
    if not ctx.property_update_notifier then return end
    env.notice=ctx.property_update_notifier:connect(function(c, name)
        if name~=channel then return end
        local pos=c:get_property(name)
        if not pos or not pos:match("^[2-7]$") then return end
        local slot=tonumber(pos)
        local seg=c.composition:back()
        local raw=eligible(c,seg)
        if not raw or seg.selected_index~=0 then return end
        local first=seg:get_candidate_at(0)
        local item=seg:get_candidate_at(slot-1)
        local public_slot=slot==7 and env.engine.schema.schema_id=="double_pinyin_flypy"
        if not complete(first,raw) or not complete(item,raw,public_slot) then return end
        for i=1,slot-2 do
            if protected(seg:get_candidate_at(i)) then return end
        end
        local n=utf8.len(first.text)
        if n<4 or n>12 or n~=utf8.len(item.text) or first.text==item.text then return end
        env.request={raw=raw,first=first.text,slot=slot,text=item.text,public_slot=public_slot}
        if not c:refresh_non_confirmed_composition() then env.request=nil end
    end)
    env.clear=ctx.commit_notifier:connect(function()env.request=nil end)
end
function M.fini(env)
    if env.notice then env.notice:disconnect() end
    if env.clear then env.clear:disconnect() end
    env.request=nil
end
function M.tags_match(seg,env)
    return env.request~=nil
end
function M.func(input,env)
    local req=env.request
    env.request=nil
    local ctx=env.engine.context
    if not req or eligible(ctx,ctx.composition:back())~=req.raw then
        for v in input:iter() do yield(v) end
        return
    end
    local step,stream=input:iter()
    local page={}
    for i=1,req.slot do
        local v=step(stream)
        if not v then break end
        page[i]=v
    end
    local safe=true
    for i=2,req.slot-1 do if protected(page[i]) then safe=false break end end
    if safe and complete(page[1],req.raw) and complete(page[req.slot],req.raw,req.public_slot)
        and page[1].text==req.first and page[req.slot].text==req.text then
        yield(table.remove(page,req.slot))
    end
    for _,v in ipairs(page) do yield(v) end
    for v in step,stream do yield(v) end
end
return M
