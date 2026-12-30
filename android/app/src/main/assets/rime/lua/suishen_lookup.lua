-- SPDX-License-Identifier: GPL-3.0-or-later
-- Exact public names. An explicit pp / dm search can lead; automatic hints
-- preserve the native choice. Only immutable public data is cached.
local M = {}
local prefix = "/lua/suishen_data/"
local header = 8 + 4 * 65537
local maskSize = 131072 + 262144 + 1048576
local tables = {"brands", "world"}
local sizes = {131072, 262144, 1048576}
local offsets = {0, 131072, 393216}

local function u32(s, i)
    local a, b, c, d = s:byte(i, i+3)
    return a + 256*b + 65536*c + 16777216*d
end

local function route(env)
    if env.router ~= nil then return env.router end
    env.router = false
    local file = io.open(env.root .. "routing.ssb", "rb")
    if not file then return end
    if file:read(8) == "SSM001\r\n" then
        local bits, short, syllable = file:read(maskSize, "*l", "*l")
        if bits and #bits == maskSize and syllable then
            local index, keys = file:read(32772, "*a")
            if index and #index == 32772 and keys and u32(index, 32769) == #keys then
                env.router = {bits=bits, short=short, syllable=syllable, index=index, keys=keys}
            end
        end
    end
    file:close()
    return env.router
end

local function hash(s)
    local h = 0
    for i=1,#s do h = (h*131 + s:byte(i)) % 8388608 end
    return h
end

local function possible(r, k, h)
    local byte = offsets[k] + (h // 8) % sizes[k] + 1
    return r.bits:byte(byte) & (1 << (h % 8)) ~= 0
end

local function common(r, key, h)
    local p = (h % 8192) * 4 + 1
    local a, b = u32(r.index,p), u32(r.index,p+4)
    return b > a and r.keys:sub(a+1,b):find(" "..key.." ",1,true) ~= nil
end

local function open(env, k)
    if env.files[k] ~= nil then return env.files[k] end
    local file = io.open(env.root .. tables[k] .. ".ssx", "rb")
    if file then
        local dir = file:read(header)
        if dir and #dir == header and dir:sub(1,8) == "SSX001\r\n" and u32(dir,9) == 0
                and file:seek("end") == header + u32(dir,header-3) then
            env.files[k] = {file=file, dir=dir, slots={}}
            return env.files[k]
        end
        file:close()
    end
    env.files[k] = false
end

local function entries(env, k, key, h)
    local store = open(env, k)
    if not store then return end
    local bucket = h % 65536
    local slot = bucket % 32
    local block = store.slots[slot]
    if not block or block.id ~= bucket then
        local i = bucket * 4 + 9
        local a, b = u32(store.dir,i), u32(store.dir,i+4)
        if b <= a+1 or b-a > 16384 or not store.file:seek("set",header+a) then return end
        local text = store.file:read(b-a)
        if not text or #text ~= b-a then return end
        block = {id=bucket, text=text}
        store.slots[slot] = block
    end
    local _, pos = block.text:find("\n"..key.."\t",1,true)
    if pos then
        local stop = block.text:find("\n",pos+1,true)
        if stop then return block.text:sub(pos+1,stop-1) end
    end
end

function M.init(env)
    local id = env.engine.schema.schema_id
    env.english = id == "melt_eng"
    env.allowed = env.english or id == "rime_ice"
    env.root = rime_api.get_user_data_dir() .. prefix
    env.files = {}
end

function M.fini(env)
    for _, store in pairs(env.files or {}) do
        if store then store.file:close() end
    end
    env.files, env.router = {}, nil
end

local function eligible(env, seg, literal)
    if not env.allowed or not seg or seg.start ~= 0 or not seg:has_tag("abc") then return end
    local ctx = env.engine.context
    local raw = ctx.input
    if not raw or #raw < 3 or #raw > 54 or seg._end ~= #raw or ctx.caret_pos ~= #raw
            or not raw:match("^[a-zA-Z]+$") or ctx:get_option("ascii_mode")
            or ctx:get_option("traditionalization") or ctx:get_option("_suishen_private")
            or ctx:get_option("_suishen_disable_lexicon") or ctx:get_option("_suishen_disable_latin_rank") then return end
    local r = route(env)
    if not r then return end
    local key, scope = raw:lower()
    if not literal and not env.english and #key >= 4 and raw == key then
        local prefix = key:sub(1,2)
        scope = (prefix == "pp" and 1) or (prefix == "dm" and 2) or nil
    end
    -- The two-letter qualifier is outside the 52-letter data key.
    if scope then
        key = key:sub(3)
    elseif #key > 52 then
        return
    elseif (#key == 3 and not r.short:find(" "..key.." ",1,true)) or
            (not env.english and #key <= 6 and r.syllable:find(" "..key.." ",1,true)) then
        return
    end
    local h = hash(key)
    local alias
    if scope ~= 1 and #key >= 10 and (key:sub(-7) == "airport" or key:sub(-7) == "jichang") then
        alias = require("suishen_airports")[key]
    end
    if alias or (scope ~= 2 and possible(r,1,h)) or (scope ~= 1 and possible(r,2,h))
            or (scope == 2 and #key >= 5 and possible(r,3,h)) then
        return key, scope, h, alias
    end
    -- DMK Airport, Dmitrov and PPG Paints start with literal letters dm or pp.
    if scope then return eligible(env, seg, true) end
end

function M.tags_match(seg,env)
    return eligible(env,seg) ~= nil
end

local priority = {K=1, V=2, D=3, U=4, O=5, H=6, Q=7, Y=8, X=9, Z=10}
local function names(env, key, scope, h, alias)
    local r = env.router
    local guard = not scope and not env.english and common(r,key,h)
    local rows, used = {}, {}
    local function add(id, word)
        local order = priority[id]
        if not order or #word == 0 or (id == "Z" and not scope) then return end
        if not scope and guard and order > 4 then return end
        if env.english and (word:find("[\227-\239]") or not word:find("[a-zA-Z]") or
                (#key <= 5 and id == "Q") or (id ~= "K" and id ~= "D" and id ~= "Q" and id ~= "X"
                and not (id == "O" and alias) and word:lower():gsub("[^a-z]",""):sub(1,#key) ~= key)) then return end
        local fold = word:lower()
        local previous = used[fold]
        if previous then
            if previous.order > order then previous.word, previous.order = word, order end
            return
        end
        local row = {word=word, order=order, seq=#rows+1}
        used[fold], rows[#rows+1] = row, row
    end
    if alias then
        local alternatives = entries(env,2,alias,hash(alias))
        for term in (alternatives or ""):gmatch("[^\t]+") do
            if term:sub(1,1) == "O" then add("O",term:sub(2)) end
        end
    end
    for k = 1,2 do
        if (not scope or k == scope) and possible(r,k,h) then
            local data = entries(env,k,key,h)
            for word in (data or ""):gmatch("[^\t]+") do add(word:sub(1,1),word:sub(2)) end
        end
    end
    if scope == 2 and #key >= 5 and possible(r,3,h) then
        require("suishen_discovery").place_names(env,key,function(word) add("H",word) end)
    end
    if #rows == 0 then return end
    table.sort(rows, function(a,b)
        return a.order < b.order or (a.order == b.order and a.seq < b.seq)
    end)
    if scope == 2 and #rows > 5 then
        -- Preserve the first five, then recover exact names crowded out by streets.
        local extra = 5
        for i=6,#rows do
            if rows[i].order ~= priority.H and extra < 7 then
                extra = extra+1
                rows[extra] = rows[i]
            end
        end
        for i=#rows,extra+1,-1 do rows[i] = nil end
    end
    return rows, guard
end

local function learned(c)
    local real = c:get_genuine()
    return c.type:find("^user_") or c.type == "custom_phrase" or c.type == "suishen_shortcut"
        or (real and (real.type:find("^user_") or real.type == "custom_phrase"))
end
local function deliver(input,env,rows,scope,guard)
    local ctx = env.engine.context
    local raw = ctx.input
    local limit = scope and 7 or 3
    local rich = rows[1].order <= 5
    local keep = rich and 1 or 3
    if #raw <= 4 then keep = rich and 3 or 5 end
    if not rich and #raw < 7 then keep,limit = 5,2 end
    if guard then keep = 4 end
    if scope then keep = #raw <= 4 and 1 or 0 end
    local promote, existing = true, false
    if not scope and not guard and rich and not env.english
            and rows[1].word:find(" ",1,true) then
        local phrases = require("suishen_exact_latin")
        if phrases.multi(rows[1].word) then
            local size = env.engine.schema.config:get_int("menu/page_size") or 7
            local defer
            input, promote, existing, defer = phrases.inspect(input,ctx,raw,rows[1].word,size)
            if defer then keep = size end
        end
    end
    local seen = {}
    local function add(c)
        if not seen[c.text] then seen[c.text] = true; yield(c) end
    end
    local first, index, offered = nil, 0, false
    local function offer()
        offered = true
        for _, row in ipairs(rows) do
            local word = row.word
            if not (existing and row == rows[1]) and not seen[word] and (scope or not rich or row.order <= 5) then
                local c = Candidate("suishen_lookup",0,#raw,word,"")
                c.preedit = (scope or env.english) and raw or
                    (first and first._end == #raw and first.preedit) or raw
                add(c)
                limit = limit - 1
                if limit == 0 then break end
            end
        end
    end
    for cand in input:iter() do
        if not first then
            first = cand
            if promote and not scope and not guard and rich and not env.english and #raw >= 6
                    and ctx:get_option("_suishen_mixed_first") and not learned(cand) then
                -- Prefer a complete name over a partial conversion that would
                -- leave keys pending. A spelled-out airport suffix is explicit.
                if cand._end < #raw or (raw:sub(-7) == "airport" and rows[1].order == priority.O
                        and not cand.text:find("机场",1,true) and not cand.text:find("[a-zA-Z]")) then
                    keep = 0
                end
            end
        end
        if not offered and index >= keep and not learned(cand) then offer() end
        add(cand)
        index = index + 1
    end
    if not first and env.english and not scope then
        add(Candidate("suishen_literal",0,#raw,raw,""))
    end
    if not offered then offer() end
end

function M.func(input, env)
    local seg = env.engine.context.composition:back()
    local key, scope, h, alias = eligible(env, seg)
    if key then
        local rows, guard = names(env,key,scope,h,alias)
        -- The compact router can also return a false positive for a stripped key.
        if scope and (not rows or #rows < 7) then
            local plain, _, n, air = eligible(env, seg, true)
            if plain then
                local extra, protected = names(env, plain, nil, n, air)
                if not rows then
                    rows, scope, guard = extra, nil, protected
                elseif extra and not protected then
                    -- A real collision, e.g. dm + de and DMDE. Retain the
                    -- qualified matches first and use only the remaining slots.
                    local seen = {}
                    for _, row in ipairs(rows) do seen[row.word:lower()] = true end
                    for _, row in ipairs(extra) do
                        if not seen[row.word:lower()] then
                            rows[#rows+1] = row
                            if #rows == 7 then break end
                        end
                    end
                end
            end
        end
        if rows then return deliver(input,env,rows,scope,guard) end
    end
    for c in input:iter() do yield(c) end
end
return M
