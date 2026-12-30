-- SPDX-License-Identifier: GPL-3.0-or-later
-- From android/: lua script/check-sentence-signal.lua. No user data required.
package.path="app/src/main/assets/rime/lua/?.lua;"..package.path
local M=require("suishen_local_choice")
local process=require("suishen_numeric_mixed").processor
local n,props,options,signals,refreshes,notices=0,{},{},0,0,0
local function notifier()
    return {
        connect=function(self,fn)
            self.fn=fn
            return {disconnect=function() self.fn=nil end}
        end
    }
end
local ctx={input="tamentongyile",caret_pos=13,property_update_notifier=notifier(),
    commit_notifier=notifier()}
local seg={start=0,_end=13,selected_index=0,has_tag=function(_,t) return t=="abc" end}
ctx.composition={back=function()return seg end}
local env={engine={context=ctx,schema={schema_id="rime_ice"}}}
local function ok(cond)
    n=n+1
    assert(cond,"assertion "..n)
end
function ctx:get_option(name)return options[name]end
function ctx:get_property(name)return props[name]end
function ctx:set_property(name,value)
    props[name]=value
    signals=signals+1
    ok(name=="_suishen_sentence_slot" and value:match("^[2-7]$"))
    self.property_update_notifier.fn(self,name)
end
local page={}
function seg:get_candidate_at(i)return page[i+1]end
local words={"他们同意了","他们统一了","他们童谣了","他们通译了","他们通驿了","他们通议了","他们通艺了"}
local function reset()
    for i,s in ipairs(words) do
        page[i]={type="sentence",text=s,start=0,_end=13,get_genuine=function(self)return self end}
    end
end
function ctx:refresh_non_confirmed_composition()
    refreshes=refreshes+1
    return not self.fail
end
local function fire(rank,shift,release,code)
    return process({modifier=0x40000000+rank*16+(shift or 0),keycode=code or 0xffffff,
        release=function()return release~=false end},env)
end
local function run()
    local seen={}
    local input={iter=function() return coroutine.wrap(function()for _,c in ipairs(page) do coroutine.yield(c) end end)end}
    _G.yield=function(c)seen[#seen+1]=c end
    M.func(input,env)
    _G.yield=nil
    ok(#seen==#page and env.request==nil)
    return seen
end
M.init(env)
for _,scheme in ipairs({"rime_ice","double_pinyin_flypy"}) do
    env.engine.schema.schema_id=scheme
    for slot=2,7 do
        reset()
        local before=refreshes
        ok(fire(slot+8)==1)
        ok(refreshes==before+1 and M.tags_match(seg,env))
        local out=run()
        ok(out[1]==page[slot])
        table.remove(out,1)
        for i,c in ipairs(out) do ok(c==page[(i<slot) and i or i+1]) end
        ok(not M.tags_match(seg,env))
    end
end
local before=signals
for i=5,9 do ok(fire(i)==2)end
ok(fire(10,1)==2 and fire(10,0,false)==2 and fire(10,0,true,65)==2 and fire(16)==2)
env.engine.schema.schema_id="melt_eng"
ok(fire(11)==2)
env.engine.schema.schema_id="rime_ice"
for _,name in ipairs({"ascii_mode","_suishen_private","traditionalization","_suishen_disable_sentence_alternatives"}) do
    options[name]=true
    fire(10)
    options[name]=nil
end
seg.selected_index=1;fire(10);seg.selected_index=0
ctx.caret_pos=11;fire(10);ctx.caret_pos=13
ok(signals==before)
local prev=refreshes
reset();page[1].type="phrase";fire(10)
reset();page[3]._end=10;fire(11)
reset();page[2].type="user_phrase";fire(12)
reset();page[2]=nil;fire(11)
reset();props._suishen_sentence_slot="03"
ctx.property_update_notifier.fn(ctx,"_suishen_sentence_slot")
ok(refreshes==prev)
ctx.fail=true;fire(10);ok(env.request==nil);ctx.fail=nil
reset();fire(10);ctx.commit_notifier.fn();ok(env.request==nil)
reset();fire(10);page[2].text="新的一句话";ok(run()[1]==page[1])
reset();fire(11);page[2].type="user_phrase";ok(run()[1]==page[1])
reset();fire(11);ctx.input="tamentongyima";ok(run()[1]==page[1])
M.fini(env)
ok(not ctx.commit_notifier.fn and not ctx.property_update_notifier.fn)
print(n,"sentence signal checks passed")
