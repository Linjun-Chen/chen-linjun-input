-- SPDX-License-Identifier: GPL-3.0-or-later
-- Offer one spelling alongside a verified, already visible mixed phrase.
-- Keep original candidates (including the first one and Space) intact.
local saved = require("suishen_shortcuts")
local keys = require("suishen_space_keys")
local M = {fini=saved.fini}

local function find(ctx, seg, env)
    local raw = ctx.input
    if not env.chinese or env.size < 5 or env.size > 9 or #raw < 2 or #raw > 40
        or not seg or seg.start ~= 0 or seg._end ~= #raw or ctx.caret_pos ~= #raw
        or not seg:has_tag("abc") or ctx:get_option("ascii_mode") or ctx:get_option("_suishen_private")
        or ctx:get_option("_suishen_hide_spaced") or ctx:get_option("_suishen_disable_mixed_exact")
        or ctx:get_option("_suishen_disable_lexicon") or ctx:get_option("traditionalization") then return end
    local bucket = keys[raw:sub(1, 2)]
    if not bucket or not raw:match("^[a-z]+$") then return end
    local _, i = bucket:find("|" .. raw:sub(3) .. "=", 1, true)
    if i then return bucket:sub(i+1, bucket:find("|",i+1,true)-1) end
end

function M.match(seg,env)
    return find(env.engine.context,seg,env)
end

local function protect(c)
    local real = c:get_genuine()
    if not real then return true end
    for _,k in ipairs({c.type,real.type}) do
        if k:match("^user") or k == "custom_phrase" or k == "suishen_shortcut" then return true end
    end
    return false
end

-- Only ASCII and basic Han occur in the public map. Cut between characters,
-- never within a UTF-8 code point. Honor the public spelling, including case.
local function separate(word)
    return (word:gsub("([A-Za-z])([\228-\233])","%1 %2")
        :gsub("([\128-\191])([A-Za-z])","%1 %2"))
end

local function choose(page, env, raw, words)
    if #page == 0 then return end
    local present = {}
    for _,c in ipairs(page) do
        if c.type == "suishen_shortcut" or c.type == "custom_phrase" or (c.comment or ""):find("\30more\30",1,true) then return end
        present[c.text] = true
    end
    local last = page[#page]
    if #page == env.size and (protect(last) or last.text:find("[a-zA-Z]")) then return end
    for i,c in ipairs(page) do
        if i >= env.size then break end
        if c.start == 0 and c._end == #raw then
            for w in words:gmatch("[^~]+") do
                if c.text == w then
                    local spaced = separate(w)
                    if not present[spaced] then return spaced, i end
                end
            end
        end
    end
end

function M.func(input, env, words)
    local ctx = env.engine.context
    local raw = ctx.input
    local page, added = {}, nil
    local function flush()
        local variant, index = choose(page, env, raw, words)
        if variant then
            local permission = env.engine.schema.schema_id == "rime_ice" and "_suishen_full_shortcuts" or "_suishen_fly_shortcuts"
            -- A saved entry can have the same user_table type as a shipped
            -- stable table. Resolve this only on a confirmed offer, never in
            -- a private field or when personal shortcuts are disabled.
            if saved.allowed(ctx, permission) then
                local hits = saved.lookup(env, ctx, raw, ctx.composition:back())
                if hits and not hits.exhausted then
                    for hit in hits:iter() do
                        if hit.start == 0 and hit._end == #raw then variant = nil; break end
                    end
                end
            end
        end
        if variant then
            local mark = ctx:get_option("_suishen_hide_origin") and "" or "\31dictionary"
            local at = math.min(env.size, #page+1)
            -- Preserve established full words. In a short list show both
            -- together. In a full list keep the first six slots intact on the default layout.
            if #page < env.size then at = index+1 end
            table.insert(page, at, Candidate("suishen_spaced", 0, #raw, variant, mark))
            added = variant
        end
        for _,c in ipairs(page) do yield(c) end
        page = nil
    end
    for c in input:iter() do
        if page then
            page[#page+1]=c
            if #page == env.size then flush() end
        elseif not added or c.text ~= added or c.start ~= 0 or c._end ~= #raw or protect(c) then
            yield(c)
        end
    end
    if page then flush() end
end

return M
