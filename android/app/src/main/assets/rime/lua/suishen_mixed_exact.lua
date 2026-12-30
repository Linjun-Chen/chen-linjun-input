-- SPDX-License-Identifier: GPL-3.0-or-later
-- One iterator for verified bilingual spellings and full-layout science shortcuts.
-- A second pass can disturb the upstream uniquifier. Preserve the leading slots.
local M = {}
local index = require("suishen_mixed_exact_index")
local sources = { n = "cn_en", e = "suishen_expansion_mixed", s = "suishen_mixed", p = "suishen_subject_initials" }

function M.init(env)
    local schema = env.engine.schema
    env.words = index[schema.schema_id]
    env.full = schema.schema_id == "rime_ice"
    env.size = schema.config:get_int("menu/page_size") or 7
    env.tables = {}
end

function M.fini(env)
    for _, db in pairs(env.tables) do db:disconnect() end
    env.tables = {}
end

-- A compact bucket lookup avoids opening a database on ordinary keystrokes.
-- Only full Pinyin uses consonant initials. A single expanded syllable can
-- distinguish two terms sharing the same abbreviation.
local function subject(raw, env)
    if not env.full or #raw < 4 or #raw > 14 or not raw:match("^[a-z]+$") then return end
    if not env.subjects then env.subjects = require("suishen_subject_initials_index") end
    local bucket = env.subjects[raw:sub(1, 2)]
    if not bucket then return end
    local _, pos = bucket:find("|" .. raw:sub(3) .. "=", 1, true)
    if pos then return "p" .. bucket:sub(pos + 1, bucket:find("|", pos, true) - 1) end
end

local function exact(ctx, seg, env)
    if not env.words or not seg or seg.start ~= 0 or env.size < 5 or env.size > 9 then return end
    local raw = ctx.input
    if ctx.caret_pos ~= #raw or seg._end ~= #raw or not seg:has_tag("abc")
        or ctx:get_option("ascii_mode") or ctx:get_option("traditionalization")
        or ctx:get_option("_suishen_private") then return end
    local row = env.words[raw]
    if row then
        if not ctx:get_option("_suishen_disable_mixed_exact") then return row end
    elseif env.full and not ctx:get_option("_suishen_disable_subject_initials") then
        return subject(raw, env)
    end
end

function M.tags_match(seg, env)
    return exact(env.engine.context, seg, env) ~= nil
end

local function lookup(env, seg, raw, row, text)
    local name = sources[row:sub(1, 1)]
    if not name then return end
    if not env.tables[name] then
        local config = env.engine.schema.config
        if config:get_string(name .. "/db_class") ~= "stabledb" then return end
        env.tables[name] = Component.TableTranslator(env.engine, name, "table_translator")
    end
    local db = env.tables[name]
    if not db then return end
    local matches = db:query(raw, seg)
    if not matches or matches.exhausted then return end
    local count = 0
    for item in matches:iter() do
        count = count + 1
        if item.start == 0 and item._end == #raw and item.text == text
            and (item.type == "user_table" or item.type == "table") then
            local hint = env.engine.context:get_option("_suishen_hide_origin") and "" or "\31dictionary"
            local kind = name == "suishen_subject_initials" and name or "suishen_mixed_exact"
            return ShadowCandidate(item, kind, text, hint)
        end
        if count == 4 then break end
    end
end

local function movable(c)
    local real = c:get_genuine()
    return real and not c.type:match("^user_") and not real.type:match("^user_")
        and not c.text:find("[A-Za-z0-9]")
end

function M.func(input, env)
    local ctx = env.engine.context
    local seg = ctx.composition:back()
    local row = exact(ctx, seg, env)
    if not row then
        for item in input:iter() do yield(item) end
        return
    end
    local raw, text = ctx.input, row:sub(2)
    local science = row:sub(1, 1) == "p"
    local rank, seen, inserted = 0, false, false
    for item in input:iter() do
        rank = rank + 1
        if rank <= env.size and item.text == text then seen = true end
        -- Do not push an established whole word, user selection, or mixed
        -- spelling onto the next page on the strength of initials alone.
        local protected = science and rank == env.size and item._end == #raw
            and item.type ~= "sentence" and item.type ~= "completion"
        if rank == env.size and not seen and not protected and movable(item) then
            local extra = lookup(env, seg, raw, row, text)
            if extra then
                inserted = true
                yield(extra)
            end
        end
        -- Preserve the displaced choice and any partial composition.
        if not inserted or item.text ~= text or item.start ~= 0 or item._end ~= #raw then
            yield(item)
        end
    end
    if science and rank > 0 and rank < env.size and not seen then
        local extra = lookup(env, seg, raw, row, text)
        if extra then yield(extra) end
    end
end

return M
