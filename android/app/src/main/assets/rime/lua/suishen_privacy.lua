-- SPDX-License-Identifier: GPL-3.0-or-later
local M = {}

local function literal(cand)
    -- No user-dictionary object crosses the private boundary, even in practice.
    local item = Candidate("private", cand.start, cand._end, cand.text, cand.comment)
    item.preedit = cand.preedit
    item.quality = cand.quality
    yield(item)
end

function M.func(input, env)
    local ctx = env.engine.context
    if not ctx:get_option("_suishen_private") then
        for cand in input:iter() do yield(cand) end
    elseif ctx:get_option("_suishen_reading_practice") and ctx.input:find("ta", 1, true) then
        require("suishen_equal_readings").practice(input, env, literal)
    else
        for cand in input:iter() do literal(cand) end
    end
end

return M
