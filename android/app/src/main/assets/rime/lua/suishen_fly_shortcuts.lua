-- SPDX-License-Identifier: GPL-3.0-or-later
local saved = require("suishen_shortcuts")
local M = {fini = saved.fini}

function M.tags_match(segment, env)
    return segment:has_tag("abc") and saved.allowed(env.engine.context, "_suishen_fly_shortcuts")
end

function M.func(input, env)
    local ctx = env.engine.context
    local matches
    local code = ctx.input
    if saved.allowed(ctx, "_suishen_fly_shortcuts") and not ctx.composition:empty() then
        matches = saved.lookup(env, ctx, code, ctx.composition:back())
    end
    if not matches then
        for candidate in input:iter() do yield(candidate) end
        return
    end
    -- Only exact saved shortcuts in an opted-in ordinary text editor can
    -- change the first choice. By default preserve the original Space choice.
    -- Reuse this stream so partial matches stay available for composition.
    local step, stream = input:iter()
    local seen, personal = {}, {}
    if not ctx:get_option("_suishen_fly_saved_first") then
        for first in step, stream do
            if first._end == #code then seen[first.text] = true end
            yield(first)
            break
        end
    end
    for item in matches:iter() do
        if item.start == 0 and item._end == #code and not seen[item.text] then
            seen[item.text] = true
            personal[item.text] = true
            yield(Candidate("suishen_shortcut", 0, #code, item.text, ""))
        end
    end
    for other in step, stream do
        if other._end < #code and personal[other.text] then
            yield(saved.continuation(other, #code))
        elseif other._end ~= #code or not seen[other.text] then
            yield(other)
        end
    end
end
return M
