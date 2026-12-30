-- SPDX-License-Identifier: GPL-3.0-or-later
-- Optional ordering of existing Rime-Ice entries. Aggregate public examples:
-- Tatoeba contributors (CC BY 2.0 FR), CrossWOZ and RiSAWOZ.
-- See the dialogue-composer notices. No messages or history are read here.
-- Writing order uses aggregate co-occurrence counts from UD Chinese GSDSimp train.
-- Peng Qi, Koichi Yasuoka and UD contributors, CC BY-SA 4.0.
-- https://universaldependencies.org/treebanks/zh_gsdsimp/
-- https://creativecommons.org/licenses/by-sa/4.0/
-- Original words and readings from Rime Ice. No sentences or messages stored.
-- Order flag: 1 writing, 2 chat, 3 either. No new candidates are inserted.
local rows = {
    ["bc"] = {"保持", "不错", 2, 2},
    ["bd"] = {"不得", "不到", 6, 2},
    ["bg"] = {"报告", "不过", 2, 3},
    ["bh"] = {"保护", "不会", 3, 2},
    ["bk"] = {"包括", "不可", 2, 2},
    ["bw"] = {"本文", "帮我", 6, 2},
    ["by"] = {"不与", "不要", 2, 2},
    ["bz"] = {"标注", "帮助", 6, 1},
    ["cl"] = {"处理", "出来", 3, 2},
    ["cq"] = {"拆迁", "出去", 5, 2},
    ["cr"] = {"插入", "承认", 2, 1},
    ["ct"] = {"传统", "餐厅", 3, 2},
    ["db"] = {"代表", "都不", 2, 2},
    ["df"] = {"豆腐", "地方", 2, 3},
    ["dy"] = {"对于", "第一", 2, 1},
    ["ff"] = {"非法", "方法", 2, 1},
    ["fj"] = {"附件", "房间", 3, 2},
    ["fs"] = {"方式", "发生", 2, 1},
    ["fx"] = {"分享", "发现", 2, 1},
    ["gs"] = {"公司", "告诉", 3, 2},
    ["gt"] = {"共同", "给他", 3, 2},
    ["gw"] = {"国外", "给我", 2, 2},
    ["gy"] = {"关于", "公园", 7, 1},
    ["hc"] = {"好处", "火车", 3, 3},
    ["hd"] = {"活动", "好的", 3, 2},
    ["hj"] = {"环境", "回家", 3, 2},
    ["hl"] = {"后来", "好了", 3, 2},
    ["hw"] = {"货物", "和我", 2, 2},
    ["hx"] = {"核心", "好像", 3, 2},
    ["hy"] = {"行业", "会议", 4, 1},
    ["hz"] = {"或者", "孩子", 2, 2},
    ["jc"] = {"轿车", "经常", 5, 1},
    ["jd"] = {"监督", "觉得", 4, 2},
    ["jg"] = {"机构", "几个", 6, 2},
    ["js"] = {"精神", "就是", 2, 3},
    ["jy"] = {"具有", "建议", 4, 2},
    ["jz"] = {"戒指", "建筑", 4, 1},
    ["kc"] = {"课程", "开车", 3, 2},
    ["kf"] = {"开发", "咖啡", 5, 2},
    ["kw"] = {"渴望", "看我", 3, 2},
    ["lj"] = {"冷静", "了解", 2, 3},
    ["lk"] = {"来看", "离开", 2, 1},
    ["mf"] = {"免费", "麻烦", 2, 2},
    ["mq"] = {"目前", "母亲", 3, 2},
    ["mt"] = {"每天", "明天", 3, 2},
    ["mz"] = {"满足", "名字", 3, 3},
    ["ng"] = {"能够", "那个", 2, 2},
    ["nn"] = {"牛奶", "你能", 4, 2},
    ["ny"] = {"农业", "你有", 7, 2},
    ["qc"] = {"汽车", "清楚", 3, 2},
    ["ql"] = {"权利", "起来", 2, 2},
    ["qn"] = {"去年", "请你", 7, 2},
    ["qw"] = {"前往", "请问", 2, 2},
    ["qz"] = {"欺诈", "其中", 2, 1},
    ["rc"] = {"人才", "如此", 2, 1},
    ["sd"] = {"上的", "收到", 6, 2},
    ["sf"] = {"守法", "十分", 3, 3},
    ["sn"] = {"三年", "是你", 2, 2},
    ["sq"] = {"申请", "事情", 3, 2},
    ["sw"] = {"所谓", "是我", 2, 2},
    ["tc"] = {"提出", "通常", 2, 1},
    ["td"] = {"土豆", "他的", 2, 2},
    ["tg"] = {"通过", "提供", 2, 2},
    ["tq"] = {"提前", "天气", 2, 2},
    ["wf"] = {"违法", "无法", 2, 3},
    ["wn"] = {"为您", "我能", 7, 2},
    ["ww"] = {"威望", "为我", 4, 2},
    ["wy"] = {"万元", "唯一", 7, 1},
    ["wz"] = {"文章", "我在", 5, 2},
    ["xl"] = {"系列", "下来", 3, 2},
    ["xs"] = {"协商", "学生", 2, 1},
    ["xw"] = {"行为", "希望", 2, 2},
    ["xx"] = {"学校", "谢谢", 5, 2},
    ["yb"] = {"有不", "也不", 3, 2},
    ["yc"] = {"用车", "一次", 4, 2},
    ["yd"] = {"应当", "一点", 5, 2},
    ["yf"] = {"依法", "衣服", 4, 2},
    ["yh"] = {"用户", "银行", 3, 1},
    ["yj"] = {"以及", "已经", 2, 2},
    ["ys"] = {"以上", "也是", 2, 1},
    ["yt"] = {"一条", "一天", 2, 2},
    ["yz"] = {"院长", "一直", 3, 3},
    ["zb"] = {"招标", "准备", 2, 3},
    ["zc"] = {"支持", "这次", 7, 2},
    ["zd"] = {"制度", "知道", 2, 2},
    ["zl"] = {"专利", "这里", 4, 3},
    ["zq"] = {"债券", "之前", 3, 3},
    ["zr"] = {"责任", "自然", 2, 3},
    ["zs"] = {"只是", "这是", 2, 2},
    ["zt"] = {"状态", "昨天", 5, 2},
    ["zx"] = {"执行", "这些", 2, 3},
    ["zy"] = {"资源", "这样", 2, 2},
    ["zz"] = {"作者", "组织", 3, 1},
}
local M = {}
function M.init(env)
    local schema = env.engine.schema
    env.full = schema.schema_id == "rime_ice"
    env.size = schema.config:get_int("menu/page_size") or 7
end

local function match(seg, env)
    if not env.full or env.size < 5 or env.size > 9 then return end
    local ctx = env.engine.context
    local row = rows[ctx.input]
    if not row or row[3] > env.size then return end
    local chat = ctx:get_option("_suishen_chat_initials")
    local writing = ctx:get_option("_suishen_writing_initials")
    if chat == writing or (row[4] == 1 and not writing) or (row[4] == 2 and not chat)
        or not seg or seg.start ~= 0 or seg._end ~= 2 or ctx.caret_pos ~= 2
        or not seg:has_tag("abc") or seg.selected_index > 0
        or ctx:get_option("ascii_mode") or ctx:get_option("traditionalization")
        or ctx:get_option("_suishen_private") or ctx:get_option("_suishen_disable_lexicon") then return end
    return row
end

function M.tags_match(seg, env)
    return match(seg, env) ~= nil
end

function M.func(input, env)
    local row = match(env.engine.context.composition:back(), env)
    if not row then
        for item in input:iter() do yield(item) end
        return
    end
    local step, stream = input:iter()
    local page, safe = {}, true
    for i = 1, row[3] do
        local item = step(stream)
        if not item then break end
        page[i] = item
        local real = item:get_genuine()
        if not real or real.type ~= "phrase" or item.type ~= "phrase"
            or item.start ~= 0 or item._end ~= 2 or item.text ~= real.text
            or (i == 1 and item.text ~= row[1]) then
            safe = false
            break
        end
    end
    -- Keep the original candidates and their learning paths, including the old first.
    if safe and #page == row[3] and page[row[3]].text == row[2] then
        local chosen = table.remove(page, row[3])
        yield(chosen)
    end
    for _, item in ipairs(page) do yield(item) end
    for item in step, stream do yield(item) end
end
return M
