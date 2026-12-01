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

local function init(env)
    env.symbols = symbols[env.engine.schema.schema_id] or {}
end

local function suggest(input, env)
    local context = env.engine.context
    local code = context.input
    local symbol
    if context.caret_pos == #code and not context:get_option("ascii_mode") then
        symbol = env.symbols[code]
    end
    for candidate in input:iter() do
        yield(candidate)
        -- Keep the existing first whole-input choice and keep math exact.
        if symbol and candidate.start == 0 and candidate._end == #code then
            if candidate.text ~= symbol then
                local literal = Candidate("suishen_math", 0, #code, symbol, "")
                literal.preedit = candidate.preedit
                yield(literal)
            end
            symbol = nil
        end
    end
end

return {init = init, func = suggest}
