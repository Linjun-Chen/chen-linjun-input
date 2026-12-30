-- SPDX-License-Identifier: GPL-3.0-or-later
-- Run from the Android project root with Lua 5.3+. Offline assets only.
local function test(source, root)
    local out, tests, flags = {}, 0, {}
    local function candidate(kind, start, finish, text)
        return {type=kind, text=text, start=start, _end=finish, preedit=text,
            get_genuine=function(self) return self end}
    end
    local harness=setmetatable({
        rime_api={get_user_data_dir=function() return root end},
        Candidate=candidate, yield=function(c) out[#out+1]=c.text end,
        require=function(name)
            if name=="suishen_airports" then return dofile(root .. "/lua/suishen_airports.lua") end
            assert(name=="suishen_discovery")
            return {place_names=function(_, k, add)
                if k=="xinchenglu" then for i=1,8 do add("同音地名"..i) end end
            end}
        end
    },{__index=_G})
    local lookup=assert(load(source, "lookup", "t", harness))()
    local seg={start=0,_end=0,has_tag=function(_,tag) return tag=="abc" end}
    local ctx={composition={back=function() return seg end},get_option=function(_,k) return flags[k] or false end}
    local env={engine={context=ctx,schema={schema_id="rime_ice"}}}
    local function expect(b) tests=tests+1;assert(b,"failed lookup case #"..tests.." on "..ctx.input.." got "..table.concat(out," | ")) end
    local function try(raw, user, moved)
        out={}
        ctx.input=raw; ctx.caret_pos=#raw-(moved and 1 or 0); seg._end=#raw
        local native={candidate(user and "user_phrase" or "phrase",0,#raw,"本地已有"),candidate("phrase",0,#raw,"常用")}
        local i=0
        lookup.func({iter=function() return function() i=i+1; return native[i] end end},env)
        local seen={}
        for _,word in ipairs(out) do assert(not seen[word]);seen[word]=true end
        expect(seen["本地已有"] and seen["常用"])
        if user then expect(out[1]=="本地已有") end
        return seen
    end
    lookup.init(env)
    for _,p in ipairs({
        {"pphuawei","Huawei"},{"dmde","德国"},{"dmde","dmde"},{"dmsyx","三亚凤凰国际机场"},
        {"dmkairport","曼谷廊曼国际机场"},{"dmkairport","K50 Airport"},{"dmkjichang","曼谷廊曼国际机场"},
        {"ppgpaints","PPG Paints"},{"dmitrov","德米特罗夫"},{"dmdmitrov","Dmitrov"},
        {"dmax","DMAX"},{"ppdmax","DMAX"},{"dmdmkairport","Don Mueang International Airport"},
        {"ppshenzhenshishijinsuliaobaozhuangzhipinyouxiangongsi","深圳市时进塑料包装制品有限公司"},
        {"dmkyivnationaluniversityofconstructionandarchitecture","基辅国立建筑工业大学"}
    })do
        for _,real in ipairs({false,true})do
            local seen=try(p[1],real,false)
            expect(seen[p[2]])
            if p[1]=="dmde" then expect(out[2]=="德国") end
        end
        for _,flag in ipairs({"_suishen_private","_suishen_disable_lexicon","_suishen_disable_latin_rank","ascii_mode","traditionalization"}) do
            flags[flag]=true
            try(p[1],false,false)
            expect(#out==2)
            flags[flag]=false
        end
        try(p[1],false,true)
        expect(#out==2)
    end
    for _,k in ipairs({"p","pp","dm","dm"..string.rep("m",53),string.rep("k",53),"dm_foo","dm3syx"})do
        try(k,false,false);expect(#out==2)
    end
    lookup.fini(env)
    return tests
end
if ...=="embed" then return test end
local root="app/src/main/assets/rime"
local file=assert(io.open(root.."/lua/suishen_lookup.lua","rb"))
local source=file:read("*a")
file:close()
print(test(source,root),"lookup checks passed")
