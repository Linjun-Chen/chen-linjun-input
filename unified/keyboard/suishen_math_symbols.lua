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
        two = "liang", point = "dian", fraction = "fenzhi", root = "genhao",
        operators = {
            jia = "+", jian = "−", chengyi = "×", chuyi = "÷", dengyu = "=",
            dayu = ">", xiaoyu = "<", budengyu = "≠", dayudengyu = "≥", xiaoyudengyu = "≤", yuedengyu = "≈",
        },
    },
    double_pinyin_flypy = {
        digits = {"lk", "yi", "er", "sj", "si", "wu", "lq", "qi", "ba", "jq"},
        ten = "ui", powers = {"cifh", "cimi"}, superscript = "uhbn", subscript = "xxbn",
        two = "ll", point = "dm", fraction = "ffvi", root = "gfhc",
        operators = {
            jx = "+", jm = "−", igyi = "×", iuyi = "÷", dgyu = "=",
            dayu = ">", xnyu = "<", budgyu = "≠", dayudgyu = "≥", xnyudgyu = "≤", ytdgyu = "≈",
        },
    },
}

local superscript = {"⁰", "¹", "²", "³", "⁴", "⁵", "⁶", "⁷", "⁸", "⁹"}
local subscript = {"₀", "₁", "₂", "₃", "₄", "₅", "₆", "₇", "₈", "₉"}
local relations = {["="] = true, [">"] = true, ["<"] = true, ["≠"] = true, ["≥"] = true, ["≤"] = true, ["≈"] = true}

local function token_table(values)
    local width = 0
    for code in pairs(values) do width = math.max(width, #code) end
    return {values = values, width = width}
end

local function token(code, position, dictionary)
    for last = math.min(#code, position + dictionary.width - 1), position, -1 do
        local value = dictionary.values[code:sub(position, last)]
        if value then return value, last + 1 end
    end
    return nil, position
end

local function starts_with(code, position, word)
    return code:sub(position, position + #word - 1) == word
end

for schema, spelling in pairs(number_codes) do
    local endings = scripts[schema]
    local commands = symbols[schema]
    local primary = primary_shortcuts[schema]
    local integers, digits = {[spelling.two] = "2"}, {}
    for n, code in ipairs(spelling.digits) do digits[code] = tostring(n - 1) end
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
        integers[code] = tostring(number)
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
    spelling.integer_codes = token_table(integers)
    spelling.digit_codes = token_table(digits)
    spelling.script_codes = token_table(endings)
    spelling.operator_codes = token_table(spelling.operators)
end

local function init(env)
    local schema = env.engine.schema.schema_id
    env.symbols = symbols[schema] or {}
    env.primary_shortcuts = primary_shortcuts[schema] or {}
    env.scripts = scripts[schema] or {}
    env.spelling = number_codes[schema]
end

local function read_number(code, position, spelling)
    local whole, next_position = token(code, position, spelling.integer_codes)
    if not whole or not starts_with(code, next_position, spelling.point) then return whole, next_position end
    local decimals = {}
    next_position = next_position + #spelling.point
    while true do
        local digit, after = token(code, next_position, spelling.digit_codes)
        if not digit then break end
        decimals[#decimals + 1] = digit
        next_position = after
    end
    if #decimals == 0 then return end
    return whole .. "." .. table.concat(decimals), next_position
end

local function read_operand(code, position, spelling)
    local negative = starts_with(code, position, "fu")
    if negative then position = position + 2 end
    local sign = negative and "−" or ""
    local root = starts_with(code, position, spelling.root)
    if root then position = position + #spelling.root end
    local number, next_position = read_number(code, position, spelling)
    if root then
        if number then return sign .. "√" .. number, next_position, "root" end
        return
    end
    if number and not number:find(".", 1, true) and starts_with(code, next_position, spelling.fraction) then
        local numerator, after = token(code, next_position + #spelling.fraction, spelling.integer_codes)
        if numerator then return sign .. numerator .. "/" .. number, after, "fraction" end
        return
    end
    local operand = number or code:sub(position, position):match("^[A-Za-z]$")
    if not operand then return end
    next_position = number and next_position or position + 1
    local script, after = token(code, next_position, spelling.script_codes)
    if script then
        if not negative then return operand .. script, after, "script" end
        return
    end
    return sign .. operand, next_position
end

local function typed_formula(code, spelling)
    if #code < 4 or #code > 96 or not code:match("^[A-Za-z][A-Za-z']*[A-Za-z]$") or code:find("''", 1, true) then
        return
    end
    code = code:gsub("'", "")
    local pieces, position, previous = {}, 1, nil
    local explicit = false
    repeat
        local text, after, kind = read_operand(code, position, spelling)
        if not text then return end
        local operator, next_position = token(code, after, spelling.operator_codes)
        if not operator and after <= #code then return end
        if kind == "fraction" and ((previous and not relations[previous]) or (operator and not relations[operator])) then
            text = "(" .. text .. ")"
        end
        pieces[#pieces + 1] = text
        pieces[#pieces + 1] = operator
        explicit = explicit or kind ~= nil or relations[operator] == true
        previous, position = operator, next_position
    until not previous
    if explicit or #pieces > 1 then return table.concat(pieces), explicit end
end

local function formula_input(context, code, env)
    local segment = context.composition:back()
    if not segment or segment.start ~= 0 or segment._end ~= #code then return end
    -- Keep the existing single-letter shortcuts, including the optional divider.
    local variable, spelling = code:match("^([A-Za-z])'?([a-z]+)$")
    local script = env.scripts[spelling]
    if variable and script then return variable .. script, true end
    if env.spelling then return typed_formula(code, env.spelling) end
end

local function suggest(input, env)
    local context = env.engine.context
    local code = context.input
    local symbol
    local optional_formula
    if context.caret_pos == #code and not context:get_option("ascii_mode") then
        symbol = env.symbols[code]
        if not symbol then
            local expression, explicit = formula_input(context, code, env)
            if expression then
                local formula = Candidate("suishen_math", 0, #code, expression, "")
                formula.preedit = code
                if explicit then yield(formula) else optional_formula = formula end
            end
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
        if optional_formula then
            if candidate.text ~= optional_formula.text then yield(optional_formula) end
            optional_formula = nil
        end
    end
end

return {init = init, func = suggest}
