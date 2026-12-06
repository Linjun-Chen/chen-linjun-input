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
-- Only recognized capitalized or explicitly separated terms can affect Xiaohe.
local xiaohe_acronyms = [[
    ADC AR AUC BER CAN CRC DAC DCT DFT DP DPI DVI ECG EEG EMG ESD FFT FIR
    FPGA GCC GUID HDMI IIR JPEG LPC MAE MDCT MSE PCB PCI PID PNG PSNR
    PWM RMS SNR SPI SSIM SVG TCP TID UDP UID UART UUID VGA XML
]]
local xiaohe_names = {
    autocad = "AutoCAD", cmake = "CMake", displayport = "DisplayPort",
    firefox = "Firefox", javascript = "JavaScript", latex = "LaTeX",
    libreoffice = "LibreOffice", mathjax = "MathJax", mathml = "MathML",
    numpy = "NumPy", onedrive = "OneDrive",
    openai = "OpenAI", pcie = "PCIe", powerpoint = "PowerPoint", powershell = "PowerShell",
    pytorch = "PyTorch", tensorflow = "TensorFlow", tex = "TeX", typescript = "TypeScript",
}
local by_initial = {}

local function register(word, casing, xiaohe_only)
    local key = word:sub(1, 1)
    by_initial[key] = by_initial[key] or {}
    local group = by_initial[key]
    group[#group + 1] = { code = word, casing = casing, xiaohe_only = xiaohe_only }
end

for word, casing in pairs(acronyms) do register(word, casing) end
for _, word in ipairs(words) do register(word) end
for code, casing in pairs(phrases) do register(code, casing) end
for acronym in xiaohe_acronyms:gmatch("%u+") do register(acronym:lower(), acronym, true) end
for code, casing in pairs(xiaohe_names) do register(code, casing, true) end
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
                if (not full or not term.xiaohe_only) and lower:sub(first, last) == term.code then
                    local typed = raw:sub(first, last)
                    -- A Pinyin syllable can start with an apostrophe before a vowel.
                    -- Only a pair of explicit apostrophes marks a Latin boundary.
                    local delimited = first > 1 and last < #raw
                        and raw:sub(first - 1, first - 1) == "'" and raw:sub(last + 1, last + 1) == "'"
                    local marked = delimited or
                        (typed:match("[A-Z]") and uppercase_boundary(raw, first, last))
                    if (full and (#typed >= 3 or typed == term.casing or delimited))
                        or (not full and marked) then
                        local text = term.casing or typed
                        if term.xiaohe_only and not delimited then text = typed end
                        terms[#terms + 1] = {
                            first = first, last = last, code = term.code,
                            text = text, delimited = delimited,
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
                    first = first, last = first + #token - 1, code = token:lower(), text = token,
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

    local function match(first, index, remaining, has_chinese, previous)
        for i = index, #terms do
            local term = terms[i]
            if term.first >= first then
                local left = span(first, term.first - 1)
                if left then
                    local chinese = has_chinese or left ~= ""
                    local right, right_delimited, literal_right
                    if remaining > 1 then
                        right, right_delimited, literal_right =
                            match(term.last + 1, i + 1, remaining - 1, chinese, term)
                    end
                    if not right then
                        right = span(term.last + 1, #raw)
                        if right == "" and not chinese then right = nil end
                        if right and not full then
                            literal_right = right
                            right = technical_suffix(term, slice(term.last + 1, #raw), right, left) or right
                        end
                    end
                    if right then
                        local revised = with_context(first, previous, term)
                        if not full and not revised then
                            local code = slice(first, term.first - 1)
                            revised = technical_prefix(term, code, right) or
                                (previous and technical_suffix(previous, code, left, ""))
                        end
                        local text = term_text(term)
                        return join(revised or left, text, right), term.delimited or right_delimited,
                            join(left, text, literal_right or right)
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
        yield(cand)
        if first and candidate then
            publish_mixed()
        end
        first = false
    end
    if candidate then publish_mixed() end
end

return M
