-- SPDX-License-Identifier: GPL-3.0-or-later
-- Isolated Mandarin initials decoder. The only cached data is the public model.
-- A row starts with two costs (back-off and end), followed by initial, glyph, cost.
-- Costs are fixed-point natural logarithms with scale 64, encoded as two base-56 digits.
local M = {}
local function value(row, at)
    local a, b = row:byte(at, at + 1)
    return (a - 35) * 56 + b - 35
end
-- Every transition adds one Han character. Keep exactly the same total
-- order as full sorting. The tail of a full beam is an inclusive threshold
-- because equal scores still have to break ties by text.
local function push(beam, limit, score, text, weak)
    local n = #beam
    local lo, hi = 1, n + 1
    while lo < hi do
        local mid = math.floor((lo + hi) / 2)
        local prev = beam[mid]
        if prev.score < score or (prev.score == score and prev.text < text) then
            lo = mid + 1
        else
            hi = mid
        end
    end
    if lo > limit then return end
    local entry
    if n == limit then
        entry = beam[n]
        beam[n] = nil
    else
        entry = {}
    end
    entry.score, entry.text, entry.weak = score, text, weak
    table.insert(beam, lo, entry)
end
local function adjust(row, token, fallback)
    if not row then return fallback end
    local offset = row:find(token, 5, true)
    if offset then return value(row, offset + 4) end
    return fallback + value(row, 1)
end
local function fits(code)
    return #code >= 5 and #code <= 8 and code:match("^[bcdfghjklmnpqrstvwxyz]+$")
        and not code:match("[zcs]h")
end

-- Optional checkpoint lives for one invocation only. The ordinary and
-- constrained search have identical paths until the first complete sound.
function M.rank(code, allowed, starting, single)
    if not fits(code) then return end
    local model = require("suishen_char_context")
    if not model["〇〇〇"] then return end
    local paths = {{text = "〇〇〇", score = 0, weak = false}}
    local start = 1
    if not allowed and starting and starting.paths then
        paths, start = starting.paths, starting.index
    end
    for j = start, #code do
        local choices = allowed and allowed[j]
        if choices and starting and not starting.paths then
            starting.paths, starting.index = paths, j
        end
        local initial = code:sub(j, j)
        local ascii = initial:byte()
        local final = j == #code
        -- At the boundary the caller consumes only the best two scores.
        local limit = final and 2 or 16
        local next_paths = {}
        for _, path in ipairs(paths) do
            local v = path.text
            local row = model[v:sub(-3)]
            local i = row and row:find(initial, 5, true)
            if i then
                local two, three = model[v:sub(-6)], model[v:sub(-9)]
                repeat
                    local token = row:sub(i, i + 3)
                    -- A completed syllable narrows the search before pruning.
                    local char = token:sub(2)
                    if not choices or choices:find(char, 1, true) then
                        local q = value(row, i + 4)
                        local exact = three and three:find(token, 5, true)
                        local cost
                        if exact then cost = value(three, exact + 4)
                        else cost = adjust(two, token, q % 1568) + (three and value(three, 1) or 0) end
                        local score = path.score + cost
                        local weak = path.weak or q >= 1568
                        local tail = next_paths[limit]
                        if final then
                            -- Charge the boundary before applying the score bound.
                            local last = model[v:sub(-6) .. char] or model[v:sub(-3) .. char] or model[char]
                            if last then score = score + value(last, 3)
                            else weak, score = true, score + 1568 end
                        end
                        if not tail or score <= tail.score then
                            push(next_paths, limit, score, v .. char, weak)
                        end
                    end
                    i = i + 6
                until row:byte(i) ~= ascii
            end
        end
        if #next_paths == 0 then return end
        paths = next_paths
    end
    if paths[1].weak then return end
    if #paths < 2 then
        -- A unique survivor has no measurable margin. It is never used by
        -- the initials or short mixed route. Let the caller check its cost.
        if single and allowed then return paths[1].text:sub(10), nil, paths[1].score end
        return
    end
    return paths[1].text:sub(10), paths[2].score - paths[1].score, paths[1].score
end
return M
