-- SPDX-License-Identifier: GPL-3.0-or-later
local symbols = {
    rime_ice = {
        pingfang = "²", depingfang = "²", lifang = "³", delifang = "³",
        genhao = "√", chengfafuhao = "×", chufafuhao = "÷", zhengfuhao = "±",
    },
    double_pinyin_flypy = {
        pkfh = "²", depkfh = "²", lifh = "³", delifh = "³",
        gfhc = "√", igfafuhc = "×", iufafuhc = "÷", vgfuhc = "±",
    },
}

local primary_suffixes = {
    rime_ice = {depingfang = true, delifang = true},
    double_pinyin_flypy = {depkfh = true, delifh = true},
}

local function init(env)
    local schema = env.engine.schema.schema_id
    env.symbols = symbols[schema] or {}
    env.primary_suffixes = primary_suffixes[schema] or {}
end

local function suggest(input, env)
    local context = env.engine.context
    local code = context.input
    local symbol
    if context.caret_pos == #code and not context:get_option("ascii_mode") then
        symbol = env.symbols[code]
    end
    local primary = env.primary_suffixes[code]
    for candidate in input:iter() do
        local literal
        if symbol and candidate.start == 0 and candidate._end == #code then
            if candidate.text ~= symbol then
                literal = Candidate("suishen_math", 0, #code, symbol, "")
                literal.preedit = candidate.preedit
            end
            symbol = nil
        end
        -- Only the explicit "的..." shortcuts take the ordinary space commit.
        if literal and primary then yield(literal) end
        yield(candidate)
        if literal and not primary then yield(literal) end
    end
end

return {init = init, func = suggest}
