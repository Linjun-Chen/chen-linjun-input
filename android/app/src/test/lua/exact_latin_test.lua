-- SPDX-License-Identifier: GPL-3.0-or-later
-- Run from android/ with Lua 5.4. Set the first argument to another bundled
-- rime/ directory and the second to "baseline" to score an earlier snapshot.
local dir, mode = ...
dir = dir or "app/src/main/assets/rime"
package.path, package.cpath = dir.."/lua/?.lua", ""
rime_api = {get_user_data_dir = function() return dir end}
function Candidate(kind, a, b, text, comment)
    return {type=kind,start=a,_end=b,text=text,comment=comment,
        get_genuine=function(self) return self.original or self end}
end
local discovery, lookup = require("suishen_discovery"), require("suishen_lookup")
local stats = {}
local function check(group, result, label)
    local s = stats[group] or {hits=0, cases=0}
    stats[group] = s
    s.cases = s.cases+1
    if result then s.hits = s.hits+1
    elseif mode ~= "baseline" then error(group.." failed for "..label) end
end
local function run(raw, edit, flags, size, count)
    local opts = {_suishen_mixed_first=true}
    for k,v in pairs(flags or {}) do opts[k]=v end
    local seg = {start=0,_end=#raw,has_tag=function(_,k) return k=="abc" end, selected_index=0}
    local ctx = {input=raw,caret_pos=#raw,composition={back=function() return seg end},
        get_option=function(_, k) return opts[k] or false end}
    local schema = {schema_id="rime_ice", config={get_int=function() return size or 7 end}}
    local list = {}
    for i=1,(count or 11) do list[i]=Candidate("phrase",0,1,utf8.char(0x4E00+i),"") end
    if edit then edit(list,seg,ctx,schema) end
    local original = list
    for _,filter in ipairs({discovery,lookup}) do
        local env = {engine={schema=schema,context=ctx}}
        filter.init(env)
        if filter.tags_match(seg,env) then
            local out, reads = {}, 0
            yield = function(c) out[#out+1]=c end
            local function step(items,prev)
                assert(prev==items[reads], "iterator restarted")
                reads=reads+1
                return items[reads]
            end
            filter.func({iter=function() return step,list end},env)
            assert(reads==#list+1, "translation was truncated or overread")
            list=out
        end
        if filter.fini then filter.fini(env) end
    end
    return list, original
end

local phrases = {"Windows Update","Nintendo Switch","Google Drive","Google Chrome",
    "Microsoft Edge","Google Maps","Android Studio","Apple Watch","MacBook Pro",
    "Microsoft Office","Visual Studio Code","New York City"}
for _,word in ipairs(phrases) do
    local raw=word:lower():gsub(" ","")
    for _,n in ipairs({1,6,7,8,11}) do
        local out, orig = run(raw,nil,nil,7,n)
        check("partial",out[1].text==word and out[1]._end==#raw,raw.."/"..n)
        local ordered=0
        for _,c in ipairs(out) do if c==orig[ordered+1] then ordered=ordered+1 end end
        check("replay", ordered==n,raw.."/"..n)
    end
    for slot=2,7 do
        local out, orig=run(raw,function(p) p[slot]=Candidate("table",0,#raw,word,"native") end)
        local hits, i = 0, 1
        for _,c in ipairs(out) do
            if c.text==word then hits=hits+1 end
            if i==slot then i=i+1 end
            if c==orig[i] then i=i+1 end
        end
        check("visible", out[1].text==word,raw.."/"..slot)
        check("native", out[1]==orig[slot] and hits==1 and i==#orig+1,raw.."/"..slot)
    end
    for _,kind in ipairs({"phrase","sentence","user_phrase","user_table","custom_phrase","suishen_shortcut","shadow"}) do
        for _,slot in ipairs({1,4,7}) do
            local out, orig=run(raw,function(p)
                local e=(kind=="phrase" or kind=="sentence") and #raw or 1
                p[slot]=Candidate(kind=="shadow" and "phrase" or kind,0,e,"王明","")
                if kind=="shadow" then p[slot].original=Candidate("user_phrase",0,e,"王明","") end
            end)
            check("protection",out[1]==orig[1],raw.."/"..kind.."/"..slot)
            if slot==7 then check("boundary",out[7]==orig[7],raw.."/"..kind) end
        end
    end
    for _,k in ipairs({"_suishen_mixed_first","_suishen_disable_mixed_exact","_suishen_disable_latin_rank",
        "_suishen_private","_suishen_disable_lexicon","_suishen_disable_english_completion","ascii_mode","traditionalization"}) do
        local out, orig=run(raw,nil,{[k]=k~="_suishen_mixed_first"})
        check("options",out[1]==orig[1],raw.."/"..k)
    end
    for name, edit in pairs({
        selected=function(_,s) s.selected_index=1 end,
        caret=function(_,_,c) c.caret_pos=#raw-1 end,
        split=function(_,s) s.start=1 end,
        fly=function(_,_,_,s) s.schema_id="double_pinyin_flypy" end,
    }) do
        local out,orig=run(raw, edit)
        check("context",out[1]==orig[1],raw.."/"..name)
    end
end
for _,raw in ipairs({"windowsupdat","nintendoswitc","newyork","api","w","nihao","wangming","sxwck"}) do
    local out, orig=run(raw,function(p) if #raw<6 then p[1]._end=#raw end end)
    check("short",out[1]==orig[1],raw)
end
return stats
