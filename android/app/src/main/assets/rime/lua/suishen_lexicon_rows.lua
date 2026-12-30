-- SPDX-License-Identifier: GPL-3.0-or-later
-- Read-only access to the bundled word lists. The only retained keys are
-- public two-letter prefixes. Do not memoize lookups or keep typed text.
local M = {}
local function index(rows, decode)
    return setmetatable({}, {
        __metatable = false,
        __index = function(_, key)
            if type(key) ~= "string" or not key:match("^[a-z]+$") then return end
            local row = rows[key:sub(1, 2)]
            if not row then return end
            return decode(row, key)
        end,
    })
end

function M.set(rows)
    return index(rows, function(row, key)
        if row:find("|" .. key .. "|", 1, true) then return true end
    end)
end

local function cell(row, key)
    local _, p = row:find(";" .. key .. "=", 1, true)
    if p then return row:sub(p + 1, row:find(";", p + 1, true) - 1) end
end

function M.values(rows)
    return index(rows, cell)
end

function M.forms(rows)
    return index(rows, function(row, key)
        local value = cell(row, key)
        if value then
            local forms = {}
            for word in value:gmatch("[a-zA-Z]+") do forms[#forms + 1] = word end
            if value:sub(-1) == "+" then forms.lower = true end
            return forms
        end
    end)
end
return M
