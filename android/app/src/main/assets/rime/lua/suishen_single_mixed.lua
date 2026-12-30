-- SPDX-License-Identifier: GPL-3.0-or-later
-- Full Pinyin places a saved shortcut first. Later dictionaries can return
-- the same word after the normal uniquifier. Compare only whole selections.
local saved = require("suishen_shortcuts")
local streets = require("suishen_street_keys")
local M = {}

local function allowed(ctx, seg)
    if not ctx:get_option("_suishen_full_shortcuts") or ctx:get_option("_suishen_private")
        or ctx:get_option("ascii_mode") or ctx:get_option("traditionalization") then return end
    local raw = ctx.input
    if #raw < 1 or #raw > 64 or ctx.caret_pos ~= #raw or not seg or seg.start ~= 0
        or seg._end ~= #raw or not seg:has_tag("abc") or not raw:match("^[a-z]+$") then return end
    return #raw
end
local completion = require("suishen_refine_initials")
M.init = completion.init
M.fini = completion.fini

function M.tags_match(seg, env)
    return allowed(env.engine.context, seg) ~= nil or streets.hintKey(env,seg) ~= nil
        or completion.key(env.engine.context,seg,env) ~= nil
end

local function mixed(text)
    -- Latin and a three-byte CJK character. Ignore punctuation-only strings.
    return text:find("[A-Za-z]") and (text:find("\228[\184-\191][\128-\191]") or text:find("[\229-\233][\128-\191][\128-\191]"))
end

function M.func(input, env)
    local ctx = env.engine.context
    local length = allowed(ctx, ctx.composition:back())
    local step, stream = input:iter()
    local first, personal, head
    for item in step, stream do
        -- A saved reply is emitted as user_table. A later phrase from the
        -- built-in dictionary may duplicate it after Rime's uniquifier.
        -- Preserve the original object, learning and exact span. Do not
        -- read the personal table again or buffer other suggestions.
        if length and item.start == 0 and item._end == length
            and (item.type == "user_table" or (length >= 3 and mixed(item.text))) then
            first = item.text
            personal = item.type == "user_table"
        end
        head = item
        yield(item)
        break
    end
    if not first then
        local raw = head and streets.hintKey(env,ctx.composition:back())
        if raw then return streets.lastHint(env,raw,head,step,stream) end
        local key = head and completion.key(ctx,ctx.composition:back(),env)
        if key then return completion.apply(env,key,head,step,stream) end
        for item in step, stream do yield(item) end
        return
    end
    for item in step, stream do
        if item.start ~= 0 or item._end ~= length or item.text ~= first then
            if personal and item.text == first and item.start == 0 and item._end < length then
                yield(saved.continuation(item, length))
            else
                yield(item)
            end
        end
    end
end

return M
