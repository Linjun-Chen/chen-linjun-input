-- SPDX-License-Identifier: GPL-3.0-or-later
-- Rime runs many short-lived filters next to large, long-lived dictionary
-- tables. Select the collector once when this translator loads. Keep the
-- upstream step for coroutine cleanup and leave other Lua versions alone.
-- https://github.com/hchunhui/librime-lua/issues/307
if _VERSION == "Lua 5.4" then
    pcall(collectgarbage, "generational", 20, 100)
end

local function force_gc()
    collectgarbage("step")
end

return force_gc
