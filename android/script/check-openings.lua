-- SPDX-License-Identifier: GPL-3.0-or-later
-- Run from android/ with Lua 5.3+. All candidates here are disposable doubles.
package.path = "app/src/main/assets/rime/lua/?.lua;" .. package.path
local M = require("suishen_whole_initials")
local count = 0
local function item(kind, start, finish, text, comment)
    return { type=kind, start=start, _end=finish, text=text, comment=comment,
        get_genuine=function(self) return self.real or self end }
end
Candidate = item
local blocked = {"_suishen_private","_suishen_disable_lexicon","_suishen_hide_replies",
    "_suishen_reply_at_end","_suishen_no_chat_guess","suishen_addresses","_suishen_writing_initials",
    "_suishen_disable_sentence_alternatives","ascii_mode","traditionalization"}
local function verify(raw, wanted, tweak)
    local n = #raw
    local seg = {start=0,_end=n,selected_index=0,has_tag=function(_,t) return t=="abc" end}
    local flags = {}
    local ctx = {input=raw,caret_pos=n,composition={back=function() return seg end},
        get_option=function(_,k) return flags[k] or false end,get_property=function() return "" end}
    local page = {item("sentence",0,n,("文"):rep(n))}
    for _, name in ipairs({"文章","完美","文明","伟明","外面","维密","网民","闻名"}) do
        table.insert(page,item("phrase",0,2,name))
    end
    if tweak then tweak(page,flags,ctx,seg) end
    local i,out = 0,{}
    yield = function(v) out[#out+1]=v end
    local function step() i=i+1; return page[i] end
    M.func({iter=function() return step end},{engine={context=ctx}})
    local j = 1
    for k,original in ipairs(page) do
        if wanted and k==4 then
            local x=out[j]
            assert(x.type=="suishen_opening" and x.text==wanted and x.start==0,raw)
            assert(x.comment=="\30more\30" and x.text:find("\30",1,true)==nil,raw)
            assert(x._end==utf8.len(wanted) and x._end<n and x.preedit==raw:sub(1,x._end),raw)
            j=j+1
        end
        if not original.skipped then
            assert(out[j]==original,"native entry moved or missing at "..k.." for "..raw)
            j=j+1
        end
    end
    assert(j==#out+1)
    count=count+1
end
for _,s in ipairs({"wmglb","wmglbj","wmglbjggmnb","wmglbjggmnbl"}) do
    verify(s,"我们")
    for _,option in ipairs(blocked) do verify(s,nil,function(_,flags) flags[option]=true end) end
    for i=1,7 do
        for _,kind in ipairs({"user_phrase","user_shortcut","sentence_extra","mixed","simplified"}) do
            verify(s,nil,function(p) p[i].type=kind end)
        end
        verify(s,nil,function(p) p[i].comment="\30more\30" end)
        verify(s,nil,function(p) p[i].real=item("user_phrase",0,p[i]._end,p[i].text) end)
        verify(s,nil,function(p) p[i].text="IME" end)
        verify(s,nil,function(p) p[i].start=1 end)
    end
    verify(s,nil,function(p) p[7].text="我们自己" end)
    verify(s,nil,function(p) p[7].text="我没" end)
    verify(s,nil,function(p) p[6].text="我们" end)
    verify(s,nil,function(p) p[6]._end=#s end)
    verify(s,nil,function(p) p[5]=item("sentence",0,#s,("别"):rep(#s)) end)
    verify(s,nil,function(p) p[1].type="phrase" end)
    verify(s,nil,function(p) p[7],p[8],p[9]=nil,nil,nil end)
    verify(s,nil,function(_,_,c) c.caret_pos=2 end)
    verify(s,nil,function(_,_,_,sg) sg.selected_index=1 end)
    verify(s,nil,function(_,_,_,sg) sg.start=1 end)
    verify(s,"我们",function(p)
        p[8].text="我们"; p[8].skipped=true
        p[9]=item("user_phrase",0,2,"我们")
        p[10]=item("phrase",0,3,"我们")
        p[11]=item("phrase",0,2,"我们","\30more\30")
    end)
end
verify("wbxcm","我不想")
verify("wmygq","我们应该")
verify("wmxwq","我们希望")
for _,bad in ipairs({"wmgl","wmgal","wmglbxxglbxxg","wmnvb","wmlvb","wm1gg","Wmglb","wm'gk","ppwmg","dmwmg"}) do
    verify(bad,nil)
end
local entries=0
for code,text in pairs(require("suishen_frequent_starts")) do
    local len=utf8.len(text)
    assert(len>=2 and len<=#code and #code<=5 and #code-len<=2)
    assert(code:match("^[bcdfghjklmnpqrstvwxyz]+$"))
    for _,x in utf8.codes(text) do assert(x>=0x4e00 and x<=0x9fff) end
    entries=entries+1
end
assert(entries>0)
print(count, "opening checks passed", entries, "lookup entries")
