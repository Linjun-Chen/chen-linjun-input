-- SPDX-License-Identifier: GPL-3.0-or-later
-- Run from android/ via lua script/check-page-budget.lua with Lua 5.3+.
-- Exercise the actual late filter with deterministic upstream and repair streams.
-- Original article order is fixed. Never use a live or learned dictionary.
local function check(build)
    local total=0
    local function item(kind,s,finish)
        return {type=kind,start=0,_end=finish or 12,text=s,
                get_genuine=function(self) return self.base or self end}
    end
    local seg={start=0,_end=12,has_tag=function(_,k) return k=="abc" end}
    local ctx={input="abcababababa",caret_pos=12,composition={back=function() return seg end},
        get_option=function(self,k) return self[k] or false end}
    local env={active=true,engine={context=ctx}}
    local extra,got
    local M=build({
        M={}, initials={tags_match=function() return false end},
        load_model=function() return {} end,
        proposals=function() return "x","y",false,false,"z",true end,
        whole=function(_,k)
            if k=="x" then return extra[1],extra[2] end
            if k=="y" then return extra[3],extra[4] end
            return extra[5]
        end,
        Candidate=function(k,_,n,s) return item(k,s,n) end,
        yield=function(c) got[#got+1]=c.text end,
    })
    local kinds={"suishen_lexicon","suishen_exact_catalog","suishen_shortcut",
                 "user_phrase","custom_phrase","shadow","partial","nested","plain"}
    for n=1,11 do
        for count=0,5 do
            for slot=2,math.min(n+1,9) do
                for kp,k in ipairs(kinds) do
                    for duplicate=0,2 do
                        local input,expected={},{}
                        got,extra={},{}
                        for i=1,n do input[i]=item(i==1 and "sentence" or "phrase","a"..i) end
                        local present=slot<=n and kp<=6
                        if slot<=n then
                            if k=="partial" or k=="nested" then
                                input[slot]=item("suishen_exact_catalog","a"..slot,k=="partial" and 8 or 12)
                                if k=="nested" then input[slot].start=1 end
                            elseif k~="plain" then
                                input[slot].type=k
                                if k=="shadow" then input[slot].base=item("user_phrase","a"..slot) end
                            end
                        end
                        function input:iter()
                            local i=0
                            return function() i=i+1; return input[i] end
                        end
                        local replaced=duplicate==1 and 2 or (duplicate==2 and 6 or -1)
                        if count==0 then replaced=-1 end
                        expected[1]="a1"
                        for i=1,count do
                            extra[i]=(i==1 and replaced>0) and "a"..replaced or "b"..i
                            expected[#expected+1]=extra[i]
                        end
                        local pos
                        for i=2,n do
                            if i~=replaced then
                                expected[#expected+1]="a"..i
                                if i==slot then pos=#expected end
                            end
                        end
                        if present and slot<=7 and pos and pos>7 then
                            table.insert(expected,7,table.remove(expected,pos))
                        end
                        M.func(input,env)
                        assert(table.concat(expected,",")==table.concat(got,","),
                            table.concat({n,count,slot,k,duplicate,table.concat(got,","),table.concat(expected,",")},":"))
                        total=total+1
                        for _,key in ipairs({"_suishen_private","_suishen_disable_lexicon",
                                        "_suishen_disable_sentence_alternatives","ascii_mode","traditionalization"}) do
                            ctx[key]=true
                            got={}
                            M.func(input,env)
                            assert(#got==#input)
                            for i,c in ipairs(input) do assert(c.text==got[i]) end
                            ctx[key]=false
                            total=total+1
                        end
                    end
                end
            end
        end
    end
    return total
end
if ... == "embed" then return check end
local f=assert(io.open("app/src/main/assets/rime/lua/suishen_pinyin_repair.lua"))
local body=f:read("*a")
f:close()
local code=assert(body:match("(local function eligible.-)\nfunction M%.init")) ..
           "\n" .. assert(body:match("local function protected.+$"))
local n=check(function(bindings)
    return assert(load(code,"page budget","t",setmetatable(bindings,{__index=_G})))()
end)
print(n, "page and privacy checks passed")
