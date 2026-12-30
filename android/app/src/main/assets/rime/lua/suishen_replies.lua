-- SPDX-License-Identifier: GPL-3.0-or-later
-- Whole, unambiguous conversational spellings. No edit history or clipboard.
local saved = require("suishen_shortcuts")
local M = {}
local initials, full, fly
local function word(group, code)
    if not group then return end
    local _, start = group:find("|" .. code .. "=", 1, true)
    if start then return group:sub(start + 1, group:find("|", start + 1, true) - 1) end
end

-- Listed appointment phrases. The day, part of day and hour are all
-- required. A numeral is always spelled out. Weekdays must be explicit
-- so that zhou san and zhou si never share the same short form.
local appointmentDays={
    jt="今天",jintian="今天",mt="明天",mingtian="明天",ht="后天",houtian="后天",
    zhouyi="周一",zhouer="周二",zhousan="周三",zhousi="周四",zhouwu="周五",zhouliu="周六",zhouri="周日"
}
local appointmentPeriods={zs="早上",zaoshang="早上",sw="上午",shangwu="上午",zw="中午",zhongwu="中午",
    xw="下午",xiawu="下午",ws="晚上",wanshang="晚上"}
local times={
    ["早上"]={wu="五",liu="六",qi="七",ba="八",jiu="九",shi="十"},
    ["上午"]={qi="七",ba="八",jiu="九",shi="十",shiyi="十一"},
    ["中午"]={shiyi="十一",shier="十二",yi="一"},
    ["下午"]={yi="一",liang="两",san="三",si="四",wu="五",liu="六"},
    ["晚上"]={liu="六",qi="七",ba="八",jiu="九",shi="十",shiyi="十一"}
}
local function appointment(s)
    if #s<8 then return end
    local tail
    if s:sub(-4)=="jian" then tail=s:sub(1,-5)
    elseif s:sub(-1)=="j" then tail=s:sub(1,-2)
    else return end
    if tail:sub(-4)=="dian" then tail=tail:sub(1,-5)
    elseif tail:sub(-1)=="d" then tail=tail:sub(1,-2)
    else return end
    local day,rest
    for _,n in ipairs({2,6,7,8}) do
        day=appointmentDays[tail:sub(1,n)]
        if day then rest=tail:sub(n+1);break end
    end
    if not day then return end
    for _,n in ipairs({2,5,7,8}) do
        local part=appointmentPeriods[rest:sub(1,n)]
        if part then
            local number=times[part][rest:sub(n+1)]
            if number then return day..part..number.."点见" end
            return
        end
    end
end

-- Exact, whole syllables only. Keep separate alphabets so "j" can
-- never expand to a time, and a Pinyin prefix cannot finish in Flypy.
-- Keep the small set of components instead of materialising all sentences.
local pinyinTime = {
    dian="dian",
    ban="ban",
    zai="zai",
    day={["jintian"]="今天",["mingtian"]="明天",["houtian"]="后天",["zhouyi"]="周一",["zhouer"]="周二",
        ["zhousan"]="周三",["zhousi"]="周四",["zhouwu"]="周五",["zhouliu"]="周六",["zhouri"]="周日",
        ["xingqiyi"]="星期一",["xingqier"]="星期二",["xingqisan"]="星期三",["xingqisi"]="星期四",["xingqiwu"]="星期五",
        ["xingqiliu"]="星期六",["xingqiri"]="星期日",["xingqitian"]="星期天",["zhoutian"]="周天",},
    dayWidths={6,7,8,9,10},
    period={["zaoshang"]="早上",["shangwu"]="上午",["zhongwu"]="中午",["xiawu"]="下午",["wanshang"]="晚上",},
    periodWidths={5,7,8},
    hour={["yi"]="yi",["liang"]="liang",["san"]="san",["si"]="si",["wu"]="wu",["liu"]="liu",["qi"]="qi",
        ["ba"]="ba",["jiu"]="jiu",["shi"]="shi",["shiyi"]="shiyi",["shier"]="shier",},
    event={["jian"]="见",["jianmian"]="见面",["dao"]="到",["kaihui"]="开会",["kaishi"]="开始",["chufa"]="出发",
        ["jihe"]="集合",["daojia"]="到家",["shangke"]="上课",["shangban"]="上班",["xiaban"]="下班",["xiake"]="下课",
        ["zaijian"]="再见",["pengmian"]="碰面",["kaimen"]="开门",["guanmen"]="关门",["chumen"]="出门",
        ["kaishishangke"]="开始上课",},
    after={["mingtian"]="明天",["houtian"]="后天",["xiaci"]="下次",["xiazhou"]="下周",["xiageyue"]="下个月",
        ["guoliangtian"]="过两天",["guojitian"]="过几天",["wandian"]="晚点",["wanyidian"]="晚一点",
        ["yihuier"]="一会儿",["guoyihuier"]="过一会儿",["denghuier"]="等会儿",["shaohou"]="稍后",["huitou"]="回头",
        ["huiqu"]="回去",["huijia"]="回家",["daojia"]="到家",["daojiayihou"]="到家以后",["daojiahou"]="到家后",
        ["xiaban"]="下班",["xiabanyihou"]="下班以后",["xiabanhou"]="下班后",["xiakeyihou"]="下课以后",
        ["xiakehou"]="下课后",["kaihuideshihou"]="开会的时候",["kaiwanhui"]="开完会",["kaiwanhuihou"]="开完会后",
        ["huihou"]="会后",["dengwohuilai"]="等我回来",["dengnihuilai"]="等你回来",["dengwodaojia"]="等我到家",
        ["dengwoyixia"]="等我一下",["youkong"]="有空",["youkongdeshihou"]="有空的时候",["daoshihou"]="到时候",
        ["chiwanfan"]="吃完饭",["chiwanfanhou"]="吃完饭后",["chiwanfanyihou"]="吃完饭以后",["youshijian"]="有时间",
        ["youshijiandeshihou"]="有时间的时候",},
    action={["shuo"]="说",["shuoba"]="说吧",["shuoyibian"]="说一遍",["shuoyici"]="说一次",["taolun"]="讨论",
        ["taolunyixia"]="讨论一下",["queren"]="确认",["querenyixia"]="确认一下",["lianxi"]="联系",
        ["lianxiwo"]="联系我",["lianxini"]="联系你",["kan"]="看",["kankan"]="看看",["kanyixia"]="看一下",
        ["liao"]="聊",["liaoliao"]="聊聊",["liaoba"]="聊吧",["dadianhua"]="打电话",["huidianhua"]="回电话",
        ["geinidadianhua"]="给你打电话",["huifu"]="回复",["huifuni"]="回复你",["huini"]="回你",["jueding"]="决定",
        ["anpai"]="安排",["chuli"]="处理",["guolai"]="过来",["chufa"]="出发",["huilai"]="回来",["shishi"]="试试",
        ["shiyixia"]="试一下",["shiyici"]="试一次",["shishikan"]="试试看",["fageini"]="发给你",["gaosuwo"]="告诉我",
        ["gaosuni"]="告诉你",["shangliang"]="商量",["shangliangyixia"]="商量一下",["jixu"]="继续",["kaolv"]="考虑",
        ["kaolvyixia"]="考虑一下",["wenwen"]="问问",["jianmian"]="见面",},
}
local flyTime = {
    dian="dm",
    ban="bj",
    zai="zd",
    day={["jbtm"]="今天",["mktm"]="明天",["hztm"]="后天",["vzyi"]="周一",["vzer"]="周二",["vzsj"]="周三",
        ["vzsi"]="周四",["vzwu"]="周五",["vzlq"]="周六",["vzri"]="周日",["xkqiyi"]="星期一",["xkqier"]="星期二",
        ["xkqisj"]="星期三",["xkqisi"]="星期四",["xkqiwu"]="星期五",["xkqilq"]="星期六",["xkqiri"]="星期日",
        ["xkqitm"]="星期天",["vztm"]="周天",},
    dayWidths={4,6},
    period={["zcuh"]="早上",["uhwu"]="上午",["vswu"]="中午",["xxwu"]="下午",["wjuh"]="晚上",},
    periodWidths={4},
    hour={["yi"]="yi",["ll"]="liang",["sj"]="san",["si"]="si",["wu"]="wu",["lq"]="liu",["qi"]="qi",
        ["ba"]="ba",["jq"]="jiu",["ui"]="shi",["uiyi"]="shiyi",["uier"]="shier",},
    event={["jm"]="见",["jmmm"]="见面",["dc"]="到",["kdhv"]="开会",["kdui"]="开始",["iufa"]="出发",["jihe"]="集合",
        ["dcjx"]="到家",["uhke"]="上课",["uhbj"]="上班",["xxbj"]="下班",["xxke"]="下课",["zdjm"]="再见",
        ["pgmm"]="碰面",["kdmf"]="开门",["grmf"]="关门",["iumf"]="出门",["kduiuhke"]="开始上课",},
    after={["mktm"]="明天",["hztm"]="后天",["xxci"]="下次",["xxvz"]="下周",["xxgeyt"]="下个月",["golltm"]="过两天",
        ["gojitm"]="过几天",["wjdm"]="晚点",["wjyidm"]="晚一点",["yihver"]="一会儿",["goyihver"]="过一会儿",
        ["dghver"]="等会儿",["uchz"]="稍后",["hvtz"]="回头",["hvqu"]="回去",["hvjx"]="回家",["dcjx"]="到家",
        ["dcjxyihz"]="到家以后",["dcjxhz"]="到家后",["xxbj"]="下班",["xxbjyihz"]="下班以后",["xxbjhz"]="下班后",
        ["xxkeyihz"]="下课以后",["xxkehz"]="下课后",["kdhvdeuihz"]="开会的时候",["kdwjhv"]="开完会",
        ["kdwjhvhz"]="开完会后",["hvhz"]="会后",["dgwohvld"]="等我回来",["dgnihvld"]="等你回来",["dgwodcjx"]="等我到家",
        ["dgwoyixx"]="等我一下",["yzks"]="有空",["yzksdeuihz"]="有空的时候",["dcuihz"]="到时候",["iiwjfj"]="吃完饭",
        ["iiwjfjhz"]="吃完饭后",["iiwjfjyihz"]="吃完饭以后",["yzuijm"]="有时间",["yzuijmdeuihz"]="有时间的时候",},
    action={["uo"]="说",["uoba"]="说吧",["uoyibm"]="说一遍",["uoyici"]="说一次",["tcly"]="讨论",
        ["tclyyixx"]="讨论一下",["qtrf"]="确认",["qtrfyixx"]="确认一下",["lmxi"]="联系",["lmxiwo"]="联系我",
        ["lmxini"]="联系你",["kj"]="看",["kjkj"]="看看",["kjyixx"]="看一下",["ln"]="聊",["lnln"]="聊聊",
        ["lnba"]="聊吧",["dadmhx"]="打电话",["hvdmhx"]="回电话",["gwnidadmhx"]="给你打电话",["hvfu"]="回复",
        ["hvfuni"]="回复你",["hvni"]="回你",["jtdk"]="决定",["anpd"]="安排",["iuli"]="处理",["gold"]="过来",
        ["iufa"]="出发",["hvld"]="回来",["uiui"]="试试",["uiyixx"]="试一下",["uiyici"]="试一次",["uiuikj"]="试试看",
        ["fagwni"]="发给你",["gcsuwo"]="告诉我",["gcsuni"]="告诉你",["uhll"]="商量",["uhllyixx"]="商量一下",
        ["jixu"]="继续",["kclv"]="考虑",["kclvyixx"]="考虑一下",["wfwf"]="问问",["jmmm"]="见面",},
}

local function calendarPrefix(s, keys)
    for _,n in ipairs(keys.dayWidths) do
        local day=keys.day[s:sub(1,n)]
        if day then
            for _,m in ipairs(keys.periodWidths) do
                local part=keys.period[s:sub(n+1,n+m)]
                if part then return day,part,n+m end
            end
        end
    end
end

local function timeText(s, keys)
    local z=s:find(keys.zai,1,true)
    local dot=s:find(keys.dian,1,true)
    if not z and not dot then return end
    -- A future or completed action allows 再 as an alternative. Never
    -- edit text in the field or replace 在 in the existing first choice.
    if z then
        local thenDo=keys.action[s:sub(z+#keys.zai)]
        if thenDo then
            local before=s:sub(1,z-1)
            local when=keys.after[before]
            if not when then
                local day,part,last=calendarPrefix(before,keys)
                if last==#before then when=day..part end
            end
            if when then return when.."再"..thenDo end
        end
    end
    if not dot then return end
    local day,part,last=calendarPrefix(s,keys)
    if not last or dot<=last+1 then return end
    local number=keys.hour[s:sub(last+1,dot-1)]
    local hour=number and times[part][number]
    if not hour then return end
    local tail=s:sub(dot+#keys.dian)
    local half=tail:sub(1,#keys.ban)==keys.ban
    local event=keys.event[half and tail:sub(#keys.ban+1) or tail]
    if event then return day..part..hour..(half and "点半" or "点")..event end
end

local function timing(s,ctx,double)
    if #s < (double and 8 or 10) then return end
    local text=timeText(s,double and flyTime or pinyinTime)
    if not text or ctx:get_option("_suishen_reply_at_end")
        or ctx:get_option("_suishen_no_chat_guess") or ctx:get_option("suishen_addresses")
        or require("suishen_word_index")(s) then return end
    if double and s:sub(1,2)=="vz" then return text,"weekday" end
    return text,true
end

function M.match(seg, env)
    if not env.chinese or env.size ~= 7 then return end
    local ctx = env.engine.context
    local s = ctx.input
    if #s < 5 or #s > 40 or not seg or seg.start ~= 0 or seg._end ~= #s
        or ctx.caret_pos ~= #s or not seg:has_tag("abc") or not s:match("^[a-z]+$")
        or (seg.selected_index or 0) > 0 then return end
    local double = env.engine.schema.schema_id == "double_pinyin_flypy"
    if double and (#s < 8 or #s > 22 or #s % 2 ~= 0) then return end
    if ctx:get_option("_suishen_hide_replies") or ctx:get_option("_suishen_private")
        or ctx:get_option("ascii_mode") or ctx:get_option("traditionalization")
        or ctx:get_option("_suishen_disable_sentence_alternatives")
        or ctx:get_option("_suishen_disable_lexicon") then return end
    if double then
        if #s >= 10 and #s <= 20 then
            if not fly then fly = require("suishen_replies_fly") end
            local hit = word(fly[s:sub(1,3)..s:sub(-2)], s:sub(4,-3))
            if hit then return hit end
        end
        return timing(s, ctx, true)
    end
    if #s <= 10 then
        if not initials then initials = require("suishen_replies_keys") end
        local hit = word(initials[s:sub(1,2)], s:sub(3))
        if hit then return hit end
    end
    if #s >= 10 then
        if not full then full = require("suishen_replies_full") end
        local hit = word(full[s:sub(1,3)..s:sub(-2)], s:sub(4,-3))
        if hit then return hit end
    end
    if not ctx:get_option("_suishen_reply_at_end") then
        local line=appointment(s)
        if line and not require("suishen_word_index")(s) then return line,true end
    end
    local timed = timing(s, ctx, false)
    if timed then return timed,true end
    -- Street priority changes ranking, not whether listed replies exist.
    -- Guesses remain off in both restricted modes.
    local listedOnly = ctx:get_option("_suishen_no_chat_guess") or ctx:get_option("suishen_addresses")
    if #s>=6 and s:find("[aeiouv]") and (listedOnly or #s>19 or
        s:find("[aeiouv].-[aeiouv].-[aeiouv]")) and not require("suishen_word_index")(s) then
        if not initials then initials=require("suishen_replies_keys") end
        local line = require("suishen_reply_spelling")(s,initials,listedOnly and 1 or 3)
        if line then return line,true end
    end
    if listedOnly or #s>19 then return end
    -- In mixed Pinyin, v after l or n can mean ü. Exact initials have
    -- already won. Only accept an unambiguous listed reply here.
    local shorthand = #s<=10 and s:match("^[bcdfghjklmnpqrstvwxyz]+$")
    if shorthand and (#s<6 or not s:find("[ln]v")) then return true end
    if #s<6 or not s:find("[aeiouv]") then return end
    local spelling=require("suishen_chat_spelling")
    local parsed=spelling.variants(s)
    if parsed then
        if not initials then initials=require("suishen_replies_keys") end
        local line,ambiguous=spelling.listed(parsed,initials)
        if line then return line end
        if ambiguous and not shorthand then return parsed end
    end
    if shorthand then return true end
    local two=spelling.two(s)
    local vowel=s:find("[aeo]")
    if not (two or vowel) or require("suishen_word_index")(s) then return parsed end
    if not initials then initials=require("suishen_replies_keys") end
    if two then
        -- A possible final "xin" can also mean "xi" followed by "n".
        local line,ambiguous=spelling.listed(two,initials)
        if line or ambiguous then return line or parsed end
    end
    if vowel then
        local line,ambiguous=spelling.withVowelInitial(s,initials)
        if line or ambiguous then return line or parsed end
    end
    -- Reuse older predictions first. Never run more than four searches.
    if parsed then return parsed end
    if two and #two<=4 then return two end
end

local function protected(item)
    local src = item:get_genuine()
    if not src then return true end
    for _,kind in ipairs({item.type,src.type}) do
        if kind:match("^user") or kind == "suishen_shortcut" or kind == "custom_phrase" then return true end
    end
    return (item.comment or ""):find("\30more\30",1,true)
        or (item.comment or ""):find("\31user:",1,true)
        or (src.comment or ""):find("\31user:",1,true)
end
-- Keep the first choice, saved items and dedicated street/English entries.
-- Reorder only an unambiguous reply from the bundled book. A guess keeps
-- its old slot. The user's switch restores the old flow entirely.
local function looksLikeRoad(s)
    return #s>=9 and ("路街道巷桥弄坊堤里径胡同段场线厦"):find(s:sub(-3),1,true)
end
local function movable(c,raw,text)
    if not c or c.start~=0 or protected(c) or looksLikeRoad(c.text)
        or c.text:find("[a-zA-Z0-9]") then return false end
    if c.type~="phrase" and c.type~="sentence" and c.type~="completion" then return false end
    -- Never put a spelling in front of a full dictionary match of equal length.
    if c.type=="phrase" and c._end==#raw and #c.text>=#text then return false end
    local real=c:get_genuine()
    return real and real.type==c.type and real.text==c.text and real.start==0 and real._end==c._end
end

local function promote(page,index,raw,text)
    if index<=3 then return end
    local slots={}
    for i=2,index-1 do
        if movable(page[i],raw,text) then slots[#slots+1]=i end
    end
    if #slots==0 or slots[1]>3 then return end
    local item = page[index]
    for j=#slots,1,-1 do
        page[index]=page[slots[j]]
        index=slots[j]
    end
    page[index]=item
end

-- If the last entry might be a road, leave it exactly where it is.
-- Only an unfinished prefix may move to the next page in this case.
local function alternateSlot(page,raw,text)
    for i=6,4,-1 do
        if page[i]._end<#raw and movable(page[i],raw,text) then return i end
    end
end

-- The clock or date can be a question or a value. In Pinyin, 'j' by
-- itself cannot distinguish ji from jiu. Do not promote either answer
-- when the following unit has only its initial or its full spelling.
local function ambiguousTime(raw,text)
    if not raw:find("j",1,true) then return false end
    if raw:find("jd",1,true) and (text:find("几点",1,true) or text:find("九点",1,true)) then return true end
    if raw:find("jh",1,true) and (text:find("几号",1,true) or text:find("九号",1,true)) then return true end
    if raw:find("jf",1,true) and (text:find("几分",1,true) or text:find("九分",1,true)) then return true end
    return false
end

-- A Flypy weekday can produce "Sat." and "Saturday" from just
-- the first four keys. Preserve those slots as well as the first choice.
-- Only the complete, exact time rule supplies this marker.
local weekdays={
    ["周一"]="|Mon.|Monday|", ["周二"]="|Tue.|Tues.|Tuesday|",
    ["周三"]="|Wed.|Wednesday|", ["周四"]="|Thu.|Thur.|Thurs.|Thursday|",
    ["周五"]="|Fri.|Friday|", ["周六"]="|Sat.|Saturday|", ["周日"]="|Sun.|Sunday|",
}
local function weekPrefix(c,raw,text)
    if c._end~=4 or c.start~=0 or #raw<12 or #c.text>9
        or not c.text:match("^[A-Za-z]+%.?$") then return false end
    local day=flyTime.day[raw:sub(1,4)]
    local allowed=day and weekdays[day]
    return allowed and day==text:sub(1,#day) and allowed:find("|"..c.text.."|",1,true)
end

local function can_offer(env, page, raw, text, expanded, early)
    local reserve,existing,hasWeekday
    if #page == 0 then return false end
    for pos,c in ipairs(page) do
        if c.start ~= 0 or protected(c) then return false end
        if c.text:find("[a-zA-Z0-9]") then
            if expanded~="weekday" or not early or not weekPrefix(c,raw,text) then return false end
            hasWeekday=true
        end
        if c.text==text then
            if not early or existing or pos<=3 or c._end~=#raw or (c.type~="phrase" and c.type~="sentence") then return false end
            existing=pos
        end
    end
    local last = page[7]
    if last and not existing then
        -- Only new offers need this extra precaution. A suffix by itself
        -- must never remove a previously available reply in regular mode.
        if hasWeekday then
            -- Reuse only an unfinished, movable Chinese slot. Swapping
            -- this slot to page two never shifts a weekday translation.
            for pos=7,2,-1 do
                local c=page[pos]
                if c._end<#raw and movable(c,raw,text) then reserve=pos;break end
            end
            if not reserve then return false end
        elseif (expanded or env.engine.context:get_option("suishen_addresses"))
            and #last.text >= 9 and ("路街道巷桥弄坊堤里径胡同"):find(last.text:sub(-3),1,true) then
            if not early then return false end
            reserve=alternateSlot(page,raw,text)
            if not reserve then return false end
        end
        -- A translated weekday at the end stays in place. The displaced
        -- item is the verified unfinished Chinese choice at reserve.
        local keepDay = hasWeekday and reserve and last.type == "simplified" and weekPrefix(last,raw,text)
        if not keepDay and last.type ~= "phrase" and last.type ~= "sentence" and last.type ~= "completion" then return false end
        if last.type == "phrase" and last._end == #raw and utf8.len(last.text) >= utf8.len(text) then return false end
    end
    local ctx = env.engine.context
    local option = env.engine.schema.schema_id == "rime_ice" and "_suishen_full_shortcuts" or "_suishen_fly_shortcuts"
    if saved.allowed(ctx,option) then
        local hits = saved.lookup(env,ctx,raw,ctx.composition:back())
        if hits and not hits.exhausted then
            for hit in hits:iter() do
                if hit.start == 0 and hit._end == #raw then return false end
            end
        end
    end
    return not existing,reserve,existing
end

function M.func(input, env, text, exact, expanded)
    local raw = env.engine.context.input
    local step, stream = input:iter()
    local page = {}
    for i = 1, env.size do
        local item = step(stream)
        if not item then break end
        page[i] = item
    end
    local variants = type(text) == "table" and text or nil
    local guessed = text == true or variants ~= nil
    if guessed then
        text = nil
        if #page == 7 and can_offer(env,page,raw,raw) then
            text = require("suishen_chat_predict").choose(raw,page,variants)
            local last = page[7]
            if variants and text and last._end == #raw and last.type ~= "completion"
                and utf8.len(last.text) >= utf8.len(text) then text = nil end
        end
    end
    local early = text and not guessed and not env.engine.context:get_option("_suishen_reply_at_end")
        and (env.engine.schema.schema_id ~= "rime_ice" or not ambiguousTime(raw,text))
    local offer,reserve,existing
    if guessed then offer=text~=nil
    elseif text then offer,reserve,existing=can_offer(env,page,raw,text,expanded,early) end
    if exact and #page == 0 then exact = raw end
    local addWord = exact and require("suishen_word_spot").canOffer(env, page, raw, protected, exact)
    if offer then
        local mark = env.engine.context:get_option("_suishen_hide_origin") and "" or (guessed and "\31sentence" or "\31dictionary")
        local pos = reserve or math.min(7,#page+1)
        local item = Candidate(guessed and "suishen_chat" or "suishen_lexicon",0,#raw,text,mark)
        -- A generated sentence must not hide the exact spelling we
        -- just taught. Keep the entire genuine page and offer it next.
        if guessed and not exact and require("suishen_whole_terms").keepReading(page,raw,env) then
            page[#page+1]=item
        elseif reserve then
            page[#page+1]=page[pos]
            page[pos]=item
        else
            table.insert(page,pos,item)
        end
        if early then promote(page,pos,raw,text) end
    elseif existing then
        promote(page,existing,raw,text)
    end
    if addWord then
        local mark = env.engine.context:get_option("_suishen_hide_origin") and "" or "\31dictionary"
        table.insert(page,math.min(env.size, #page + 1), Candidate("suishen_english_word",0,#raw,exact,mark))
    end
    local extra
    if guessed and not offer and not existing and not exact and not addWord and #raw <= 9
        and env.engine.schema.schema_id == "rime_ice" then
        extra = require("suishen_whole_terms").after_missed_guess(page,raw,env)
        if extra then
            local mark = env.engine.context:get_option("_suishen_hide_origin") and "" or "\31dictionary"
            table.insert(page,7,Candidate("suishen_lexicon",0,#raw,extra,mark))
        end
    end
    for _,item in ipairs(page) do yield(item) end
    for item in step, stream do
        local duplicate = (offer and item.text == text) or (addWord and item.text == exact) or (extra and item.text == extra)
        if not duplicate or item.start ~= 0 or item._end ~= #raw or protected(item) then
            yield(item)
        end
    end
end
return M
