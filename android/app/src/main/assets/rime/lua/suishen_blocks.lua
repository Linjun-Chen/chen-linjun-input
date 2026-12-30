-- SPDX-License-Identifier: GPL-3.0-or-later
-- Public, generated rows only. Keep one string per shard and materialise
-- only the requested row. The module cache holds no editor or query data.
local M = {}
local function proxy(block, first, stop, numbered)
    return setmetatable({}, {
        __index = function(_, key)
            local tag
            if numbered then
                if type(key) ~= "number" or key < 0 or key % 1 ~= 0 then return end
                tag = '\n['..math.floor(key)..']="'
            else
                if type(key) ~= "string" or not key:match("^[a-z][a-z][a-z]$") then return end
                tag = '\n ["'..key..'"]="'
            end
            local _, head = block:find(tag,first,true)
            if not head or head >= stop then return end
            local tail = block:find('",\n',head+1,true)
            if tail and tail < stop then return block:sub(head+1,tail-1) end
        end,
        __metatable = false
    })
end
function M.slots(block)
    return proxy(block,1,#block+1,true)
end
function M.groups(block)
    local groups = {}
    local i = 2
    while i < #block do
        local _, p, name = block:find("^\n ([a-z]+) = {",i)
        if not p then error("invalid public group header") end
        local last, close = block:find("\n },",p+1,true)
        if not last or groups[name] then error("invalid public group boundary") end
        groups[name] = proxy(block,p+1,last,false)
        i = close+1
    end
    return groups
end
return M
