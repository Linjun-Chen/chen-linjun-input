-- SPDX-License-Identifier: GPL-3.0-or-later
local symbols = {
    rime_ice = {
        pingfangfuhao = "²",
        lifangfuhao = "³",
        chenghao = "×",
        chuhao = "÷",
        jiahao = "+",
        jianhao = "−",
        denghao = "=",
        budengyu = "≠",
        dayudengyu = "≥",
        xiaoyudengyu = "≤",
        yuedengyu = "≈",
        yuanzhoulv = "π",
        wuqiongda = "∞",
        zuokuohao = "(",
        youkuohao = ")",
        fenshuxian = "/",
        qiuhefuhao = "∑",
        jifenfuhao = "∫",
        pingfang = "²", lifang = "³",
        genhao = "√", chengfafuhao = "×", chufafuhao = "÷", zhengfuhao = "±",
    },
    double_pinyin_flypy = {
        pkfhfuhc = "²",
        lifhfuhc = "³",
        ighc = "×",
        iuhc = "÷",
        jxhc = "+",
        jmhc = "−",
        dghc = "=",
        budgyu = "≠",
        dayudgyu = "≥",
        xnyudgyu = "≤",
        ytdgyu = "≈",
        yrvzlv = "π",
        wuqsda = "∞",
        zokohc = "(",
        yzkohc = ")",
        ffuuxm = "/",
        qqhefuhc = "∑",
        jifffuhc = "∫",
        pkfh = "²", lifh = "³",
        gfhc = "√", igfafuhc = "×", iufafuhc = "÷", vgfuhc = "±",
    },
}

local primary_shortcuts = {
    rime_ice = {
        pingfangfuhao = true, lifangfuhao = true,
        chengfafuhao = true, chufafuhao = true, zhengfuhao = true,
        qiuhefuhao = true, jifenfuhao = true,
    },
    double_pinyin_flypy = {
        pkfhfuhc = true, lifhfuhc = true,
        igfafuhc = true, iufafuhc = true, vgfuhc = true,
        qqhefuhc = true, jifffuhc = true,
    },
}

local scripts = {
    rime_ice = {depingfang = "²", delifang = "³"},
    double_pinyin_flypy = {depkfh = "²", delifh = "³"},
}

local number_codes = {
    rime_ice = {
        digits = {"ling", "yi", "er", "san", "si", "wu", "liu", "qi", "ba", "jiu"},
        ten = "shi", powers = {"cifang", "cimi"}, superscript = "shangbiao", subscript = "xiabiao",
    },
    double_pinyin_flypy = {
        digits = {"lk", "yi", "er", "sj", "si", "wu", "lq", "qi", "ba", "jq"},
        ten = "ui", powers = {"cifh", "cimi"}, superscript = "uhbn", subscript = "xxbn",
    },
}

local superscript = {"⁰", "¹", "²", "³", "⁴", "⁵", "⁶", "⁷", "⁸", "⁹"}
local subscript = {"₀", "₁", "₂", "₃", "₄", "₅", "₆", "₇", "₈", "₉"}

for schema, spelling in pairs(number_codes) do
    local endings = scripts[schema]
    local commands = symbols[schema]
    local primary = primary_shortcuts[schema]
    for number = 0, 99 do
        local tens = math.floor(number / 10)
        local ones = number % 10
        local code = spelling.digits[ones + 1]
        local upper, lower = superscript[ones + 1], subscript[ones + 1]
        if tens > 0 then
            local prefix = tens == 1 and "" or spelling.digits[tens + 1]
            code = prefix .. spelling.ten .. (ones == 0 and "" or code)
            upper = superscript[tens + 1] .. upper
            lower = subscript[tens + 1] .. lower
        end
        for _, suffix in ipairs(spelling.powers) do
            local positive = "de" .. code .. suffix
            local negative = "defu" .. code .. suffix
            endings[positive], endings[negative] = upper, "⁻" .. upper
        end
        local upper_index = spelling.superscript .. code
        local negative_upper = spelling.superscript .. "fu" .. code
        local lower_index = spelling.subscript .. code
        local negative_lower = spelling.subscript .. "fu" .. code
        endings[upper_index], endings[negative_upper] = upper, "⁻" .. upper
        endings[lower_index], endings[negative_lower] = lower, "₋" .. lower
    end
    for spelling, script in pairs(endings) do
        commands[spelling] = script
        primary[spelling] = true
    end
end

local function init(env)
    local schema = env.engine.schema.schema_id
    env.symbols = symbols[schema] or {}
    env.primary_shortcuts = primary_shortcuts[schema] or {}
    env.scripts = scripts[schema] or {}
end

local function variable_script(context, code, endings)
    -- Exact script names let users keep the variable in the same composition.
    local variable, spelling = code:match("^([A-Za-z])'?([a-z]+)$")
    if not variable or not endings[spelling] then return end
    local segment = context.composition:back()
    if segment and segment.start == 0 and segment._end == #code then
        return variable .. endings[spelling]
    end
end

local function suggest(input, env)
    local context = env.engine.context
    local code = context.input
    local symbol
    if context.caret_pos == #code and not context:get_option("ascii_mode") then
        symbol = env.symbols[code]
        local expression = not symbol and variable_script(context, code, env.scripts)
        if expression then
            local formula = Candidate("suishen_math", 0, #code, expression, "")
            formula.preedit = code
            yield(formula)
        end
    end
    local primary = env.primary_shortcuts[code]
    for candidate in input:iter() do
        local literal
        if symbol and candidate.start == 0 and candidate._end == #code then
            if candidate.text ~= symbol then
                literal = Candidate("suishen_math", 0, #code, symbol, "")
                literal.preedit = candidate.preedit
            end
            symbol = nil
        end
        if literal and primary then yield(literal) end
        yield(candidate)
        if literal and not primary then yield(literal) end
    end
end

return {init = init, func = suggest}
