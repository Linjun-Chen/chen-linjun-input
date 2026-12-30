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
        ten = "shi", hundred = "bai", thousand = "qian", ten_thousand = "wan",
        powers = {"cifang", "cimi"}, superscript = "shangbiao", subscript = "xiabiao",
        two = "liang", point = "dian", fraction = "fenzhi", root = "genhao", scoped_root = "genhaoxia",
        plus_minus = "zhengfu", explicit_plus_minus = "zhengfuhao", symbol_suffix = "fuhao",
        named_operands = {
            aerfa = "α", beita = "β", gama = "γ", deerta = "δ", xita = "θ",
            lamuda = "λ", yuanzhoulv = "π", xigema = "σ", oumiga = "ω", wuqiongda = "∞",
        },
        ratios = {baifenzhi = "%", qianfenzhi = "‰"},
        open_group = "zuokuohao", close_group = "youkuohao",
        functions = {
            zhengxian = "sin", yuxian = "cos", zhengqie = "tan",
            fanzhengxian = "arcsin", fanyuxian = "arccos", fanzhengqie = "arctan",
            ziranduishu = "ln", changyongduishu = "lg", jueduizhi = "abs",
        },
        factorial = "jiecheng", multiply_short = "cheng",
        postfix_roots = {depingfanggen = "√", delifanggen = "∛"},
        operators = {
            jia = "+", jiashang = "+", jian = "−", jianqu = "−", chengyi = "×", chuyi = "÷", dengyu = "=",
            dayu = ">", xiaoyu = "<", budengyu = "≠", dayudengyu = "≥", xiaoyudengyu = "≤", yuedengyu = "≈",
        },
    },
    double_pinyin_flypy = {
        digits = {"lk", "yi", "er", "sj", "si", "wu", "lq", "qi", "ba", "jq"},
        ten = "ui", hundred = "bd", thousand = "qm", ten_thousand = "wj",
        powers = {"cifh", "cimi"}, superscript = "uhbn", subscript = "xxbn",
        two = "ll", point = "dm", fraction = "ffvi", root = "gfhc", scoped_root = "gfhcxx",
        plus_minus = "vgfu", explicit_plus_minus = "vgfuhc", symbol_suffix = "fuhc",
        named_operands = {
            aaerfa = "α", bwta = "β", gama = "γ", deerta = "δ", xita = "θ",
            lamuda = "λ", yrvzlv = "π", xigema = "σ", oumiga = "ω", wuqsda = "∞",
        },
        ratios = {bdffvi = "%", qmffvi = "‰"},
        open_group = "zokohc", close_group = "yzkohc",
        functions = {
            vgxm = "sin", yuxm = "cos", vgqp = "tan",
            fjvgxm = "arcsin", fjyuxm = "arccos", fjvgqp = "arctan",
            zirjdvuu = "ln", ihysdvuu = "lg", jtdvvi = "abs",
        },
        factorial = "jpig", multiply_short = "ig",
        postfix_roots = {depkfhgf = "√", delifhgf = "∛"},
        operators = {
            jx = "+", jxuh = "+", jm = "−", jmqu = "−", igyi = "×", iuyi = "÷", dgyu = "=",
            dayu = ">", xnyu = "<", budgyu = "≠", dayudgyu = "≥", xnyudgyu = "≤", ytdgyu = "≈",
        },
    },
}

local superscript = {"⁰", "¹", "²", "³", "⁴", "⁵", "⁶", "⁷", "⁸", "⁹"}
local subscript = {"₀", "₁", "₂", "₃", "₄", "₅", "₆", "₇", "₈", "₉"}
local superscript_letters = {i = "ⁱ", n = "ⁿ"}
local subscript_letters = {
    a = "ₐ", e = "ₑ", h = "ₕ", i = "ᵢ", j = "ⱼ", k = "ₖ", l = "ₗ",
    m = "ₘ", n = "ₙ", o = "ₒ", p = "ₚ", r = "ᵣ", s = "ₛ", t = "ₜ", u = "ᵤ", v = "ᵥ", x = "ₓ",
}
local relations = {["="] = true, [">"] = true, ["<"] = true, ["≠"] = true, ["≥"] = true, ["≤"] = true, ["≈"] = true}

local function token_table(values)
    local width = 0
    for code in pairs(values) do width = math.max(width, #code) end
    return {values = values, width = width}
end

local compact_functions = token_table({
    ["sin'"] = "sin", ["cos'"] = "cos", ["tan'"] = "tan",
    ["arcsin'"] = "arcsin", ["arccos'"] = "arccos", ["arctan'"] = "arctan",
    ["ln'"] = "ln", ["lg'"] = "lg", ["abs'"] = "abs",
})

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
    local place_digits, digits = {[spelling.two] = 2}, {}
    for n, code in ipairs(spelling.digits) do
        place_digits[code], digits[code] = n - 1, tostring(n - 1)
    end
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
    for letter, superscript in pairs(superscript_letters) do
        endings[spelling.superscript .. letter] = superscript
        for _, suffix in ipairs(spelling.powers) do
            endings["de" .. letter .. suffix] = superscript
        end
    end
    for letter, subscript in pairs(subscript_letters) do
        endings[spelling.subscript .. letter] = subscript
    end
    for spelling, script in pairs(endings) do
        commands[spelling] = script
        primary[spelling] = true
    end
    for name, symbol in pairs(spelling.named_operands) do
        local command = name .. spelling.symbol_suffix
        commands[command], primary[command] = symbol, true
    end
    spelling.place_digits = token_table(place_digits)
    spelling.small_units = token_table({[spelling.ten] = 10, [spelling.hundred] = 100, [spelling.thousand] = 1000})
    spelling.digit_codes = token_table(digits)
    spelling.ratio_codes = token_table(spelling.ratios)
    spelling.postfix_roots = token_table(spelling.postfix_roots)
    spelling.script_codes = token_table(endings)
    spelling.operator_codes = token_table(spelling.operators)
    spelling.named_codes = token_table(spelling.named_operands)
    spelling.function_codes = token_table(spelling.functions)
    spelling.factorial_codes = token_table({[spelling.factorial] = true, ["de" .. spelling.factorial] = true})
    spelling.sign_codes = token_table({fu = "−", [spelling.plus_minus] = "±", [spelling.explicit_plus_minus] = "±"})
end

local function init(env)
    local schema = env.engine.schema.schema_id
    env.symbols = symbols[schema] or {}
    env.primary_shortcuts = primary_shortcuts[schema] or {}
    env.scripts = scripts[schema] or {}
    env.spelling = number_codes[schema]
end

local function read_section(code, position, spelling)
    local value, highest, previous, zero = 0, nil, nil, false
    while true do
        local digit, after = token(code, position, spelling.place_digits)
        if not digit then
            if highest or not starts_with(code, position, spelling.ten) then break end
            digit, after = 1, position
        end
        if digit == 0 then
            if not highest then return 0, after, 1 end
            if zero or previous <= 10 then return end
            zero, position = true, after
        else
            local place, next_position = token(code, after, spelling.small_units)
            place = place or 1
            -- Skipped places require 零 so that 一百三 is never guessed as 103 or 130.
            if previous and (place >= previous or zero ~= (place * 10 < previous)) then return end
            if starts_with(code, position, spelling.two) and (place == 10 or (highest and place == 1)) then return end
            value, position = value + digit * place, next_position
            highest, previous, zero = highest or place, place, false
            if place == 1 then break end
        end
    end
    if highest and not zero then return value, position, highest end
end

local function read_integer(code, position, spelling)
    local high, after = read_section(code, position, spelling)
    if not high then return end
    if not starts_with(code, after, spelling.ten_thousand) then return tostring(high), after end
    if high == 0 then return end
    local next_position = after + #spelling.ten_thousand
    local zero_code = spelling.digits[1]
    local zero = starts_with(code, next_position, zero_code)
    if zero then next_position = next_position + #zero_code end
    local low, tail, first_place = read_section(code, next_position, spelling)
    if not low and not zero then return tostring(high * 10000), next_position end
    if not low or low == 0 or zero ~= (first_place < 1000) then return end
    return tostring(high * 10000 + low), tail
end

local function read_extended_script(code, position, spelling)
    local prefix, glyphs, minus = "de", superscript, "⁻"
    if starts_with(code, position, spelling.subscript) then
        prefix, glyphs, minus = spelling.subscript, subscript, "₋"
    elseif starts_with(code, position, spelling.superscript) then
        prefix = spelling.superscript
    elseif not starts_with(code, position, prefix) then
        return
    end

    position = position + #prefix
    local negative = starts_with(code, position, "fu")
    if negative then position = position + 2 end
    local integer, after = read_integer(code, position, spelling)
    if not integer or #integer < 3 or #integer > 4 then return end
    if prefix == "de" then
        local suffix_length = 0
        for _, suffix in ipairs(spelling.powers) do
            if starts_with(code, after, suffix) then
                suffix_length = #suffix
                break
            end
        end
        if suffix_length == 0 then return end
        after = after + suffix_length
    end

    local parts = {negative and minus or ""}
    for digit in integer:gmatch(".") do
        parts[#parts + 1] = glyphs[tonumber(digit) + 1]
    end
    return table.concat(parts), after
end

local function read_script(code, position, spelling)
    local script, after = read_extended_script(code, position, spelling)
    if script then return script, after end
    return token(code, position, spelling.script_codes)
end

local function append_scripts(value, code, position, spelling)
    local script, after = read_script(code, position, spelling)
    if not script then return value, position end
    local following, finish = read_script(code, after, spelling)
    if following and starts_with(code, position, spelling.subscript)
        ~= starts_with(code, after, spelling.subscript) then
        return value .. script .. following, finish
    end
    return value .. script, after
end

local function read_coefficient_letter(code, position, spelling)
    local letter = code:sub(position, position):match("^[xXyYzZ]$")
    if not letter then return end
    local after = position + 1
    -- A following syllable may start with x, y or z (e.g. 一下标二).
    if after > #code or starts_with(code, after, spelling.close_group)
        or token(code, after, spelling.operator_codes) or read_script(code, after, spelling) then
        return letter
    end
end

local function read_number(code, position, spelling)
    local whole, next_position = read_integer(code, position, spelling)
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

local read_expression

local function read_group(code, position, spelling, depth)
    if depth >= 6 then return end
    local inner, after = read_expression(code, position + #spelling.open_group, spelling, depth + 1)
    if inner and starts_with(code, after, spelling.close_group) then
        return "(" .. inner .. ")", after + #spelling.close_group
    end
end

local function read_simple_atom(code, position, spelling)
    local value, after = token(code, position, spelling.named_codes)
    if value then return value, after end
    value, after = read_number(code, position, spelling)
    if value then return value, after, "number" end
    return code:sub(position, position):match("^[A-Za-z]$"), position + 1
end

local function render_function(name, group)
    if name == "abs" then return "|" .. group:sub(2, -2) .. "|" end
    return name .. group
end

local function read_atom(code, position, spelling, depth)
    if starts_with(code, position, spelling.open_group) then
        local value, after = read_group(code, position, spelling, depth)
        return value, after, "group"
    end

    local name, argument = token(code, position, compact_functions)
    if name then
        local value, after = read_simple_atom(code, argument, spelling)
        if value then return render_function(name, "(" .. value .. ")"), after, "compact_function" end
        return
    end
    name, argument = token(code, position, spelling.function_codes)
    if name and starts_with(code, argument, spelling.open_group) then
        local group, after = read_group(code, argument, spelling, depth)
        if group then return render_function(name, group), after, "function" end
        return
    end
    return read_simple_atom(code, position, spelling)
end

local function read_operand(code, position, spelling, depth)
    local sign, after_sign = token(code, position, spelling.sign_codes)
    sign, position = sign or "", after_sign
    local ratio, ratio_end = token(code, position, spelling.ratio_codes)
    if ratio then
        if starts_with(code, ratio_end, "fu") then
            if sign ~= "" then return end
            sign, ratio_end = "−", ratio_end + 2
        end
        local value, after = read_number(code, ratio_end, spelling)
        if value then return sign .. value .. ratio, after, "ratio" end
        return
    end
    local scoped_root = starts_with(code, position, spelling.scoped_root)
    local root = scoped_root or starts_with(code, position, spelling.root)
    if scoped_root then
        position = position + #spelling.scoped_root
        -- 的 can follow 根号下. Keep 德尔塔 intact when it is the argument itself.
        if starts_with(code, position, "de") and not token(code, position, spelling.named_codes) then
            position = position + 2
        end
    elseif root then
        position = position + #spelling.root
    end
    local value, next_position, kind = read_atom(code, position, spelling, depth)
    if not value then return end
    -- An ungrouped function argument may have its own powers or factorials.
    -- Require explicit brackets before attaching any postfix notation to the result.
    if kind == "compact_function" then
        if not root then return sign .. value, next_position, kind end
        return
    end
    if root then
        if scoped_root and (kind == "function" or kind == "number" and #value > 1) then
            value = "(" .. value .. ")"
        end
        return sign .. "√" .. value, next_position, "root"
    end
    local variable = kind == "number" and read_coefficient_letter(code, next_position, spelling)
    if variable then
        value, next_position = value .. variable, next_position + 1
    end
    if starts_with(code, next_position, spelling.fraction) then
        if variable then return end
        local numerator_start = next_position + #spelling.fraction
        if starts_with(code, numerator_start, "fu") then
            if sign ~= "" then return end
            sign, numerator_start = "−", numerator_start + 2
        end
        local numerator, after, numerator_kind = read_atom(code, numerator_start, spelling, depth)
        if not numerator then return end
        local coefficient_letter = kind == "number" and tonumber(value) ~= 0
            and numerator_kind == "number" and read_coefficient_letter(code, after, spelling)
        if coefficient_letter then
            local term, finish = append_scripts(coefficient_letter, code, after + 1, spelling)
            return sign .. "(" .. numerator .. "/" .. value .. ")" .. term, finish, "fraction_coefficient", true
        end
        return sign .. numerator .. "/" .. value, after, "fraction"
    end
    local radical, root_end = token(code, next_position, spelling.postfix_roots)
    if radical then
        if variable then return end
        if sign ~= "" then value = "(" .. sign .. value .. ")" end
        return radical .. value, root_end, "root"
    end
    local factorial, factorial_end = token(code, next_position, spelling.factorial_codes)
    if factorial then
        if variable or sign ~= "" or kind == "function" or value:find(".", 1, true) and kind == "number" then return end
        return value .. "!", factorial_end, "factorial"
    end
    local scripted, after = append_scripts(value, code, next_position, spelling)
    if after ~= next_position then
        if sign ~= "" then return end
        return scripted, after, "script", variable
    end
    local explicit = (kind == "group" or kind == "function") and kind
        or (kind == "number" and sign == "±" and "signed" or nil)
    return sign .. value, next_position, explicit, variable
end

read_expression = function(code, position, spelling, depth)
    local pieces, previous = {}, nil
    local explicit, decimal = false, false
    local short_product, has_relation = false, false
    local preceding_short_factor, possible_rate, has_ratio = false, false, false
    repeat
        local text, after, kind, implicit_product = read_operand(code, position, spelling, depth)
        if not text then return end
        local operator, next_position = token(code, after, spelling.operator_codes)
        possible_rate = possible_rate or (preceding_short_factor and text:match("^%d$") ~= nil)
        has_ratio = has_ratio or kind == "ratio" or kind == "fraction" or text:match("^[01]%.") ~= nil
        preceding_short_factor = false
        -- 乘一 shares a code with 乘以. After the longer form we still need an operand.
        local missing_operand = not operator or (operator == "×"
            and (next_position > #code or token(code, next_position, spelling.operator_codes)
                or starts_with(code, next_position, spelling.multiply_short)
                or read_script(code, next_position, spelling)))
        if missing_operand and starts_with(code, after, spelling.multiply_short) then
            operator, next_position = "×", after + #spelling.multiply_short
            preceding_short_factor = text:match("^[1-9]$") ~= nil
            short_product = true
        end
        has_relation = has_relation or relations[operator] == true
        -- Require a group around a term used as a factor or divisor, e.g. 六除以二x.
        if implicit_product and (previous == "×" or previous == "÷" or operator == "×" or operator == "÷") then
            return
        end
        if depth > 0 and relations[operator] then return end
        if not operator and after <= #code
            and (depth == 0 or not starts_with(code, after, spelling.close_group)) then
            return
        end
        if kind == "fraction" and ((previous and not relations[previous]) or (operator and not relations[operator])) then
            text = "(" .. text .. ")"
        end
        decimal = decimal or text:find(".", 1, true) ~= nil
        pieces[#pieces + 1] = text
        pieces[#pieces + 1] = operator
        explicit = explicit or kind ~= nil or relations[operator] == true
        previous, position = operator, next_position
    until not previous
    -- 乘 and 成 share a spelling. Keep text for bare shorthand and rate comparisons.
    if short_product and (not has_relation or (possible_rate and has_ratio)) then return end
    local infix = #pieces > 1
    if depth > 0 or explicit or infix or decimal then
        -- 正负 and 政府 share one spelling. Keep the ordinary first candidate
        -- unless 号 or an infix operator makes the formula explicit.
        local bare_sign = depth == 0 and starts_with(code, 1, spelling.plus_minus)
            and not starts_with(code, 1, spelling.explicit_plus_minus)
        -- Keep a bare decimal next to the text candidate, which may be a clock fragment.
        -- A complete infix expression with a decimal can take the first slot.
        return table.concat(pieces), position, (explicit or (decimal and infix)) and (not bare_sign or infix)
    end
end

local function typed_formula(code, spelling)
    if #code < 4 or #code > 96 or not code:match("^[A-Za-z][A-Za-z']*[A-Za-z]$") or code:find("''", 1, true) then
        return
    end
    if code:find("'", 1, true) then
        local expression, _, explicit = read_expression(code, 1, spelling, 0)
        if expression then return expression, explicit end
    end
    local expression, _, explicit = read_expression(code:gsub("'", ""), 1, spelling, 0)
    -- A single letter on each side can also be Pinyin initials (xfenzhiy, 兴奋之余).
    local bare_fraction = code:match("^[A-Za-z]" .. spelling.fraction .. "[A-Za-z]$") ~= nil
    return expression, explicit and not bare_fraction, bare_fraction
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
    local primary = env.primary_shortcuts[code]
    local optional_formula
    local formula_without_text
    if context.caret_pos == #code and not context:get_option("ascii_mode") then
        symbol = env.symbols[code]
        if not symbol and env.spelling and #code <= 96 then
            local extended, after = read_extended_script(code, 1, env.spelling)
            if after == #code + 1 then
                symbol, primary = extended, true
            end
        end
        if not symbol then
            local expression, explicit, bare_fraction = formula_input(context, code, env)
            if expression then
                local formula = Candidate("suishen_math", 0, #code, expression, "")
                formula.preedit = code
                if explicit then yield(formula) else optional_formula = formula end
                formula_without_text = bare_fraction
            end
        end
    end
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
    if optional_formula and formula_without_text then yield(optional_formula) end
end

return {init = init, func = suggest}
