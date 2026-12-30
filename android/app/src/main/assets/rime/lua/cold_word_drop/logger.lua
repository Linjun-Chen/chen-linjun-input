-- runLog.lua
-- Copyright (C) 2023 yaoyuan.dou <douyaoyuan@126.com>

-- Offline distribution: never persist per-key traces, even if a theme requests them.
local function disabled() end
return { setDbg = disabled, writeLog = disabled, test = disabled, init = disabled }
