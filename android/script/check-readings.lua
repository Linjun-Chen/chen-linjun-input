-- SPDX-License-Identifier: GPL-3.0-or-later
-- Standalone Lua 5.3+ tests. No Android instance, accounts or user files.
local M = require("suishen_equal_readings")
local privacy = require("suishen_privacy")
local total = 0
local function check(ok)
    total = total + 1
    if not ok then error("failed check "..total, 2) end
end
function Candidate(kind, start, finish, text, comment)
    local c = {type=kind, start=start, _end=finish, text=text, comment=comment}
    function c:get_genuine() return self.primary or self end
    return c
end
local function trial(options)
    local raw = options.raw or "tahuilaile"
    local seg = {start=options.offset or 0, _end=options.finish or #raw,
        has_tag=function(_, tag) return not options.unrelated and tag == "abc" end}
    local ctx = {composition={back=function() return seg end}, input=raw, caret_pos=options.caret or #raw,
        get_option=function(_, key) return options[key] or false end}
    local config = {get_int=function() return options.size or 7 end}
    local env = {engine={schema={schema_id=options.sch or "rime_ice", config=config}, context=ctx}}
    local first=Candidate(options.kind or "sentence", 0, #raw, options.text or "他回来了", "")
    first.preedit=options.preedit or "ta hui lai le"
    first.primary=options.primary
    local native={first}
    for i=2,12 do
        native[i]=(options.extra or {})[i] or Candidate("phrase",0,2,"第"..i,"")
    end
    local input={iter=function()
        local n=0
        return function() n=n+1; return native[n] end
    end}
    local out={}
    function yield(v) out[#out+1]=v end
    if options.privacyFilter then privacy.func(input,env) else M.func(input,env) end
    if not options.privacyFilter then check(out[1]==first and out[2]==native[2] and out[3]==native[3]) end
    return out, native, M.tags_match(seg, env)
end
local function unchanged(o)
    local out, native=trial(o)
    check(#out==#native)
    for i,x in ipairs(native) do check(x==out[i]) end
end
for _,opt in ipairs({"ascii_mode","_suishen_private","traditionalization","_suishen_disable_lexicon",
    "_suishen_disable_sentence_alternatives","unrelated"}) do unchanged({[opt]=true}) end
for _,case in ipairs({
    {sch="melt_eng"}, {size=3}, {size=6}, {size=8}, {size=10}, {offset=2}, {finish=8}, {caret=3},
    {kind="user_phrase"}, {kind="phrase"},{primary=Candidate("user_phrase",0,10,"他回来了","")},
    {raw="thuilaile"}, {raw="tahuilail"}, {raw="tahui'lai'le"}, {raw="tahuilaile2"},
    {text="吉他回来",preedit="ji ta hui lai",raw="jitahuilai"},
    {text="其他地方",preedit="qi ta di fang",raw="qitadifang"},
    {text="他乡有人",preedit="ta xiang you ren",raw="taxiangyouren"},
    {text="他和她",preedit="ta he ta",raw="taheta"},
    {text="他给她",preedit="ta gei ta",raw="tageita"},
    {text="他A了",preedit="ta ai le",raw="taaile"},
    {text="他过来",preedit="ta guo l",raw="taguol"},
    {text="他回来了",preedit="ta hui lai le",raw="tahvldl",sch="double_pinyin_flypy"},
    {text="他回来了",preedit="ta hui lai le",raw="tthvldta",sch="double_pinyin_flypy"},
    {extra={[7]=Candidate("user_table",0,10,"保留","")}},
    {extra={[7]=Candidate("phrase",0,10,"保留","")}},
    {extra={[7]=Candidate("suishen_lexicon",0,10,"保留","")}},
}) do unchanged(case) end
local out, orig, active=trial({})
check(active and #out==14)
check(out[4].text=="她回来了" and out[5].text=="它回来了")
check(out[4].type=="suishen_equal_reading" and out[4].comment=="\31reading")
check(out[4]._end==10 and out[4].start==0 and out[4].preedit=="ta hui lai le")
for i=4,12 do check(out[i+2]==orig[i]) end
local fly=trial({raw="tahvldle",sch="double_pinyin_flypy",_suishen_hide_origin=true})
check(fly[4].text=="她回来了" and fly[4].comment=="\31reading-hidden")
local keep=Candidate("user_phrase",0,10,"常用语","")
local tail=trial({extra={[6]=keep}})
check(#tail==13 and tail[6]==keep and tail[7].text=="她回来了")
local t=Candidate("sentence",0,10,"她回来了","")
local list=trial({extra={[2]=t}})
check(#list==13 and list[2]==t and list[4].text=="它回来了")
local items=trial({extra={[8]=t}})
check(#items==13 and items[4].text=="她回来了")
for _,ok in ipairs({true,false}) do
    local private, original=trial({privacyFilter=true, _suishen_private=true, _suishen_reading_practice=ok})
    check(#private == (ok and 14 or 12))
    for _,c in ipairs(private) do
        check(c.type=="private")
        for _,native in ipairs(original) do check(c~=native) end
    end
    if ok then
        check(private[4].text=="她回来了" and private[4].comment=="\31reading-hidden")
    end
end
for _,size in ipairs({5,7,9}) do
    local active,orig=trial({size=size})
    check(active[4].text=="她回来了" and active[5].text=="它回来了")
    for i=1,3 do check(active[i]==orig[i]) end
    for i=4,12 do check(active[i+2]==orig[i]) end
    local shield=Candidate("user_phrase",0,10,"固定词","")
    unchanged({size=size,extra={[size]=shield}})
    unchanged({size=size,_suishen_private=true})
    unchanged({size=size,_suishen_disable_sentence_alternatives=true})
    local final=trial({size=size,extra={[size-1]=shield}})
    check(final[size-1]==shield and final[size].text=="她回来了" and #final==13)
    for _,practice in ipairs({false,true}) do
        local quiet=trial({size=size,privacyFilter=true,_suishen_private=true,_suishen_reading_practice=practice})
        check(#quiet==(practice and 14 or 12))
        for _,c in ipairs(quiet) do check(c.type=="private") end
        if practice then check(quiet[4].comment=="\31reading-hidden") end
    end
end
print("Reading options",total,"checks passed")
