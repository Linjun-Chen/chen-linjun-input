-- SPDX-License-Identifier: GPL-3.0-or-later
-- Optional full-Pinyin hint. Never change the first six or remove a displaced word.
local M = {}
function M.init(env)
    env.page = env.engine.schema.config:get_int("menu/page_size") or 7
end

function M.tags_match(seg, env)
    local ctx = env.engine.context
    if #ctx.input ~= 3 or seg.start ~= 0 or seg._end ~= 3 or ctx.caret_pos ~= 3
        or env.page ~= 7 or not ctx:get_option("_suishen_prefix_hint")
        or env.engine.schema.schema_id ~= "rime_ice" or not seg:has_tag("abc")
        or ctx:get_option("_suishen_private") or ctx:get_option("ascii_mode")
        or ctx:get_option("traditionalization") or ctx:get_option("_suishen_disable_lexicon")
        then return false end
    return require("suishen_third_index")[ctx.input] ~= nil
end

function M.func(input, env)
    local raw = env.engine.context.input
    local row = require("suishen_third_index")[raw]
    local word = row and row:match("^|([^|]+)|")
    local n, inserted = 0, false
    for c in input:iter() do
        n = n + 1
        local full = c.start == 0 and c._end == 3
        if n <= 7 and c.text == word then word = nil end
        if n == 7 and word and full and c.type == "phrase"
            and row:find("|"..c.text.."|", 1, true) then
            local original = c:get_genuine()
            if original and original.type == "phrase" and original.text == c.text then
                yield(Candidate("suishen_lexicon",0,3,word,""))
                inserted = true
            end
        end
        if not inserted or not full or c.text ~= word then yield(c) end
    end
end
return M
