-- SPDX-License-Identifier: GPL-3.0-or-later
-- Only exact, whole English words in an ordinary Chinese composition.
local saved = require("suishen_shortcuts")
local M = {}
function M.match(seg,env)
    if not env.chinese or (env.size ~= 5 and env.size ~= 7 and env.size ~= 9) then return end
    local ctx = env.engine.context
    local s = ctx.input
    if #s < 5 or #s > 20 or not seg or seg.start ~= 0 or seg._end ~= #s
        or (seg.selected_index or 0) > 0 or ctx.caret_pos ~= #s or not seg:has_tag("abc")
        or not s:match("^[a-z]+$") or ctx:get_option("_suishen_disable_english_word")
        or ctx:get_option("_suishen_private") then return end
    local exact = require("suishen_word_index")(s)
    if not exact or ctx:get_option("ascii_mode")
        or ctx:get_option("traditionalization") or ctx:get_option("suishen_addresses")
        or ctx:get_option("_suishen_disable_latin_rank") or ctx:get_option("_suishen_disable_mixed_exact")
        or ctx:get_option("_suishen_disable_lexicon") then return end
    return exact
end

function M.canOffer(env, page, raw, protected, exact)
    -- An empty list may expose only the literal letters that Space already commits.
    if #page == 0 and exact ~= raw then return false end
    for _,c in ipairs(page) do
        if c.start ~= 0 or protected(c) or c.text == exact
            or (exact ~= raw and c.text:lower() == raw) then return false end
    end
    local last = page[env.size]
    if last then
        -- Preserve exact brands, injected terms, personal entries and numeric shortcuts.
        if last.type ~= "phrase" and last.type ~= "sentence" and last.type ~= "completion" then return false end
        if last.text:find("[a-zA-Z0-9]") then return false end
    end
    local ctx = env.engine.context
    local option = env.engine.schema.schema_id == "rime_ice" and "_suishen_full_shortcuts" or "_suishen_fly_shortcuts"
    if saved.allowed(ctx,option) then
        local hits = saved.lookup(env,ctx,raw,ctx.composition:back())
        if hits and not hits.exhausted then
            for hit in hits:iter() do
                if hit.start == 0 and hit._end == #raw then return false end
            end
        end
    end
    return true
end
return M
