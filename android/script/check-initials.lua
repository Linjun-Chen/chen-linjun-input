-- SPDX-License-Identifier: GPL-3.0-or-later
-- Run from android/ with Lua 5.3+ using lua script/check-initials.lua
-- Synthetic spans, no user history.
if ... ~= "embed" then package.path = "app/src/main/assets/rime/lua/?.lua;" .. package.path end
local function check(M)
    local options = {}
    local seg = {start=0, _end=6, selected_index=0, has_tag=function(_, tag) return tag=="abc" end}
    local ctx = {input="nkyhlm", caret_pos=6, composition={back=function() return seg end},
        get_property=function() return "" end,
        get_option=function(_, k) return options[k] or false end}
    local env={engine={context=ctx}}
    local function item(kind, text, finish)
        return {type=kind, text=text, start=0, _end=finish,
            get_genuine=function(self) return self.base or self end}
    end
    local function page()
        return {
            item("sentence","你可以回来吗",6),item("sentence","你可以换了吗",6),
            item("phrase","你可以",3),item("phrase","你看",2),item("phrase","你",1),
            item("phrase","年",1),item("suishen_chat","你可以回来么",6),item("phrase","那",1)
        }
    end
    local tests = 0
    local function expect(p, move)
        local out={}
        local cursor=0
        local function step() cursor=cursor+1; return p[cursor] end
        local stream={iter=function() return step end}
        local prior=yield
        yield=function(v) out[#out+1]=v end
        M.func(stream,env)
        yield=prior
        assert(#out==#p)
        for i,v in ipairs(out) do
            local want=i
            if move then
                if i==3 then want=7 elseif i>=4 and i<=7 then want=i-1 end
            end
            assert(v==p[want], "case "..tests.." changed item "..i)
        end
        tests=tests+1
    end
    expect(page(),true)
    for _,k in ipairs({"_suishen_private","_suishen_hide_replies","_suishen_reply_at_end",
            "_suishen_no_chat_guess","suishen_addresses","_suishen_disable_lexicon",
            "_suishen_disable_sentence_alternatives","ascii_mode","traditionalization"}) do
        options[k]=true
        assert(not M.tags_match(seg,env))
        expect(page(),false)
        options[k]=nil
    end
    for _,input in ipairs({"nkeylm","n'kyhl","ppkyhl","dmkyhl","Nkyhlm","1kyhlm"}) do
        ctx.input=input
        expect(page(),false)
    end
    ctx.input="nkyhlm"
    ctx.caret_pos=4; expect(page(),false); ctx.caret_pos=6
    seg.selected_index=1; expect(page(),false); seg.selected_index=0
    for _,blocked in ipairs({item("user_phrase","朋友",3),item("phrase","全词",6),
        item("phrase","IME",3),item("simplified","你",1),item("phrase","空",0),
        item("suishen_chat","你可以回来吗",6)}) do
        local p=page(); p[4]=blocked; expect(p,false)
    end
    local p=page();p[3].base=item("user_phrase",p[3].text,3); expect(p,false)
    p=page();p[7].type="suishen_frame_initials";expect(p,true)
    p=page();p[7]._end=5;expect(p,false)
    p=page();p[7].text="只有四字";expect(p,false)
    p=page();table.remove(p,7);expect(p,false)
    expect({},false)
    return tests
end
if ... == "embed" then return check end
print(check(dofile("app/src/main/assets/rime/lua/suishen_whole_initials.lua")), "page checks passed")
