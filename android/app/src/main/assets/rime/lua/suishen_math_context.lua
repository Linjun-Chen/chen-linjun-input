-- SPDX-License-Identifier: GPL-3.0-or-later
local M = {}

-- A complete numeric constraint provides evidence that its noun is mathematical.
local zero_constraint = {
    rime_ice = "fenmubunengweiling",
    double_pinyin_flypy = "ffmubungwwlk",
}
local continuations = {
    [""] = true, ["吗"] = true, ["吧"] = true, ["时"] = true, ["的"] = true,
    ["就"] = true, ["才"] = true, ["这"] = true, ["也"] = true, ["否"] = true,
}

local function desired_text(text)
    for _, noun in ipairs({ "坟墓", "分目", "分母" }) do
        for _, number in ipairs({ "零", "令", "领" }) do
            local first, last = text:find(noun .. "不能为" .. number, 1, true)
            if first and continuations[text:sub(last + 1, last + 3)] then
                local corrected = text:sub(1, first - 1) .. "分母不能为零" .. text:sub(last + 1)
                if corrected ~= text then return corrected end
            end
        end
    end
end

function M.init(env)
    local schema = env.engine.schema
    env.math_code = zero_constraint[schema.schema_id]
end

function M.fini(env)
    if env.math_translator then env.math_translator:disconnect() end
end

local function preferred(env, raw, segment, candidate)
    if candidate.start ~= 0 or candidate._end ~= #raw or candidate:get_genuine().type ~= "sentence" then return end
    local expected = desired_text(candidate.text)
    if not expected then return end
    if not env.math_translator then
        env.math_translator = Component.ScriptTranslator(
            env.engine, "suishen_math_context_variants", "script_translator")
    end
    local translation = env.math_translator:query(raw, segment)
    if not translation then return end
    for alternate in translation:iter() do
        if alternate.type ~= "sentence" then break end
        if alternate.start == 0 and alternate._end == #raw and alternate.text == expected then return alternate end
    end
end

-- Skip the coroutine for unrelated keys. Recheck the live composition in func.
function M.tags_match(_, env)
    local raw = env.engine.context.input
    return env.math_code ~= nil and #raw <= 72 and raw:gsub("'", ""):find(env.math_code, 1, true) ~= nil
end

function M.func(input, env)
    local ctx = env.engine.context
    local raw, segment = ctx.input, ctx.composition:back()
    local eligible = env.math_code and segment and segment.start == 0 and segment._end == #raw
        and ctx.caret_pos == #raw and #raw <= 72 and segment:has_tag("abc")
        and not ctx:get_option("ascii_mode") and not ctx:get_option("_suishen_private")
        and not ctx:get_option("traditionalization") and not ctx:get_option("_suishen_disable_sentence_alternatives")
        and raw:match("^[a-z][a-z']*$") and raw:gsub("'", ""):find(env.math_code, 1, true)
    local first, inserted = true, nil
    for candidate in input:iter() do
        if first and eligible then
            local best = preferred(env, raw, segment, candidate)
            if best then
                inserted = best.text
                yield(best)
            end
        end
        if candidate.text ~= inserted then yield(candidate) end
        first = false
    end
end

return M
