-- SPDX-License-Identifier: GPL-3.0-or-later
-- Move only the date translator's own leading block. Never reconstruct a word,
-- change its quality or consume the user's preferred shortcut a second time.
local M = {}
local short = { sj = true, dt = true, rq = true, xq = true, ts = true }

function M.init(env)
    env.page = env.engine.schema.config:get_int("menu/page_size") or 7
end

function M.tags_match(seg, env)
    local ctx = env.engine.context
    return short[ctx.input] == true and seg.start == 0 and seg._end == 2
        and ctx.caret_pos == 2 and seg:has_tag("abc") and env.page >= 5 and env.page <= 9
        and not ctx:get_option("ascii_mode") and not ctx:get_option("_suishen_clock_first")
end

function M.func(input, env)
    local times, count, open = {}, 0, true
    local function drain()
        for _, c in ipairs(times) do yield(c) end
        times = {}
    end
    for c in input:iter() do
        if open and c.type == "suishen_calendar" and c.start == 0 and c._end == 2 and #times < 5 then
            times[#times+1] = c
        else
            open = false
            if #times > 0 then
                -- Do not promote a shorter, partially converted composition.
                if c.start ~= 0 or c._end ~= 2 then
                    drain()
                else
                    count = count + 1
                end
            end
            yield(c)
            if #times > 0 then
                if count == 3 then yield(table.remove(times, 1)) end
                if count >= env.page - 1 then drain() end
            end
        end
    end
    drain()
end

return M
