-- SPDX-License-Identifier: GPL-3.0-or-later
local M = {}

-- Closed vocabulary: treating every English dictionary match as a boundary would
-- break ordinary Pinyin syllables. Short acronyms need capitals or delimiters.
local acronyms = {
    ai = "AI", api = "API", apk = "APK", app = "App", asr = "ASR", ci = "CI",
    cpu = "CPU", csv = "CSV", dns = "DNS", gps = "GPS", gpu = "GPU",
    html = "HTML", http = "HTTP", https = "HTTPS", id = "ID", ip = "IP",
    json = "JSON", llm = "LLM", ocr = "OCR", pdf = "PDF", pr = "PR",
    rag = "RAG", ram = "RAM", sdk = "SDK", sql = "SQL", ssh = "SSH", ssl = "SSL",
    tts = "TTS", ui = "UI", url = "URL", usb = "USB", utf = "UTF", vpn = "VPN",
    yaml = "YAML",
}
local words = {
    "android", "backup", "bash", "bug", "build", "cache", "chrome", "commit",
    "debug", "docker", "drive", "excel", "fastboot", "git", "github", "gitlab",
    "gradle", "kotlin", "linux", "log", "markdown", "nginx", "npm", "python", "redis",
    "release", "server", "token", "windows", "word",
}
-- Match established multi-word names atomically. A generic Latin split would
-- also parse common Pinyin sequences as English.
local phrases = {
    androidstudio = "Android Studio",
    githubactions = "GitHub Actions",
    githubissue = "GitHub Issue",
    googledrive = "Google Drive",
    pullrequest = "pull request",
    vscode = "VS Code",
}
local services = { docker = true, redis = true, nginx = true }
local service_suffixes = { fuwu = true, rongqi = true, shili = true, jincheng = true }
local platform_names = { docker = "Docker", redis = "Redis" }
local platform_suffixes = {
    baogao = true, banben = true, jingxiang = true, peizhi = true, wendang = true,
}
local convert_codes = { full = "zhuancheng", flypy = "vrig" }
local formats = { csv = true, json = true, sql = true, yaml = true }
-- Additional names are recognized only when explicitly marked in the input.
local explicit_acronyms = [[
    ADC AR AUC BER CAN CRC DAC DCT DFT DP DPI DVI ECG EEG EMG ESD FFT FIR
    FPGA GCC GUID HDMI IIR JPEG LPC MAE MDCT MSE PCB PCI PID PNG PSNR
    PWM RMS SNR SPI SSIM SVG TCP TID UDP UID UART UUID VGA XML
]]
local explicit_names = {
    autocad = "AutoCAD", cmake = "CMake", displayport = "DisplayPort",
    firefox = "Firefox", javascript = "JavaScript", latex = "LaTeX",
    libreoffice = "LibreOffice", mathjax = "MathJax", mathml = "MathML",
    numpy = "NumPy", onedrive = "OneDrive",
    openai = "OpenAI", pcie = "PCIe", powerpoint = "PowerPoint", powershell = "PowerShell",
    pytorch = "PyTorch", socket = "Socket", tensorflow = "TensorFlow", tex = "TeX", typescript = "TypeScript",
}
local by_initial = {}

local function register(word, casing, explicit_only)
    local key = word:sub(1, 1)
    by_initial[key] = by_initial[key] or {}
    local group = by_initial[key]
    group[#group + 1] = { code = word, casing = casing, explicit_only = explicit_only }
end

for word, casing in pairs(acronyms) do register(word, casing) end
for _, word in ipairs(words) do register(word) end
for code, casing in pairs(phrases) do register(code, casing) end
for acronym in explicit_acronyms:gmatch("%u+") do register(acronym:lower(), acronym, true) end
for code, casing in pairs(explicit_names) do register(code, casing, true) end
for _, group in pairs(by_initial) do
    table.sort(group, function(a, b)
        return #a.code > #b.code or (#a.code == #b.code and a.code < b.code)
    end)
end

function M.init(env)
    env.translator = Component.ScriptTranslator(env.engine, "suishen_mixed_span", "script_translator")
    env.full = env.engine.schema.schema_id == "rime_ice"
end

local function uppercase_boundary(raw, first, last)
    return (first == 1 or not raw:sub(first - 1, first - 1):match("[A-Z]"))
        and not raw:sub(last + 1, last + 1):match("[A-Z]")
end

local function find_terms(raw, full)
    local terms, lower = {}, raw:lower()
    for first = 1, #raw do
        local group_start = #terms + 1
        local group = by_initial[lower:sub(first, first)]
        if group then
            for _, term in ipairs(group) do
                local last = first + #term.code - 1
                if lower:sub(first, last) == term.code then
                    local typed = raw:sub(first, last)
                    -- A Pinyin syllable can start with an apostrophe before a vowel.
                    -- Only a pair of explicit apostrophes marks a Latin boundary.
                    local delimited = first > 1 and last < #raw
                        and raw:sub(first - 1, first - 1) == "'" and raw:sub(last + 1, last + 1) == "'"
                    local marked = delimited or
                        (typed:match("[A-Z]") and uppercase_boundary(raw, first, last))
                    local requires_boundary = not full or term.explicit_only
                    if (requires_boundary and marked) or (not requires_boundary
                        and (#typed >= 3 or typed == term.casing or delimited)) then
                        local text = term.casing or typed
                        if term.explicit_only and not delimited then text = typed end
                        terms[#terms + 1] = {
                            first = first, last = last, code = term.code,
                            text = text, delimited = delimited, marked = marked,
                            -- In Full Pinyin these names extend clause matching.
                            -- Other sentences keep the established spelling path.
                            requires_clause = full and term.explicit_only,
                        }
                    end
                end
            end
        end
        if not full and raw:sub(first, first):match("[A-Z]")
            and (first == 1 or not raw:sub(first - 1, first - 1):match("[A-Z]")) then
            -- A capital run has explicit edges even if its acronym is new.
            local token = raw:sub(first):match("^[A-Z][A-Z]+")
            local known = terms[group_start]
            if token and (not known or known.last ~= first + #token - 1) then
                table.insert(terms, group_start, {
                    first = first, last = first + #token - 1, code = token:lower(), text = token, marked = true,
                })
            end
        end
    end
    return terms
end

function M.read_chinese(translator, code, compare_spelling, expected_length)
    local segment = Segment(0, #code)
    segment.tags = Set({"abc"})
    local translation = translator:query(code, segment)
    if not translation then return end
    local spelling = code:gsub("'", "")
    for cand in translation:iter() do
        if cand._end < #code then break end
        -- A complete span must account for the literal syllables. Do not grab a
        -- prefix, a corrected spelling, or a sentence guessed from initials.
        if cand._end == #code and (not compare_spelling or cand.comment:gsub("[' ]", "") == spelling)
            and (not expected_length or utf8.len(cand.text) == expected_length)
            and cand.text ~= "" and not cand.text:find("[%z\1-\127]") then
            return cand.text
        end
    end
end

local function xiaohe_length(code)
    local length = 0
    for piece in code:gmatch("[^']+") do
        if #piece % 2 ~= 0 then return end
        length = length + #piece // 2
    end
    return length > 0 and length or nil
end

local function read_span(translator, code, full)
    if code:find("[A-Z]") then return end
    if full then return M.read_chinese(translator, code, true) end
    local length = xiaohe_length(code)
    if length then return M.read_chinese(translator, code, false, length) end
end

local function token_set(names)
    local terms = {}
    for name in names:gmatch("%S+") do terms[name] = true end
    return terms
end

-- Use the complete double-pinyin span and a nearby technical term. Keep the
-- engine's original reading as an alternative whenever the context changes it.
local technical_suffixes = {
    gsui = { text = "公式", terms = token_set("latex mathjax mathml tex") },
    jpkz = {
        text = "接口",
        terms = token_set("adc api can dac displayport dp dvi fpga hdmi pci pcie spi uart usb vga"),
    },
    xiuu = { text = "系数", terms = token_set("ar dct dft fft fir iir lpc mdct") },
    vi = { text = "值", terms = token_set("auc ber mae mse psnr rms snr ssim") },
}
local document_formats = token_set("csv html jpeg json pdf png sql svg xml yaml")
local export_objects = { "报告", "报表", "表格", "文件", "数据", "结果", "格式", "文档",
                         "图片", "截图", "配置", "日志", "图标", "记录", "附件", "列表" }
local capture_sources = token_set("adc ecg eeg emg")
local capture_objects = { "样本", "信号", "数据", "波形", "频谱", "序列" }
local link_hosts = token_set("github gitlab googledrive onedrive")
local link_actions = { "添加", "复制", "分享", "点击", "收藏", "发送", "转发", "粘贴", "打开" }
local link_destinations = { "存到", "发给", "贴到", "放到", "保存", "被粘贴", "被复制", "发过来" }
local identifiers = token_set("guid id pid tid uid uuid")
local identifier_subjects = { "订单", "文件", "任务", "用户", "账号", "表单", "消息", "记录", "项目" }

local function starts_with_any(text, choices)
    for _, word in ipairs(choices) do
        if text:sub(1, #word) == word then return true end
    end
end

local function ends_with_any(text, choices)
    for _, word in ipairs(choices) do
        if text:sub(-#word) == word then return true end
    end
end

-- Match a complete clause next to an explicitly typed Latin term. An open-ended
-- replacement of 后在 or 一 would also change valid Chinese sentences.
local clause_actions = {
    ["试"] = {"shi", "ui"}, ["试试"] = {"shishi", "uiui"}, ["试一次"] = {"shiyici", "uiyici"},
    ["重试"] = {"chongshi", "isui"}, ["登录"] = {"denglu", "dglu"}, ["运行"] = {"yunxing", "yyxk"},
    ["连接"] = {"lianjie", "lmjp"}, ["刷新"] = {"shuaxin", "uxxb"}, ["尝试"] = {"changshi", "ihui"},
    ["打开"] = {"dakai", "dakd"}, ["启动"] = {"qidong", "qids"}, ["导出"] = {"daochu", "dciu"},
    ["输入"] = {"shuru", "uuru"}, ["检查"] = {"jiancha", "jmia"}, ["编译"] = {"bianyi", "bmyi"},
    ["安装"] = {"anzhuang", "anvl"}, ["另存"] = {"lingcun", "lkcy"}, ["启用"] = {"qiyong", "qiys"},
    ["导入"] = {"daoru", "dcru"}, ["查看"] = {"chakan", "iakj"}, ["测试"] = {"ceshi", "ceui"},
    ["保存"] = {"baocun", "bccy"}, ["重启"] = {"chongqi", "isqi"}, ["重连"] = {"chonglian", "islm"},
    ["停止"] = {"tingzhi", "tkvi"}, ["上传"] = {"shangchuan", "uhir"}, ["提交"] = {"tijiao", "tijn"},
    ["删除"] = {"shanchu", "ujiu"}, ["退出"] = {"tuichu", "tviu"}, ["关闭"] = {"guanbi", "grbi"},
    ["运行测试"] = {"yunxingceshi", "yyxkceui"}, ["导出文件"] = {"daochuwenjian", "dciuwfjm"},
    ["连接服务"] = {"lianjiefuwu", "lmjpfuwu"}, ["发送到"] = {"fasongdao", "fassdc"},
    ["发送"] = {"fasong", "fass"}, ["完成"] = {"wancheng", "wjig"}, ["恢复"] = {"huifu", "hvfu"},
    ["超时"] = {"chaoshi", "icui"}, ["建立"] = {"jianli", "jmli"}, ["中断"] = {"zhongduan", "vsdr"},
    ["断开"] = {"duankai", "drkd"}, ["更新"] = {"gengxin", "ggxb"}, ["结束"] = {"jieshu", "jpuu"},
    ["生效"] = {"shengxiao", "ugxn"}, ["挂载"] = {"guazai", "gxzd"}, ["用完"] = {"yongwan", "yswj"},
    ["失效"] = {"shixiao", "uixn"}, ["禁用"] = {"jinyong", "jbys"}, ["卸载"] = {"xiezai", "xpzd"},
    ["异常"] = {"yichang", "yiih"}, ["正常"] = {"zhengchang", "vgih"},
}
local clause_subjects = {
    {"连接", "lianjie", "lmjp", "恢复 超时 建立 关闭 中断 断开 失效 异常 正常"},
    {"请求", "qingqiu", "qkqq", "超时 完成 发送 中断 异常"},
    {"文档", "wendang", "wfdh", "删除 更新 保存 导出 上传"},
    {"文件", "wenjian", "wfjm", "删除 更新 保存 导出 导入 上传"},
    {"下载", "xiazai", "xxzd", "完成 停止 中断"}, {"安装", "anzhuang", "anvl", "完成 停止 中断"},
    {"更新", "gengxin", "ggxb", "完成 停止 中断"}, {"部署", "bushu", "buuu", "完成 停止 中断"},
    {"同步", "tongbu", "tsbu", "完成 启动 停止 中断 异常"},
    {"识别", "shibie", "uibp", "完成 停止 结束 异常"},
    {"进程", "jincheng", "jbig", "启动 停止 结束 异常"},
    {"容器", "rongqi", "rsqi", "启动 停止 关闭 重启"},
    {"服务", "fuwu", "fuwu", "启动 停止 关闭 重启 恢复 异常 正常"},
    {"解析", "jiexi", "jpxi", "完成 恢复 超时 异常 正常"},
    {"登录", "denglu", "dglu", "完成 启用 关闭 结束 超时 异常"},
    {"调试", "tiaoshi", "tnui", "启动 启用 关闭 结束"},
    {"接口", "jiekou", "jpkz", "连接 断开 启用 关闭 异常 正常"},
    {"配置", "peizhi", "pwvi", "生效 更新 恢复 删除 保存"},
    {"提交", "tijiao", "tijn", "完成 保存"}, {"启动", "qidong", "qids", "完成 异常 正常"},
    {"预览", "yulan", "yulj", "完成 关闭 结束"},
    {"储存", "chucun", "iucy", "挂载"}, {"存储", "cunchu", "cyiu", "挂载"},
    {"内存", "neicun", "nwcy", "用完"},
}
local prior_actions = {
    "重连", "重启", "重载", "重置", "安装", "卸载", "下载", "更新", "升级", "配置", "部署", "修改", "调整",
    "打开", "关闭", "启动", "启用", "禁用", "退出", "登录", "保存", "清理", "切换", "选择", "连接", "长按",
    "编译", "执行", "写好", "加载", "运行",
}
local time_markers = {
    {"后再", "houzai", "hzzd"}, {"之后再", "zhihouzai", "vihzzd"}, {"以后再", "yihouzai", "yihzzd"},
    {"然后再", "ranhouzai", "rjhzzd"}, {"后", "hou", "hz"}, {"之后", "zhihou", "vihz"},
    {"以后", "yihou", "yihz"},
}
local clause_joiners = {{"再", "zai", "zd"}, {"并", "bing", "bk"}}
local joined_actions = {
    "启动", "检查", "保存", "发送到", "打开", "导入", "运行", "上传", "刷新", "导出", "删除", "查看", "登录",
}

local function index_clauses(spelling)
    local actions, states, joined = {}, {}, {}
    for _, marker in ipairs(time_markers) do
        for action in ("试 试试 试一次 重试 登录 运行 连接 刷新 尝试 打开 启动 导出 输入 检查 编译 安装 另存 启用 " ..
            "导入 查看 测试 保存 重启 重连 停止 上传 提交 删除 退出 关闭 运行测试 导出文件 连接服务"):gmatch("%S+") do
            actions[marker[spelling + 1] .. clause_actions[action][spelling]] = marker[1] .. action
        end
    end
    for _, subject in ipairs(clause_subjects) do
        for action in subject[4]:gmatch("%S+") do
            local completion = (action == "异常" or action == "正常") and "" or "已"
            local code = subject[spelling + 1] .. (completion == "" and "" or "yi") .. clause_actions[action][spelling]
            states[code] = subject[1] .. completion .. action
        end
    end
    for _, connector in ipairs(clause_joiners) do
        for _, action in ipairs(joined_actions) do
            joined[#joined + 1] = {
                code = connector[spelling + 1] .. clause_actions[action][spelling], text = connector[1] .. action,
            }
        end
    end
    return { actions = actions, states = states, joined = joined }
end

local full_clauses, xiaohe_clauses = index_clauses(1), index_clauses(2)

local function read_clause(term, code, left, full, followed_by_term)
    if not term or not term.marked or #code < 4 then return end
    local clauses = full and full_clauses or xiaohe_clauses
    local action = clauses.actions[code]
    if action and ends_with_any(left or "", prior_actions) then return action end
    local state = clauses.states[code]
    if state == "连接已失效" and link_hosts[term.code] then return "链接已失效" end
    if state then return state end
    if followed_by_term then
        for _, tail in ipairs(clauses.joined) do
            if code:sub(-#tail.code) == tail.code then
                state = clauses.states[code:sub(1, -#tail.code - 1)]
                if state then return state .. tail.text end
            end
        end
    end
end

local function technical_prefix(term, code, right)
    if (code == "dciu" or code == "qkdciu") and document_formats[term.code]
        and starts_with_any(right, export_objects) then
        return code == "dciu" and "导出" or "请导出"
    end
    if code == "uzji" and capture_sources[term.code] and starts_with_any(right, capture_objects) then
        return "收集"
    end
end

local function technical_suffix(term, code, reading, left)
    local rule = technical_suffixes[code]
    if rule and rule.terms[term.code] then return rule.text end
    if code == "yzwu" and identifiers[term.code] and ends_with_any(left, identifier_subjects) then
        return "有误"
    end
    if link_hosts[term.code] and code:sub(1, 4) == "lmjp" and reading:sub(1, #"连接") == "连接" then
        local remainder = reading:sub(#"连接" + 1)
        if starts_with_any(remainder, link_destinations) or
            (remainder == "" and ends_with_any(left, link_actions)) then
            return "链接" .. remainder
        end
    end
end

local function build_candidate(raw, translator, full)
    local terms = find_terms(raw, full)
    if #terms == 0 or #terms > 12 then return end
    local readings = {}
    local function slice(first, last)
        return raw:sub(first, last):gsub("^'+", ""):gsub("'+$", "")
    end

    local function span(first, last)
        local code = slice(first, last)
        if code == "" then return "" end
        if readings[code] == nil then
            readings[code] = read_span(translator, code, full) or false
        end
        return readings[code] or nil
    end

    local function with_context(first, before, following)
        local code = slice(first, following.first - 1)
        if code == "zhongqi" and services[following.code] and
            service_suffixes[slice(following.last + 1, #raw)] then
            return "重启"
        end
        local convert_code = full and convert_codes.full or convert_codes.flypy
        if code == convert_code and before and before.code ~= following.code and
            formats[before.code] and formats[following.code] then
            return "转成"
        end
    end

    local function join(left, term, right)
        return (left ~= "" and left .. " " or "") .. term .. (right ~= "" and " " .. right or "")
    end

    local function term_text(term)
        -- Keep command spellings in explicitly delimited spans and ordinary prose.
        local after = slice(term.last + 1, #raw)
        if term.text == term.code and not term.delimited and
            (service_suffixes[after] or platform_suffixes[after]) then
            return platform_names[term.code] or term.text
        end
        return term.text
    end

    local function match(first, index, remaining, has_chinese, previous, previous_left)
        for i = index, #terms do
            local term = terms[i]
            if term.first >= first then
                local code = slice(first, term.first - 1)
                local clause_left = read_clause(previous, code, previous_left, full, term.marked)
                local left = span(first, term.first - 1) or clause_left
                if left then
                    local chinese = has_chinese or left ~= ""
                    local right, right_delimited, literal_right, right_context
                    if remaining > 1 then
                        right, right_delimited, literal_right, right_context =
                            match(term.last + 1, i + 1, remaining - 1, chinese, term, left)
                    end
                    if not right then
                        local tail = slice(term.last + 1, #raw)
                        literal_right = span(term.last + 1, #raw)
                        local clause_right = read_clause(term, tail, left, full)
                        right_context = clause_right ~= nil
                        right = clause_right or literal_right
                        if right == "" and not chinese then right = nil end
                        if not full and right and right == literal_right then
                            right = technical_suffix(term, tail, right, left) or right
                        end
                    end
                    if right and (not term.requires_clause or clause_left or right_context) then
                        local revised = with_context(first, previous, term) or clause_left
                        if not full and not revised then
                            revised = technical_prefix(term, code, right) or
                                (previous and technical_suffix(previous, code, left, ""))
                        end
                        local text = term_text(term)
                        return join(revised or left, text, right), term.delimited or right_delimited,
                            join(left, text, literal_right or right), clause_left ~= nil
                    end
                end
            end
        end
    end

    local text, delimited, literal = match(1, 1, 3, false)
    if text then
        -- A fully spelled Chinese reading has priority over an ambiguous
        -- lowercase match, for example a-pi inside a longer Chinese sentence.
        local chinese_first = (not full or not delimited) and span(1, #raw) ~= nil
        if chinese_first then
            local prefix, suffix = text:match("^([^ ]+) .+ ([^ ]+)$")
            -- Avoid suggesting a term made out of a common syllable and the
            -- first letter of its neighbour, such as bu-gao → bug-ao.
            if not prefix or utf8.len(prefix) < 2 or utf8.len(suffix) < 2 or
                prefix:match("[a-zA-Z]") or suffix:match("[a-zA-Z]") then return end
        end
        return text, chinese_first, literal ~= text and literal or nil
    end
end

function M.func(input, env)
    local ctx = env.engine.context
    local raw = ctx.input
    local segment = ctx.composition:back()
    local candidate, literal, preserve_first
    if env.translator and segment and segment.start == 0 and segment._end == #raw
        and segment:has_tag("abc") and ctx.caret_pos == #raw
        and #raw >= 5 and #raw <= 64 and raw:match("^[A-Za-z][A-Za-z']+$")
        and (env.full or raw:find("[A-Z']")) then
        local text, chinese_first, literal_text = build_candidate(raw, env.translator, env.full)
        if text then
            preserve_first = chinese_first
            candidate = Candidate("suishen_inline_mixed", 0, #raw, text, "")
            candidate.preedit = raw
            if literal_text then
                literal = Candidate("suishen_inline_mixed", 0, #raw, literal_text, "")
                literal.preedit = raw
            end
        end
    end
    local function publish_mixed()
        yield(candidate)
        if literal then yield(literal) end
        candidate = nil
    end

    -- Two tables, or a table and a generated sentence, can spell the same
    -- mixed word. Preserve the leading table entry, its original learnable
    -- object and every distinct spelling or partial composition.
    local leading
    local first = true
    for cand in input:iter() do
        if first and candidate then
            local kind = cand:get_genuine().type
            local keep = cand._end == #raw and (
                preserve_first or kind == "table" or kind == "user_table" or
                kind == "user_phrase" or kind == "user_entry")
            if not keep then
                publish_mixed()
            end
        end
        if first then
            if env.full and cand.start == 0 and cand._end == #raw and
                cand.type == "user_table" and cand.text:find("[A-Za-z]") and
                cand.text:find("[\128-\255]") then
                leading = cand.text
            end
            yield(cand)
        elseif not leading or cand.text ~= leading or cand.start ~= 0 or cand._end ~= #raw or
            (cand.type ~= "user_table" and cand.type ~= "sentence") then
            yield(cand)
        end
        if first and candidate then
            publish_mixed()
        end
        first = false
    end
    if candidate then publish_mixed() end
end

return M
