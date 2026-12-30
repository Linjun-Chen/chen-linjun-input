-- SPDX-License-Identifier: GPL-3.0-or-later
local M = {}
local topics = {
    {anchors = {"集合", "区间", "不等式", "定义域", "值域", "解集"}, phrases = {{text = "取交集", rime_ice = "qujiaoji", double_pinyin_flypy = "qujnji"}, {text = "取并集", rime_ice = "qubingji", double_pinyin_flypy = "qubkji"}, {text = "求交集", rime_ice = "qiujiaoji", double_pinyin_flypy = "qqjnji"}, {text = "求并集", rime_ice = "qiubingji", double_pinyin_flypy = "qqbkji"}, {text = "全体实数", rime_ice = "quantishishu", double_pinyin_flypy = "qrtiuiuu"}}},
    {anchors = {"方程", "两根", "根的和", "多项式", "一次项", "二次项", "同类项", "数列", "等式"}, phrases = {{text = "求出系数", rime_ice = "qiuchuxishu", double_pinyin_flypy = "qqiuxiuu"}, {text = "最高次项", rime_ice = "zuigaocixiang", double_pinyin_flypy = "zvgccixl"}, {text = "代入原式", rime_ice = "dairuyuanshi", double_pinyin_flypy = "ddruyrui"}, {text = "通项公式", rime_ice = "tongxianggongshi", double_pinyin_flypy = "tsxlgsui"}}},
    {anchors = {"分母", "分子", "分数", "通分", "约分", "最简分数"}, phrases = {{text = "写成乘积", rime_ice = "xiechengchengji", double_pinyin_flypy = "xpigigji"}, {text = "先通分", rime_ice = "xiantongfen", double_pinyin_flypy = "xmtsff"}, {text = "再通分", rime_ice = "zaitongfen", double_pinyin_flypy = "zdtsff"}, {text = "取负数", rime_ice = "qufushu", double_pinyin_flypy = "qufuuu"}, {text = "先约分", rime_ice = "xianyuefen", double_pinyin_flypy = "xmytff"}, {text = "代入原式", rime_ice = "dairuyuanshi", double_pinyin_flypy = "ddruyrui"}, {text = "同除以", rime_ice = "tongchuyi", double_pinyin_flypy = "tsiuyi"}}},
    {anchors = {"圆心距", "两个圆的", "两圆相", "半径", "切点", "平分线", "辅助线", "公共点", "公切线", "公共切线", "圆的交点"}, phrases = {{text = "圆相切时", rime_ice = "yuanxiangqieshi", double_pinyin_flypy = "yrxlqpui"}, {text = "圆外切时", rime_ice = "yuanwaiqieshi", double_pinyin_flypy = "yrwdqpui"}, {text = "角的平分线", rime_ice = "jiaodepingfenxian", double_pinyin_flypy = "jndepkffxm"}, {text = "两个圆心", rime_ice = "lianggeyuanxin", double_pinyin_flypy = "llgeyrxb"}}},
}

local function contains(text, token)
    return text:find(token, 1, true) ~= nil
end

local function supported_phrases(schema, code, text)
    local possible = {}
    for _, topic in ipairs(topics) do
        local has_anchor = false
        for _, anchor in ipairs(topic.anchors) do
            if contains(text, anchor) then
                has_anchor = true
                break
            end
        end
        if has_anchor then
            for _, phrase in ipairs(topic.phrases) do
                local spelling = phrase[schema]
                if spelling and contains(code, spelling) and not contains(text, phrase.text) then
                    possible[#possible + 1] = phrase.text
                end
            end
        end
    end
    return possible
end

local function local_change(before, decoded, phrases)
    if #before ~= #decoded or before == decoded then return false end
    for _, phrase in ipairs(phrases) do
        local start, last = decoded:find(phrase, 1, true)
        if start and before:sub(1, start - 1) == decoded:sub(1, start - 1)
            and before:sub(last + 1) == decoded:sub(last + 1) then
            return true
        end
    end
    return false
end

local function alternate(env, raw, compact, segment, first)
    local possible = supported_phrases(env.schema, compact, first.text)
    if #possible == 0 then return end
    if not env.translator then
        env.translator = Component.ScriptTranslator(
            env.engine, "suishen_math_action_variants", "script_translator")
    end
    local translation = env.translator:query(raw, segment)
    if not translation then return end
    for decoded in translation:iter() do
        if decoded.type ~= "sentence" then break end
        if decoded.start == 0 and decoded._end == #raw and local_change(first.text, decoded.text, possible) then
            return decoded
        end
    end
end

-- The main translator retains its original phrase ordering. The set translator
-- may supply a whole sentence only when every changed span has a listed reading.
local set_context = {"不等式", "定义域", "值域", "数轴", "解集", "空集", "取值范围", "取值条件", "两个集合", "集合取", "集合没有", "两个区间", "区间的交", "区间的并", "区间取", "区间没有", "区间的解", "公共元素", "公共部分", "取交集", "取并集", "求交集", "求并集", "方程的", "方程组", "解方程", "集合的交", "集合的并", "闭区间", "开区间"}
local intentional = {"交际活动", "交际圈", "交际能力", "交际关系", "交际舞", "交际费", "人际交际", "工人阶级", "不同阶级", "各个阶级", "阶级变化", "有误解", "误解了", "机场接机"}
local set_rules = {
    {text = "交集", forms = {"交际", "交机", "交寄", "胶剂"}, rime_ice = "jiaoji", double_pinyin_flypy = "jnji"},
    {text = "并集", forms = {"兵即", "病急", "并机", "并及", "并记", "并级"}, rime_ice = "bingji", double_pinyin_flypy = "bkji"},
    {text = "空集", forms = {"空寂", "空机", "控剂", "空级", "空急"}, rime_ice = "kongji", double_pinyin_flypy = "ksji"},
    {text = "解集", forms = {"阶级", "接机", "结集", "结计", "阶极", "解机", "街机", "借机", "借记", "解寄", "解级"}, rime_ice = "jieji", double_pinyin_flypy = "jpji"},
    {text = "闭区间", forms = {"必去见", "必去间", "必区间", "比区间", "闭区见", "闭去见"}, rime_ice = "biqujian", double_pinyin_flypy = "biqujm"},
    {text = "开区间", forms = {"开去见", "开区见"}, rime_ice = "kaiqujian", double_pinyin_flypy = "kdqujm"},
    {text = "无解", forms = {"误解"}, rime_ice = "wujie", double_pinyin_flypy = "wujp"},
}

local function set_anchors(text)
    local found = {}
    for _, token in ipairs(set_context) do
        local first, last = text:find(token, 1, true)
        while first do
            found[#found + 1] = {first, last, token}
            first, last = text:find(token, last + 1, true)
        end
    end
    return found
end

local function set_spans(schema, code, text)
    local spans = {}
    for _, rule in ipairs(set_rules) do
        local spelling = rule[schema]
        if spelling and contains(code, spelling) then
            for _, form in ipairs(rule.forms) do
                local first, last = text:find(form, 1, true)
                while first do
                    spans[#spans + 1] = {first, last, rule.text}
                    first, last = text:find(form, first + 1, true)
                end
            end
        end
    end
    return spans
end

local function valid_set_change(before, decoded, spans, anchors)
    if #before ~= #decoded or before == decoded then return false end
    if contains(decoded, "去交集") or contains(decoded, "去并集") then return false end
    local anchored = false
    for _, anchor in ipairs(anchors) do
        if decoded:sub(anchor[1], anchor[2]) == anchor[3] then
            anchored = true
            break
        end
    end
    if not anchored then return false end
    local substitutions = {}
    for _, span in ipairs(spans) do
        local first, last, text = span[1], span[2], span[3]
        if decoded:sub(first, last) == text then
            local starts = substitutions[last] or {}
            starts[#starts + 1] = first
            substitutions[last] = starts
        end
    end
    local changed = {[0] = 0}
    for pos = 1, #before do
        if changed[pos - 1] and before:byte(pos) == decoded:byte(pos) then
            changed[pos] = changed[pos - 1]
        end
        local starts = substitutions[pos]
        if starts then
            for _, first in ipairs(starts) do
                local previous = changed[first - 1]
                if previous then
                    changed[pos] = math.max(changed[pos] or 0, previous + 1)
                end
            end
        end
    end
    return changed[#before]
end

local function set_alternate(env, raw, compact, segment, first)
    for _, text in ipairs(intentional) do
        if contains(first.text, text) then return end
    end
    local anchors = set_anchors(first.text)
    if #anchors == 0 then return end
    local spans = set_spans(env.schema, compact, first.text)
    if #spans == 0 then return end
    if not env.set_translator then
        env.set_translator = Component.ScriptTranslator(
            env.engine, "suishen_math_set_variants", "script_translator")
    end
    local translation = env.set_translator:query(raw, segment)
    if not translation then return end
    local best, score = nil, 0
    for decoded in translation:iter() do
        if decoded.type ~= "sentence" then break end
        if decoded.start == 0 and decoded._end == #raw then
            local changed = valid_set_change(first.text, decoded.text, spans, anchors)
            if changed and changed > score then
                best, score = decoded, changed
                if score == #spans then break end
            end
        end
    end
    return best
end

-- A collocation may supply a candidate when its syllables align with the actual
-- keystrokes and its differences are all reviewed homophones in that position.
local aligned_xiaohe = {["a"] = "aa", ["ai"] = "ai", ["an"] = "an", ["ang"] = "ah", ["ao"] = "ao", ["ba"] = "ba", ["bai"] = "bd", ["ban"] = "bj", ["bang"] = "bh", ["bao"] = "bc", ["bei"] = "bw", ["ben"] = "bf", ["beng"] = "bg", ["bi"] = "bi", ["bian"] = "bm", ["biang"] = "bl", ["biao"] = "bn", ["bie"] = "bp", ["bin"] = "bb", ["bing"] = "bk", ["bo"] = "bo", ["bu"] = "bu", ["ca"] = "ca", ["cai"] = "cd", ["can"] = "cj", ["cang"] = "ch", ["cao"] = "cc", ["ce"] = "ce", ["cei"] = "cw", ["cen"] = "cf", ["ceng"] = "cg", ["cha"] = "ia", ["chai"] = "id", ["chan"] = "ij", ["chang"] = "ih", ["chao"] = "ic", ["che"] = "ie", ["chen"] = "if", ["cheng"] = "ig", ["chi"] = "ii", ["chong"] = "is", ["chou"] = "iz", ["chu"] = "iu", ["chua"] = "ix", ["chuai"] = "ik", ["chuan"] = "ir", ["chuang"] = "il", ["chui"] = "iv", ["chun"] = "iy", ["chuo"] = "io", ["ci"] = "ci", ["cong"] = "cs", ["cou"] = "cz", ["cu"] = "cu", ["cuan"] = "cr", ["cui"] = "cv", ["cun"] = "cy", ["cuo"] = "co", ["da"] = "da", ["dai"] = "dd", ["dan"] = "dj", ["dang"] = "dh", ["dao"] = "dc", ["de"] = "de", ["dei"] = "dw", ["den"] = "df", ["deng"] = "dg", ["di"] = "di", ["dia"] = "dx", ["dian"] = "dm", ["diao"] = "dn", ["die"] = "dp", ["ding"] = "dk", ["diu"] = "dq", ["dong"] = "ds", ["dou"] = "dz", ["du"] = "du", ["duan"] = "dr", ["dui"] = "dv", ["dun"] = "dy", ["duo"] = "do", ["e"] = "ee", ["ei"] = "ei", ["en"] = "en", ["eng"] = "eg", ["er"] = "er", ["fa"] = "fa", ["fan"] = "fj", ["fang"] = "fh", ["fei"] = "fw", ["fen"] = "ff", ["feng"] = "fg", ["fiao"] = "fn", ["fo"] = "fo", ["fou"] = "fz", ["fu"] = "fu", ["ga"] = "ga", ["gai"] = "gd", ["gan"] = "gj", ["gang"] = "gh", ["gao"] = "gc", ["ge"] = "ge", ["gei"] = "gw", ["gen"] = "gf", ["geng"] = "gg", ["gong"] = "gs", ["gou"] = "gz", ["gu"] = "gu", ["gua"] = "gx", ["guai"] = "gk", ["guan"] = "gr", ["guang"] = "gl", ["gui"] = "gv", ["gun"] = "gy", ["guo"] = "go", ["ha"] = "ha", ["hai"] = "hd", ["han"] = "hj", ["hang"] = "hh", ["hao"] = "hc", ["he"] = "he", ["hei"] = "hw", ["hen"] = "hf", ["heng"] = "hg", ["hong"] = "hs", ["hou"] = "hz", ["hu"] = "hu", ["hua"] = "hx", ["huai"] = "hk", ["huan"] = "hr", ["huang"] = "hl", ["hui"] = "hv", ["hun"] = "hy", ["huo"] = "ho", ["ji"] = "ji", ["jia"] = "jx", ["jian"] = "jm", ["jiang"] = "jl", ["jiao"] = "jn", ["jie"] = "jp", ["jin"] = "jb", ["jing"] = "jk", ["jiong"] = "js", ["jiu"] = "jq", ["ju"] = "ju", ["juan"] = "jr", ["jue"] = "jt", ["jun"] = "jy", ["ka"] = "ka", ["kai"] = "kd", ["kan"] = "kj", ["kang"] = "kh", ["kao"] = "kc", ["ke"] = "ke", ["kei"] = "kw", ["ken"] = "kf", ["keng"] = "kg", ["kong"] = "ks", ["kou"] = "kz", ["ku"] = "ku", ["kua"] = "kx", ["kuai"] = "kk", ["kuan"] = "kr", ["kuang"] = "kl", ["kui"] = "kv", ["kun"] = "ky", ["kuo"] = "ko", ["la"] = "la", ["lai"] = "ld", ["lan"] = "lj", ["lang"] = "lh", ["lao"] = "lc", ["le"] = "le", ["lei"] = "lw", ["leng"] = "lg", ["li"] = "li", ["lia"] = "lx", ["lian"] = "lm", ["liang"] = "ll", ["liao"] = "ln", ["lie"] = "lp", ["lin"] = "lb", ["ling"] = "lk", ["liu"] = "lq", ["lo"] = "lo", ["long"] = "ls", ["lou"] = "lz", ["lu"] = "lu", ["luan"] = "lr", ["lun"] = "ly", ["luo"] = "lo", ["lv"] = "lv", ["lve"] = "lt", ["ma"] = "ma", ["mai"] = "md", ["man"] = "mj", ["mang"] = "mh", ["mao"] = "mc", ["me"] = "me", ["mei"] = "mw", ["men"] = "mf", ["meng"] = "mg", ["mi"] = "mi", ["mian"] = "mm", ["miao"] = "mn", ["mie"] = "mp", ["min"] = "mb", ["ming"] = "mk", ["miu"] = "mq", ["mo"] = "mo", ["mou"] = "mz", ["mu"] = "mu", ["na"] = "na", ["nai"] = "nd", ["nan"] = "nj", ["nang"] = "nh", ["nao"] = "nc", ["ne"] = "ne", ["nei"] = "nw", ["nen"] = "nf", ["neng"] = "ng", ["ni"] = "ni", ["nian"] = "nm", ["niang"] = "nl", ["niao"] = "nn", ["nie"] = "np", ["nin"] = "nb", ["ning"] = "nk", ["niu"] = "nq", ["nong"] = "ns", ["nou"] = "nz", ["nu"] = "nu", ["nuan"] = "nr", ["nuo"] = "no", ["nv"] = "nv", ["nve"] = "nt", ["o"] = "oo", ["ou"] = "ou", ["pa"] = "pa", ["pai"] = "pd", ["pan"] = "pj", ["pang"] = "ph", ["pao"] = "pc", ["pei"] = "pw", ["pen"] = "pf", ["peng"] = "pg", ["pi"] = "pi", ["pian"] = "pm", ["piao"] = "pn", ["pie"] = "pp", ["pin"] = "pb", ["ping"] = "pk", ["po"] = "po", ["pou"] = "pz", ["pu"] = "pu", ["qi"] = "qi", ["qia"] = "qx", ["qian"] = "qm", ["qiang"] = "ql", ["qiao"] = "qn", ["qie"] = "qp", ["qin"] = "qb", ["qing"] = "qk", ["qiong"] = "qs", ["qiu"] = "qq", ["qu"] = "qu", ["quan"] = "qr", ["que"] = "qt", ["qun"] = "qy", ["ran"] = "rj", ["rang"] = "rh", ["rao"] = "rc", ["re"] = "re", ["ren"] = "rf", ["reng"] = "rg", ["ri"] = "ri", ["rong"] = "rs", ["rou"] = "rz", ["ru"] = "ru", ["rua"] = "rx", ["ruan"] = "rr", ["rui"] = "rv", ["run"] = "ry", ["ruo"] = "ro", ["sa"] = "sa", ["sai"] = "sd", ["san"] = "sj", ["sang"] = "sh", ["sao"] = "sc", ["se"] = "se", ["sen"] = "sf", ["seng"] = "sg", ["sha"] = "ua", ["shai"] = "ud", ["shan"] = "uj", ["shang"] = "uh", ["shao"] = "uc", ["she"] = "ue", ["shei"] = "uw", ["shen"] = "uf", ["sheng"] = "ug", ["shi"] = "ui", ["shou"] = "uz", ["shu"] = "uu", ["shua"] = "ux", ["shuai"] = "uk", ["shuan"] = "ur", ["shuang"] = "ul", ["shui"] = "uv", ["shun"] = "uy", ["shuo"] = "uo", ["si"] = "si", ["song"] = "ss", ["sou"] = "sz", ["su"] = "su", ["suan"] = "sr", ["sui"] = "sv", ["sun"] = "sy", ["suo"] = "so", ["ta"] = "ta", ["tai"] = "td", ["tan"] = "tj", ["tang"] = "th", ["tao"] = "tc", ["te"] = "te", ["tei"] = "tw", ["teng"] = "tg", ["ti"] = "ti", ["tian"] = "tm", ["tiao"] = "tn", ["tie"] = "tp", ["ting"] = "tk", ["tong"] = "ts", ["tou"] = "tz", ["tu"] = "tu", ["tuan"] = "tr", ["tui"] = "tv", ["tun"] = "ty", ["tuo"] = "to", ["wa"] = "wa", ["wai"] = "wd", ["wan"] = "wj", ["wang"] = "wh", ["wei"] = "ww", ["wen"] = "wf", ["weng"] = "wg", ["wo"] = "wo", ["wu"] = "wu", ["xi"] = "xi", ["xia"] = "xx", ["xian"] = "xm", ["xiang"] = "xl", ["xiao"] = "xn", ["xie"] = "xp", ["xin"] = "xb", ["xing"] = "xk", ["xiong"] = "xs", ["xiu"] = "xq", ["xu"] = "xu", ["xuan"] = "xr", ["xue"] = "xt", ["xun"] = "xy", ["ya"] = "ya", ["yan"] = "yj", ["yang"] = "yh", ["yao"] = "yc", ["ye"] = "ye", ["yi"] = "yi", ["yin"] = "yb", ["ying"] = "yk", ["yo"] = "yo", ["yong"] = "ys", ["you"] = "yz", ["yu"] = "yu", ["yuan"] = "yr", ["yue"] = "yt", ["yun"] = "yy", ["za"] = "za", ["zai"] = "zd", ["zan"] = "zj", ["zang"] = "zh", ["zao"] = "zc", ["ze"] = "ze", ["zei"] = "zw", ["zen"] = "zf", ["zeng"] = "zg", ["zha"] = "va", ["zhai"] = "vd", ["zhan"] = "vj", ["zhang"] = "vh", ["zhao"] = "vc", ["zhe"] = "ve", ["zhei"] = "vw", ["zhen"] = "vf", ["zheng"] = "vg", ["zhi"] = "vi", ["zhong"] = "vs", ["zhou"] = "vz", ["zhu"] = "vu", ["zhua"] = "vx", ["zhuai"] = "vk", ["zhuan"] = "vr", ["zhuang"] = "vl", ["zhui"] = "vv", ["zhun"] = "vy", ["zhuo"] = "vo", ["zi"] = "zi", ["zong"] = "zs", ["zou"] = "zz", ["zu"] = "zu", ["zuan"] = "zr", ["zui"] = "zv", ["zun"] = "zy", ["zuo"] = "zo"}
local aligned_aliases = {["交集"] = {["交际"] = true, ["交机"] = true, ["交寄"] = true, ["胶剂"] = true}, ["并集"] = {["兵即"] = true, ["病急"] = true, ["并机"] = true, ["并及"] = true, ["并记"] = true, ["并级"] = true}, ["空集"] = {["空寂"] = true, ["空机"] = true, ["控剂"] = true, ["空级"] = true, ["空急"] = true, ["空即"] = true}, ["解集"] = {["阶级"] = true, ["接机"] = true, ["结集"] = true, ["结计"] = true, ["阶极"] = true, ["解机"] = true, ["街机"] = true, ["借机"] = true, ["借记"] = true, ["解寄"] = true, ["解级"] = true, ["解汲"] = true}, ["闭区间"] = {["必去见"] = true, ["必去间"] = true, ["必区间"] = true, ["比区间"] = true, ["闭区见"] = true, ["闭去见"] = true}, ["开区间"] = {["开去见"] = true, ["开区见"] = true, ["开去间"] = true}, ["无解"] = {["误解"] = true}, ["取"] = {["去"] = true}, ["端点"] = {["断电"] = true, ["端电"] = true}, ["为空集"] = {["唯恐级"] = true, ["唯恐急"] = true, ["唯空寂"] = true}, ["为空"] = {["唯恐"] = true, ["唯空"] = true}, ["由"] = {["有"] = true}, ["没有解"] = {["没有接"] = true}}
local aligned_phrases = {
    {rime_ice = {"bu", "deng", "shi", "de", "jie", "ji"}, double_pinyin_flypy = {"bu", "dg", "ui", "de", "jp", "ji"}, parts = {{"不等式的", 4}, {"解集", 2}}},
    {rime_ice = {"fang", "cheng", "de", "jie", "ji"}, double_pinyin_flypy = {"fh", "ig", "de", "jp", "ji"}, parts = {{"方程的", 3}, {"解集", 2}}},
    {rime_ice = {"bu", "deng", "shi", "zu", "de", "jie", "ji"}, double_pinyin_flypy = {"bu", "dg", "ui", "zu", "de", "jp", "ji"}, parts = {{"不等式组的", 5}, {"解集", 2}}},
    {rime_ice = {"jie", "ji", "de", "jiao", "ji"}, double_pinyin_flypy = {"jp", "ji", "de", "jn", "ji"}, parts = {{"解集", 2}, {"的", 1}, {"交集", 2}}},
    {rime_ice = {"jie", "ji", "de", "bing", "ji"}, double_pinyin_flypy = {"jp", "ji", "de", "bk", "ji"}, parts = {{"解集", 2}, {"的", 1}, {"并集", 2}}},
    {rime_ice = {"jie", "ji", "wei", "kong", "ji"}, double_pinyin_flypy = {"jp", "ji", "ww", "ks", "ji"}, parts = {{"解集", 2}, {"为空集", 3}}},
    {rime_ice = {"fang", "cheng", "zu", "wu", "jie"}, double_pinyin_flypy = {"fh", "ig", "zu", "wu", "jp"}, parts = {{"方程组", 3}, {"无解", 2}}},
    {rime_ice = {"gong", "gong", "jie", "ji"}, double_pinyin_flypy = {"gs", "gs", "jp", "ji"}, parts = {{"公共", 2}, {"解集", 2}}},
    {rime_ice = {"ding", "yi", "yu", "qu", "jiao", "ji"}, double_pinyin_flypy = {"dk", "yi", "yu", "qu", "jn", "ji"}, parts = {{"定义域", 3}, {"取", 1}, {"交集", 2}}},
    {rime_ice = {"jie", "ji", "de", "gong", "gong", "bu", "fen"}, double_pinyin_flypy = {"jp", "ji", "de", "gs", "gs", "bu", "ff"}, parts = {{"解集", 2}, {"的公共部分", 5}}},
    {rime_ice = {"qu", "jian", "de", "bing", "ji"}, double_pinyin_flypy = {"qu", "jm", "de", "bk", "ji"}, parts = {{"区间的", 3}, {"并集", 2}}},
    {rime_ice = {"ji", "he", "de", "jiao", "ji"}, double_pinyin_flypy = {"ji", "he", "de", "jn", "ji"}, parts = {{"集合的", 3}, {"交集", 2}}},
    {rime_ice = {"ji", "he", "de", "bing", "ji"}, double_pinyin_flypy = {"ji", "he", "de", "bk", "ji"}, parts = {{"集合的", 3}, {"并集", 2}}},
    {rime_ice = {"qu", "jian", "de", "jiao", "ji"}, double_pinyin_flypy = {"qu", "jm", "de", "jn", "ji"}, parts = {{"区间的", 3}, {"交集", 2}}},
    {rime_ice = {"jiao", "ji", "wei", "kong", "ji"}, double_pinyin_flypy = {"jn", "ji", "ww", "ks", "ji"}, parts = {{"交集", 2}, {"为空集", 3}}},
    {rime_ice = {"jiao", "ji", "shi", "kong", "ji"}, double_pinyin_flypy = {"jn", "ji", "ui", "ks", "ji"}, parts = {{"交集", 2}, {"是", 1}, {"空集", 2}}},
    {rime_ice = {"jiao", "ji", "he", "bing", "ji"}, double_pinyin_flypy = {"jn", "ji", "he", "bk", "ji"}, parts = {{"交集", 2}, {"和", 1}, {"并集", 2}}},
    {rime_ice = {"bi", "qu", "jian", "de", "jiao", "ji"}, double_pinyin_flypy = {"bi", "qu", "jm", "de", "jn", "ji"}, parts = {{"闭区间", 3}, {"的", 1}, {"交集", 2}}},
    {rime_ice = {"kai", "qu", "jian", "de", "jiao", "ji"}, double_pinyin_flypy = {"kd", "qu", "jm", "de", "jn", "ji"}, parts = {{"开区间", 3}, {"的", 1}, {"交集", 2}}},
    {rime_ice = {"kai", "qu", "jian", "de", "bing", "ji"}, double_pinyin_flypy = {"kd", "qu", "jm", "de", "bk", "ji"}, parts = {{"开区间", 3}, {"的", 1}, {"并集", 2}}},
    {rime_ice = {"bi", "qu", "jian", "de", "bing", "ji"}, double_pinyin_flypy = {"bi", "qu", "jm", "de", "bk", "ji"}, parts = {{"闭区间", 3}, {"的", 1}, {"并集", 2}}},
    {rime_ice = {"qu", "jian", "qu", "bing", "ji"}, double_pinyin_flypy = {"qu", "jm", "qu", "bk", "ji"}, parts = {{"区间", 2}, {"取", 1}, {"并集", 2}}},
    {rime_ice = {"qu", "jian", "qu", "jiao", "ji"}, double_pinyin_flypy = {"qu", "jm", "qu", "jn", "ji"}, parts = {{"区间", 2}, {"取", 1}, {"交集", 2}}},
    {rime_ice = {"jie", "ji", "qu", "jiao", "ji"}, double_pinyin_flypy = {"jp", "ji", "qu", "jn", "ji"}, parts = {{"解集", 2}, {"取", 1}, {"交集", 2}}},
    {rime_ice = {"jie", "ji", "qu", "bing", "ji"}, double_pinyin_flypy = {"jp", "ji", "qu", "bk", "ji"}, parts = {{"解集", 2}, {"取", 1}, {"并集", 2}}},
    {rime_ice = {"jie", "ji", "de", "duan", "dian"}, double_pinyin_flypy = {"jp", "ji", "de", "dr", "dm"}, parts = {{"解集", 2}, {"的", 1}, {"端点", 2}}},
    {rime_ice = {"bu", "deng", "shi", "jie", "ji"}, double_pinyin_flypy = {"bu", "dg", "ui", "jp", "ji"}, parts = {{"不等式", 3}, {"解集", 2}}},
    {rime_ice = {"bu", "deng", "shi", "zu", "jie", "ji"}, double_pinyin_flypy = {"bu", "dg", "ui", "zu", "jp", "ji"}, parts = {{"不等式组", 4}, {"解集", 2}}},
    {rime_ice = {"fang", "cheng", "zu", "de", "jie", "ji"}, double_pinyin_flypy = {"fh", "ig", "zu", "de", "jp", "ji"}, parts = {{"方程组的", 4}, {"解集", 2}}},
    {rime_ice = {"fang", "cheng", "jie", "ji"}, double_pinyin_flypy = {"fh", "ig", "jp", "ji"}, parts = {{"方程", 2}, {"解集", 2}}},
    {rime_ice = {"bu", "deng", "shi", "zu", "wu", "jie"}, double_pinyin_flypy = {"bu", "dg", "ui", "zu", "wu", "jp"}, parts = {{"不等式组", 4}, {"无解", 2}}},
    {rime_ice = {"fang", "cheng", "wu", "jie"}, double_pinyin_flypy = {"fh", "ig", "wu", "jp"}, parts = {{"方程", 2}, {"无解", 2}}},
    {rime_ice = {"fang", "cheng", "zu", "de", "gong", "gong", "jie", "ji"}, double_pinyin_flypy = {"fh", "ig", "zu", "de", "gs", "gs", "jp", "ji"}, parts = {{"方程组的公共", 6}, {"解集", 2}}},
    {rime_ice = {"ding", "yi", "yu", "de", "jiao", "ji"}, double_pinyin_flypy = {"dk", "yi", "yu", "de", "jn", "ji"}, parts = {{"定义域的", 4}, {"交集", 2}}},
    {rime_ice = {"ding", "yi", "yu", "qiu", "jiao", "ji"}, double_pinyin_flypy = {"dk", "yi", "yu", "qq", "jn", "ji"}, parts = {{"定义域求", 4}, {"交集", 2}}},
    {rime_ice = {"zhi", "yu", "de", "bing", "ji"}, double_pinyin_flypy = {"vi", "yu", "de", "bk", "ji"}, parts = {{"值域的", 3}, {"并集", 2}}},
    {rime_ice = {"shu", "zhou", "shang", "qu", "jiao", "ji"}, double_pinyin_flypy = {"uu", "vz", "uh", "qu", "jn", "ji"}, parts = {{"数轴上", 3}, {"取", 1}, {"交集", 2}}},
    {rime_ice = {"shu", "zhou", "shang", "qu", "bing", "ji"}, double_pinyin_flypy = {"uu", "vz", "uh", "qu", "bk", "ji"}, parts = {{"数轴上", 3}, {"取", 1}, {"并集", 2}}},
    {rime_ice = {"jie", "ji", "shi", "kong", "ji"}, double_pinyin_flypy = {"jp", "ji", "ui", "ks", "ji"}, parts = {{"解集", 2}, {"是", 1}, {"空集", 2}}},
    {rime_ice = {"jiao", "ji", "shi", "bu", "shi", "kong", "ji"}, double_pinyin_flypy = {"jn", "ji", "ui", "bu", "ui", "ks", "ji"}, parts = {{"交集", 2}, {"是不是", 3}, {"空集", 2}}},
    {rime_ice = {"bing", "ji", "bu", "shi", "kong", "ji"}, double_pinyin_flypy = {"bk", "ji", "bu", "ui", "ks", "ji"}, parts = {{"并集", 2}, {"不是", 2}, {"空集", 2}}},
    {rime_ice = {"bing", "ji", "shi", "kong", "ji"}, double_pinyin_flypy = {"bk", "ji", "ui", "ks", "ji"}, parts = {{"并集", 2}, {"是", 1}, {"空集", 2}}},
    {rime_ice = {"bing", "ji", "wei", "kong", "ji"}, double_pinyin_flypy = {"bk", "ji", "ww", "ks", "ji"}, parts = {{"并集", 2}, {"为空集", 3}}},
    {rime_ice = {"jiao", "ji", "bu", "wei", "kong", "ji"}, double_pinyin_flypy = {"jn", "ji", "bu", "ww", "ks", "ji"}, parts = {{"交集", 2}, {"不", 1}, {"为空集", 3}}},
    {rime_ice = {"jiao", "ji", "yu", "bing", "ji"}, double_pinyin_flypy = {"jn", "ji", "yu", "bk", "ji"}, parts = {{"交集", 2}, {"与", 1}, {"并集", 2}}},
    {rime_ice = {"kong", "ji", "de", "zi", "ji"}, double_pinyin_flypy = {"ks", "ji", "de", "zi", "ji"}, parts = {{"空集", 2}, {"的子集", 3}}},
    {rime_ice = {"kong", "ji", "shi", "zi", "ji"}, double_pinyin_flypy = {"ks", "ji", "ui", "zi", "ji"}, parts = {{"空集", 2}, {"是子集", 3}}},
    {rime_ice = {"kong", "ji", "shi", "ren", "he", "ji", "he"}, double_pinyin_flypy = {"ks", "ji", "ui", "rf", "he", "ji", "he"}, parts = {{"空集", 2}, {"是任何集合", 5}}},
    {rime_ice = {"kong", "ji", "biao", "shi", "wu", "jie"}, double_pinyin_flypy = {"ks", "ji", "bn", "ui", "wu", "jp"}, parts = {{"空集", 2}, {"表示", 2}, {"无解", 2}}},
    {rime_ice = {"jie", "ji", "de", "gong", "gong", "yuan", "su"}, double_pinyin_flypy = {"jp", "ji", "de", "gs", "gs", "yr", "su"}, parts = {{"解集", 2}, {"的公共元素", 5}}},
    {rime_ice = {"jiao", "ji", "de", "duan", "dian"}, double_pinyin_flypy = {"jn", "ji", "de", "dr", "dm"}, parts = {{"交集", 2}, {"的", 1}, {"端点", 2}}},
    {rime_ice = {"jiao", "ji", "de", "yuan", "su"}, double_pinyin_flypy = {"jn", "ji", "de", "yr", "su"}, parts = {{"交集", 2}, {"的元素", 3}}},
    {rime_ice = {"bing", "ji", "de", "yuan", "su"}, double_pinyin_flypy = {"bk", "ji", "de", "yr", "su"}, parts = {{"并集", 2}, {"的元素", 3}}},
    {rime_ice = {"bing", "ji", "de", "duan", "dian"}, double_pinyin_flypy = {"bk", "ji", "de", "dr", "dm"}, parts = {{"并集", 2}, {"的", 1}, {"端点", 2}}},
    {rime_ice = {"kai", "qu", "jian", "de", "duan", "dian"}, double_pinyin_flypy = {"kd", "qu", "jm", "de", "dr", "dm"}, parts = {{"开区间", 3}, {"的", 1}, {"端点", 2}}},
    {rime_ice = {"bi", "qu", "jian", "de", "duan", "dian"}, double_pinyin_flypy = {"bi", "qu", "jm", "de", "dr", "dm"}, parts = {{"闭区间", 3}, {"的", 1}, {"端点", 2}}},
    {rime_ice = {"kai", "qu", "jian", "de", "you", "duan", "dian"}, double_pinyin_flypy = {"kd", "qu", "jm", "de", "yz", "dr", "dm"}, parts = {{"开区间", 3}, {"的右", 2}, {"端点", 2}}},
    {rime_ice = {"bi", "qu", "jian", "de", "zuo", "duan", "dian"}, double_pinyin_flypy = {"bi", "qu", "jm", "de", "zo", "dr", "dm"}, parts = {{"闭区间", 3}, {"的左", 2}, {"端点", 2}}},
    {rime_ice = {"kai", "qu", "jian", "he", "bi", "qu", "jian"}, double_pinyin_flypy = {"kd", "qu", "jm", "he", "bi", "qu", "jm"}, parts = {{"开区间", 3}, {"和", 1}, {"闭区间", 3}}},
    {rime_ice = {"kai", "qu", "jian", "yu", "bi", "qu", "jian"}, double_pinyin_flypy = {"kd", "qu", "jm", "yu", "bi", "qu", "jm"}, parts = {{"开区间", 3}, {"与", 1}, {"闭区间", 3}}},
    {rime_ice = {"bi", "qu", "jian", "he", "kai", "qu", "jian"}, double_pinyin_flypy = {"bi", "qu", "jm", "he", "kd", "qu", "jm"}, parts = {{"闭区间", 3}, {"和", 1}, {"开区间", 3}}},
    {rime_ice = {"bi", "qu", "jian", "yu", "kai", "qu", "jian"}, double_pinyin_flypy = {"bi", "qu", "jm", "yu", "kd", "qu", "jm"}, parts = {{"闭区间", 3}, {"与", 1}, {"开区间", 3}}},
    {rime_ice = {"ban", "kai", "qu", "jian", "de", "jiao", "ji"}, double_pinyin_flypy = {"bj", "kd", "qu", "jm", "de", "jn", "ji"}, parts = {{"半", 1}, {"开区间", 3}, {"的", 1}, {"交集", 2}}},
    {rime_ice = {"ban", "kai", "qu", "jian", "de", "bing", "ji"}, double_pinyin_flypy = {"bj", "kd", "qu", "jm", "de", "bk", "ji"}, parts = {{"半", 1}, {"开区间", 3}, {"的", 1}, {"并集", 2}}},
    {rime_ice = {"kai", "qu", "jian", "bu", "han", "duan", "dian"}, double_pinyin_flypy = {"kd", "qu", "jm", "bu", "hj", "dr", "dm"}, parts = {{"开区间", 3}, {"不含", 2}, {"端点", 2}}},
    {rime_ice = {"bi", "qu", "jian", "bao", "han", "duan", "dian"}, double_pinyin_flypy = {"bi", "qu", "jm", "bc", "hj", "dr", "dm"}, parts = {{"闭区间", 3}, {"包含", 2}, {"端点", 2}}},
    {rime_ice = {"kai", "qu", "jian", "de", "ding", "yi"}, double_pinyin_flypy = {"kd", "qu", "jm", "de", "dk", "yi"}, parts = {{"开区间", 3}, {"的定义", 3}}},
    {rime_ice = {"bi", "qu", "jian", "de", "duan", "zhi"}, double_pinyin_flypy = {"bi", "qu", "jm", "de", "dr", "vi"}, parts = {{"闭区间", 3}, {"的端值", 3}}},
    {rime_ice = {"wan", "zheng", "de", "bi", "qu", "jian"}, double_pinyin_flypy = {"wj", "vg", "de", "bi", "qu", "jm"}, parts = {{"完整的", 3}, {"闭区间", 3}}},
    {rime_ice = {"liang", "ge", "bi", "qu", "jian"}, double_pinyin_flypy = {"ll", "ge", "bi", "qu", "jm"}, parts = {{"两个", 2}, {"闭区间", 3}}},
    {rime_ice = {"liang", "ge", "kai", "qu", "jian"}, double_pinyin_flypy = {"ll", "ge", "kd", "qu", "jm"}, parts = {{"两个", 2}, {"开区间", 3}}},
    {rime_ice = {"yi", "ge", "ban", "kai", "qu", "jian"}, double_pinyin_flypy = {"yi", "ge", "bj", "kd", "qu", "jm"}, parts = {{"一个半", 3}, {"开区间", 3}}},
    {rime_ice = {"xie", "cheng", "bi", "qu", "jian"}, double_pinyin_flypy = {"xp", "ig", "bi", "qu", "jm"}, parts = {{"写成", 2}, {"闭区间", 3}}},
    {rime_ice = {"xie", "cheng", "kai", "qu", "jian"}, double_pinyin_flypy = {"xp", "ig", "kd", "qu", "jm"}, parts = {{"写成", 2}, {"开区间", 3}}},
    {rime_ice = {"zi", "ran", "shu", "ji", "he", "de", "jiao", "ji"}, double_pinyin_flypy = {"zi", "rj", "uu", "ji", "he", "de", "jn", "ji"}, parts = {{"自然数集合的", 6}, {"交集", 2}}},
    {rime_ice = {"bu", "ji", "yu", "jiao", "ji"}, double_pinyin_flypy = {"bu", "ji", "yu", "jn", "ji"}, parts = {{"补集与", 3}, {"交集", 2}}},
    {rime_ice = {"bu", "ji", "yu", "bing", "ji"}, double_pinyin_flypy = {"bu", "ji", "yu", "bk", "ji"}, parts = {{"补集与", 3}, {"并集", 2}}},
    {rime_ice = {"qu", "jiao", "ji", "zai", "qu", "bing", "ji"}, double_pinyin_flypy = {"qu", "jn", "ji", "zd", "qu", "bk", "ji"}, parts = {{"取", 1}, {"交集", 2}, {"再", 1}, {"取", 1}, {"并集", 2}}},
    {rime_ice = {"xian", "qu", "jiao", "ji", "zai", "qu", "bing", "ji"}, double_pinyin_flypy = {"xm", "qu", "jn", "ji", "zd", "qu", "bk", "ji"}, parts = {{"先", 1}, {"取", 1}, {"交集", 2}, {"再", 1}, {"取", 1}, {"并集", 2}}},
    {rime_ice = {"qu", "bing", "ji", "zai", "qu", "jiao", "ji"}, double_pinyin_flypy = {"qu", "bk", "ji", "zd", "qu", "jn", "ji"}, parts = {{"取", 1}, {"并集", 2}, {"再", 1}, {"取", 1}, {"交集", 2}}},
    {rime_ice = {"jiao", "ji", "wei", "kong"}, double_pinyin_flypy = {"jn", "ji", "ww", "ks"}, parts = {{"交集", 2}, {"为空", 2}}, terminal = true},
    {rime_ice = {"jie", "ji", "wei", "kong"}, double_pinyin_flypy = {"jp", "ji", "ww", "ks"}, parts = {{"解集", 2}, {"为空", 2}}, terminal = true},
    {rime_ice = {"jie", "ji", "you", "ruo", "gan", "qu", "jian"}, double_pinyin_flypy = {"jp", "ji", "yz", "ro", "gj", "qu", "jm"}, parts = {{"解集", 2}, {"由", 1}, {"若干区间", 4}}},
    {rime_ice = {"jie", "ji", "you", "duo", "ge", "qu", "jian"}, double_pinyin_flypy = {"jp", "ji", "yz", "do", "ge", "qu", "jm"}, parts = {{"解集", 2}, {"由", 1}, {"多个区间", 4}}},
    {rime_ice = {"jie", "ji", "you", "liang", "ge", "bi", "qu", "jian"}, double_pinyin_flypy = {"jp", "ji", "yz", "ll", "ge", "bi", "qu", "jm"}, parts = {{"解集", 2}, {"由", 1}, {"两个", 2}, {"闭区间", 3}}},
    {rime_ice = {"jie", "ji", "you", "liang", "ge", "kai", "qu", "jian"}, double_pinyin_flypy = {"jp", "ji", "yz", "ll", "ge", "kd", "qu", "jm"}, parts = {{"解集", 2}, {"由", 1}, {"两个", 2}, {"开区间", 3}}},
    {rime_ice = {"jie", "ji", "you", "liang", "ge", "qu", "jian"}, double_pinyin_flypy = {"jp", "ji", "yz", "ll", "ge", "qu", "jm"}, parts = {{"解集", 2}, {"由", 1}, {"两个区间", 4}}},
    {rime_ice = {"bi", "qu", "jian", "zu", "cheng"}, double_pinyin_flypy = {"bi", "qu", "jm", "zu", "ig"}, parts = {{"闭区间", 3}, {"组成", 2}}},
    {rime_ice = {"kai", "qu", "jian", "zu", "cheng"}, double_pinyin_flypy = {"kd", "qu", "jm", "zu", "ig"}, parts = {{"开区间", 3}, {"组成", 2}}},
    {rime_ice = {"qu", "liang", "ge", "ji", "he", "de", "jiao", "ji"}, double_pinyin_flypy = {"qu", "ll", "ge", "ji", "he", "de", "jn", "ji"}, parts = {{"取", 1}, {"两个集合的", 5}, {"交集", 2}}},
    {rime_ice = {"qu", "liang", "ge", "ji", "he", "de", "bing", "ji"}, double_pinyin_flypy = {"qu", "ll", "ge", "ji", "he", "de", "bk", "ji"}, parts = {{"取", 1}, {"两个集合的", 5}, {"并集", 2}}},
    {rime_ice = {"qu", "san", "ge", "ji", "he", "de", "jiao", "ji"}, double_pinyin_flypy = {"qu", "sj", "ge", "ji", "he", "de", "jn", "ji"}, parts = {{"取", 1}, {"三个集合的", 5}, {"交集", 2}}},
    {rime_ice = {"qu", "san", "ge", "ji", "he", "de", "bing", "ji"}, double_pinyin_flypy = {"qu", "sj", "ge", "ji", "he", "de", "bk", "ji"}, parts = {{"取", 1}, {"三个集合的", 5}, {"并集", 2}}},
    {rime_ice = {"kong", "ji", "biao", "shi", "mei", "you", "jie"}, double_pinyin_flypy = {"ks", "ji", "bn", "ui", "mw", "yz", "jp"}, parts = {{"空集", 2}, {"表示", 2}, {"没有解", 3}}},
    {rime_ice = {"fang", "cheng", "zu", "mei", "you", "jie"}, double_pinyin_flypy = {"fh", "ig", "zu", "mw", "yz", "jp"}, parts = {{"方程组", 3}, {"没有解", 3}}},
}
local aligned_index = {rime_ice = {}, double_pinyin_flypy = {}}
for _, phrase in ipairs(aligned_phrases) do
    for schema, groups in pairs(aligned_index) do
        local key = phrase[schema][1]
        local entries = groups[key] or {}
        entries[#entries + 1] = phrase
        groups[key] = entries
    end
end

local function aligned_keys(schema, raw, compact, candidate)
    local preedit = candidate:get_genuine().preedit
    if not preedit:match("^[a-z ']+$") then return end
    local breaks = {}
    local offset = 0
    for part in raw:gmatch("[a-z]+") do
        offset = offset + #part
        breaks[#breaks + 1] = offset
    end
    local keys, boundary = {}, 1
    offset = 0
    for unit in preedit:gmatch("[a-z]+") do
        local expected = unit
        if schema == "double_pinyin_flypy" then
            expected = compact:sub(offset + 1, offset + 2)
            if #expected ~= 2 or (expected ~= unit and aligned_xiaohe[unit] ~= expected) then return end
        elseif compact:sub(offset + 1, offset + #unit) ~= unit then
            return
        end
        offset = offset + #expected
        if not breaks[boundary] or offset > breaks[boundary] then return end
        if offset == breaks[boundary] then boundary = boundary + 1 end
        keys[#keys + 1] = expected
    end
    if offset == #compact then return keys end
end

local function checked_phrase(schema, phrase, keys, text, offsets, start)
    local spelling = phrase[schema]
    local after = start + #spelling
    if after > #offsets or (phrase.terminal and after ~= #offsets) then return end
    for i, code in ipairs(spelling) do
        if keys[start + i - 1] ~= code then return end
    end

    local changes, position = {}, start
    for _, component in ipairs(phrase.parts) do
        local expected, width = component[1], component[2]
        local after = position + width
        local actual = text:sub(offsets[position], offsets[after] - 1)
        if expected ~= actual then
            local aliases = aligned_aliases[expected]
            if not aliases or not aliases[actual] then return end
            changes[#changes + 1] = {position, after, expected}
        end
        position = after
    end
    return changes
end

-- SPDX-License-Identifier: GPL-3.0-or-later
-- A word can replace a reviewed misreading only at matching typed syllables.
-- Context comes from one aligned candidate with its established collocations.
-- Replacements from these rules never become evidence for one another.
local context_rules = {
    {word = "方程", aliases = {["放成"] = true, ["方成"] = true}, left = {"一条", "两条", "三条", "四条", "五条", "六条", "七条", "八条", "九条", "几条", "每条", "那条", "这条", "多条", "数条", "各条", "解出", "求解", "原"}, right = {}, near = {"解集", "交集", "不等式", "未知数", "分母", "实数解", "等号", "无穷多组解", "系数", "求根"}, left_has = {}, rime_ice = {"fang", "cheng"}, double_pinyin_flypy = {"fh", "ig"}},
    {word = "不等式解集", aliases = {["不等世界级"] = true, ["不等世界机"] = true, ["不等世界极"] = true}, left = {"原", "个", "组", "条", "这些", "这类"}, right = {}, near = {}, left_has = {}, rime_ice = {"bu", "deng", "shi", "jie", "ji"}, double_pinyin_flypy = {"bu", "dg", "ui", "jp", "ji"}},
    {word = "不等式解集", aliases = {["不等世界级"] = true, ["不等世界机"] = true, ["不等世界极"] = true}, left = {}, right = {"的公共部分", "可以用", "分成", "在数轴", "写成"}, near = {}, left_has = {}, rime_ice = {"bu", "deng", "shi", "jie", "ji"}, double_pinyin_flypy = {"bu", "dg", "ui", "jp", "ji"}},
    {word = "解集", aliases = {["阶级"] = true, ["阶极"] = true, ["结集"] = true, ["解机"] = true, ["解级"] = true, ["界级"] = true, ["接机"] = true, ["街机"] = true, ["借机"] = true}, left = {"不等式的", "不等式", "方程的", "方程组的", "方程组", "等式的"}, right = {}, near = {}, left_has = {}, rime_ice = {"jie", "ji"}, double_pinyin_flypy = {"jp", "ji"}},
    {word = "解集", aliases = {["阶级"] = true, ["阶极"] = true, ["解级"] = true}, left = {"条件的", "限制的"}, right = {"怎么表示", "怎么求", "要怎么求", "有多少项", "只有一个数", "可以为空", "是空集"}, near = {}, left_has = {"满足"}, rime_ice = {"jie", "ji"}, double_pinyin_flypy = {"jp", "ji"}},
    {word = "解集", aliases = {["阶级"] = true, ["阶极"] = true, ["解级"] = true}, left = {}, right = {}, near = {"方程", "不等式", "闭区间", "开区间", "数轴"}, left_has = {"求得的", "所得的"}, rime_ice = {"jie", "ji"}, double_pinyin_flypy = {"jp", "ji"}},
    {word = "解集", aliases = {["阶级"] = true, ["阶极"] = true, ["解级"] = true}, left = {"最后的", "最终", "所得的", "这个"}, right = {"包含", "包括", "不包含", "不包括", "要排除", "需要排除", "要标到", "的上端点", "的下端点", "的范围", "范围"}, near = {"数轴", "端点", "零点", "开区间", "闭区间", "不等式", "方程", "集合"}, left_has = {}, rime_ice = {"jie", "ji"}, double_pinyin_flypy = {"jp", "ji"}},
    {word = "解集", aliases = {["阶级"] = true, ["阶极"] = true, ["解级"] = true}, left = {"最终", "最后的", "这个", "所得的"}, right = {"要排除", "需要排除", "要标到"}, near = {"最右边的点", "最左边的点", "原点", "零点"}, left_has = {}, rime_ice = {"jie", "ji"}, double_pinyin_flypy = {"jp", "ji"}},
    {word = "数轴", aliases = {["苏州"] = true, ["数周"] = true, ["树轴"] = true}, left = {}, right = {"上", "左边", "右边", "的最", "的右", "的左", "右侧", "左侧", "的原点", "的零点", "最右边", "最左边"}, near = {"解集", "端点", "原点", "零点", "不等式", "一个开区间", "两个区间", "闭区间", "半开区间", "方程"}, left_has = {}, rime_ice = {"shu", "zhou"}, double_pinyin_flypy = {"uu", "vz"}},
    {word = "数轴", aliases = {["苏州"] = true, ["数周"] = true, ["树轴"] = true}, left = {"排除"}, right = {"最右边的点", "最左边的点"}, near = {}, left_has = {"最终", "最后的"}, rime_ice = {"shu", "zhou"}, double_pinyin_flypy = {"uu", "vz"}},
    {word = "数轴", aliases = {["苏州"] = true, ["数周"] = true, ["树轴"] = true}, left = {"用"}, right = {"标出", "标记", "画出"}, near = {"解集", "端点", "不等式", "开区间", "闭区间"}, left_has = {}, rime_ice = {"shu", "zhou"}, double_pinyin_flypy = {"uu", "vz"}},
    {word = "实数解", aliases = {["世俗界"] = true, ["十数节"] = true, ["事舒解"] = true, ["事数解"] = true, ["世数解"] = true, ["实数界"] = true}, left = {"没有", "全部", "所有", "求得", "求出", "无", "唯一的"}, right = {}, near = {"方程", "不等式", "等式", "求根", "取值", "分母"}, left_has = {}, rime_ice = {"shi", "shu", "jie"}, double_pinyin_flypy = {"ui", "uu", "jp"}},
    {word = "并集", aliases = {["并级"] = true, ["并既"] = true, ["丙级"] = true, ["病急"] = true, ["并及"] = true, ["并记"] = true}, left = {"求", "取", "算", "的", "写出"}, right = {}, near = {"两个集合", "三个集合", "元素", "区间", "交集", "解集"}, left_has = {}, rime_ice = {"bing", "ji"}, double_pinyin_flypy = {"bk", "ji"}},
    {word = "交集", aliases = {["叫级"] = true, ["叫极"] = true, ["胶剂"] = true, ["交机"] = true, ["交际"] = true, ["交寄"] = true}, left = {"求", "取", "算", "的", "这个"}, right = {"里", "只有", "包含", "等于", "是", "为空", "的元素"}, near = {"区间", "集合", "元素", "解集", "不等式", "公共部分"}, left_has = {}, rime_ice = {"jiao", "ji"}, double_pinyin_flypy = {"jn", "ji"}},
}

local context_index = {rime_ice = {}, double_pinyin_flypy = {}}
for _, rule in ipairs(context_rules) do
    for schema, index in pairs(context_index) do
        local head = rule[schema][1]
        local rules = index[head] or {}
        rules[#rules + 1] = rule
        index[head] = rules
    end
end

local literal_context = {
    "工人阶级", "阶级关系", "阶级分析", "阶级变化", "各个阶级", "阶级社会",
    "街机旁边", "接机服务", "接机费用", "机场接机", "借记卡",
    "世界级比赛", "世界级作品", "交际圈", "交际活动", "交际能力", "交际舞",
}

local function any_literal(text, patterns)
    for _, pattern in ipairs(patterns) do
        if contains(text, pattern) then return true end
    end
    return false
end

local function boundary_matches(text, patterns, suffix)
    for _, pattern in ipairs(patterns) do
        local actual = suffix and text:sub(-#pattern) or text:sub(1, #pattern)
        if actual == pattern then return true end
    end
    return #patterns == 0
end

local function contextual_changes(schema, keys, text, offsets)
    if any_literal(text, literal_context) then return end
    local result, covered = {}, {}
    for start, key in ipairs(keys) do
        local rules = context_index[schema][key]
        if rules then
            local left = text:sub(offsets[math.max(1, start - 12)], offsets[start] - 1)
            for _, rule in ipairs(rules) do
                local reading = rule[schema]
                local stop = start + #reading
                if offsets[stop] then
                    local word = text:sub(offsets[start], offsets[stop] - 1)
                    local right = text:sub(offsets[stop], offsets[math.min(#offsets, stop + 12)] - 1)
                    local matches = rule.aliases[word]
                        and boundary_matches(left, rule.left, true)
                        and boundary_matches(right, rule.right, false)
                        and (#rule.near == 0 or any_literal(left, rule.near) or any_literal(right, rule.near))
                        and (#rule.left_has == 0 or any_literal(left, rule.left_has))
                    if matches then
                        for index, code in ipairs(reading) do
                            if code ~= keys[start + index - 1] then
                                matches = false
                                break
                            end
                        end
                    end
                    if matches then
                        local previous = result[start]
                        if previous and (previous[2] ~= stop or previous[3] ~= rule.word) then return end
                        for position = start, stop - 1 do
                            if covered[position] and covered[position] ~= start then return end
                            covered[position] = start
                        end
                        result[start] = {start, stop, rule.word}
                    end
                end
            end
        end
    end
    return result
end

local function character_offsets(text)
    local offsets = {}
    for offset in utf8.codes(text) do offsets[#offsets + 1] = offset end
    offsets[#offsets + 1] = #text + 1
    return offsets
end

local function apply_changes(text, offsets, substitutions)
    local parts = {}
    local position = 1
    while position < #offsets do
        local change = substitutions[position]
        if change then
            parts[#parts + 1] = change[3]
            position = change[2]
        else
            parts[#parts + 1] = text:sub(offsets[position], offsets[position + 1] - 1)
            position = position + 1
        end
    end
    return table.concat(parts)
end

local function collocated_sentence(env, raw, compact, source)
    local groups = aligned_index[env.schema]
    if not groups then return end
    local text = source.text
    local size = utf8.len(text)
    if not size or size < 4 then return end
    local keys = aligned_keys(env.schema, raw, compact, source)
    if not keys or #keys ~= size then return end
    local offsets = character_offsets(text)

    local substitutions, covered = {}, {}
    for start, key in ipairs(keys) do
        local phrases = groups[key]
        if phrases then
            for _, phrase in ipairs(phrases) do
                local changes = checked_phrase(env.schema, phrase, keys, text, offsets, start)
                if changes then
                    for _, change in ipairs(changes) do
                        local first, after, word = change[1], change[2], change[3]
                        local seen = substitutions[first]
                        if seen and (seen[2] ~= after or seen[3] ~= word) then return end
                        for pos = first, after - 1 do
                            if covered[pos] and covered[pos] ~= first then return end
                            covered[pos] = first
                        end
                        substitutions[first] = change
                    end
                end
            end
        end
    end
    local changed = next(substitutions) ~= nil
    if changed then
        text = apply_changes(text, offsets, substitutions)
        offsets = character_offsets(text)
    end
    local extras = contextual_changes(env.schema, keys, text, offsets)
    if extras and next(extras) then
        text = apply_changes(text, offsets, extras)
    elseif not changed then
        return
    end
    -- Use a standalone candidate so choosing the corrected text does not learn
    -- the sentence behind the original candidate. Preserve the sentence kind
    -- so downstream filters still recover their usual alternate sentences.
    local result = Candidate("sentence", source.start, source._end, text, "")
    result.preedit = source.preedit
    result.quality = source.quality
    return result
end

function M.init(env)
    env.schema = env.engine.schema.schema_id
end

function M.fini(env)
    if env.translator then env.translator:disconnect() end
    if env.set_translator then env.set_translator:disconnect() end
end

-- Skip the coroutine for unrelated keys. Recheck the live composition in func.
function M.tags_match(_, env)
    local raw = env.engine.context.input
    return #raw >= 12 and #raw <= 82
end

function M.func(input, env)
    local ctx = env.engine.context
    local raw, segment = ctx.input, ctx.composition:back()
    local active = segment and segment.start == 0 and segment._end == #raw and ctx.caret_pos == #raw
        and #raw >= 12 and #raw <= 82 and segment:has_tag("abc") and raw:match("^[a-z][a-z']*$")
        and not ctx:get_option("ascii_mode") and not ctx:get_option("_suishen_private")
        and not ctx:get_option("traditionalization") and not ctx:get_option("_suishen_disable_sentence_alternatives")
    local first, promoted, original, localized = true, nil, nil, nil
    for candidate in input:iter() do
        if first and active and candidate.start == 0 and candidate._end == #raw
            and candidate:get_genuine().type == "sentence" then
            local compact = raw:gsub("'", "")
            local decoded = alternate(env, raw, compact, segment, candidate)
            local repaired = set_alternate(env, raw, compact, segment, decoded or candidate)
            local collocated = collocated_sentence(env, raw, compact, repaired or decoded or candidate)
            if collocated then
                localized = collocated.text
                yield(collocated)
            end
            if repaired and repaired.text ~= localized then
                promoted = repaired.text
                yield(repaired)
            end
            if decoded and decoded.text ~= promoted and decoded.text ~= localized then
                original = decoded.text
                yield(decoded)
            end
        end
        if candidate.text ~= promoted and candidate.text ~= original and candidate.text ~= localized then yield(candidate) end
        first = false
    end
end

return M
