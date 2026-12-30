-- SPDX-License-Identifier: GPL-3.0-or-later
-- Only an ordinary text editor can opt in. A missing flag is never permission.
local M = {}
function M.fini(env)
    if env.lookup then env.lookup:disconnect() end
end

function M.allowed(ctx, key)
    return ctx:get_option(key) and not ctx:get_option("_suishen_private")
        and not ctx:get_option("ascii_mode")
end

function M.lookup(env, ctx, code, segment)
    if not code or #code > 64 or not code:match("^[a-zA-Z][a-zA-Z0-9']*$")
        or ctx.input ~= code or ctx.caret_pos ~= #code or not segment
        or segment.start ~= 0 or segment._end ~= #code or not segment:has_tag("abc") then return end
    if not env.lookup then
        env.lookup = Component.TableTranslator(env.engine, "suishen_phrases", "table_translator")
    end
    return env.lookup:query(code, segment)
end

-- A saved reply and a shorter conversion can have identical text but different
-- effects. Preserve the phrase, raw spelling, existing comment and origin tag.
-- Encode one bit only. Never place the user's unconverted letters in the hint.
function M.continuation(item, length)
    if item.start ~= 0 or item._end <= 0 or item._end >= length then return item end
    local mark = "\30more\30"
    if item.comment:sub(1, #mark) == mark then return item end
    return ShadowCandidate(item, item.type, item.text, mark .. item.comment)
end

function M.func(code, segment, env)
    local ctx = env.engine.context
    if not M.allowed(ctx, "_suishen_full_shortcuts") then return end
    local matches = M.lookup(env, ctx, code, segment)
    if not matches then return end
    for candidate in matches:iter() do
        if candidate.start == 0 and candidate._end == #code then yield(candidate) end
    end
end
return M
