-- Drives the Minecraft client window for agents: smooth cursor moves, clicks, drags, keys, and window shots.
-- ~/.hammerspoon/init.lua loads this file. An agent posts a whole scenario to 127.0.0.1:7777 with director.py,
-- and the steps play here in real time, with no round-trip to the agent between them. SKILL.md has the format.

local PORT = 7777
local FRAME = 1 / 120
local TITLEBAR = 28 -- points above the game's area in windowed mode
local HOME = os.getenv("HOME")
local OPTIONS = HOME .. "/Library/Application Support/minecraft/options.txt"
local TOKEN_FILE = hs.configdir .. "/director.token"

local ev = hs.eventtap.event
local T = ev.types

local run = { id = 0, status = "idle", step = 0, total = 0 }
local held = { keys = {}, button = nil }

local function fail(message) error(message, 0) end

-- The game window and how the game lays out its GUI in it.

local function isGame(w)
  local title = w and w:title() or ""
  return title:match("^Minecraft") ~= nil and not title:find("Launcher", 1, true)
end

local function gameWindow()
  local front = hs.window.frontmostWindow()
  if isGame(front) then return front end
  for _, w in ipairs(hs.window.allWindows()) do
    if isGame(w) then return w end
  end
  fail("the Minecraft window isn't open")
end

local function guiSetting()
  local f = io.open(OPTIONS, "r")
  if not f then return 0 end
  for line in f:lines() do
    local value = line:match("^guiScale:(%d+)")
    if value then f:close() return tonumber(value) end
  end
  f:close()
  return 0
end

-- The same steps as Minecraft's Window.calculateScale and setGuiScale.
local function geometry()
  local w = gameWindow()
  local frame, screen = w:frame(), w:screen()
  local backing = screen:currentMode().scale or 2
  local full = w:isFullScreen()
  local bar = full and 0 or TITLEBAR
  local content = { x = frame.x, y = frame.y + bar, w = frame.w, h = frame.h - bar }
  local fbw, fbh = math.floor(content.w * backing + 0.5), math.floor(content.h * backing + 0.5)
  local want, scale = guiSetting(), 1
  while scale ~= want and scale < fbw and scale < fbh and fbw // (scale + 1) >= 320 and fbh // (scale + 1) >= 240 do
    scale = scale + 1
  end
  return { win = w, full = full, content = content, backing = backing, fbw = fbw, fbh = fbh, scale = scale,
    gw = math.ceil(fbw / scale), gh = math.ceil(fbh / scale) }
end

-- Slot corners in GUI units from the menu's corner, numbered as Bukkit's raw slots in that view:
-- the menu's own slots, then the player's 27 inventory slots, then the hotbar.
local function playerSlots(list, inventoryY, hotbarY)
  for r = 0, 2 do for c = 0, 8 do list[#list + 1] = { 8 + c * 18, inventoryY + r * 18 } end end
  for c = 0, 8 do list[#list + 1] = { 8 + c * 18, hotbarY } end
  return list
end

local function dispenser()
  local list = {}
  for r = 0, 2 do for c = 0, 2 do list[#list + 1] = { 62 + c * 18, 17 + r * 18 } end end
  return 176, 166, playerSlots(list, 84, 142)
end

local layouts = {
  chest = function(rows)
    rows = rows or 3
    if rows < 1 or rows > 6 then fail("a chest menu has 1 to 6 rows") end
    local list = {}
    for r = 0, rows - 1 do for c = 0, 8 do list[#list + 1] = { 8 + c * 18, 18 + r * 18 } end end
    local shift = (rows - 4) * 18
    return 176, 114 + rows * 18, playerSlots(list, 103 + shift, 161 + shift)
  end,
  hopper = function()
    local list = {}
    for i = 0, 4 do list[#list + 1] = { 44 + i * 18, 20 } end
    return 176, 133, playerSlots(list, 51, 109)
  end,
  dispenser = dispenser,
  dropper = dispenser,
  inventory = function()
    local list = { { 154, 28 } }
    for r = 0, 1 do for c = 0, 1 do list[#list + 1] = { 98 + c * 18, 18 + r * 18 } end end
    for i = 0, 3 do list[#list + 1] = { 8, 8 + i * 18 } end
    playerSlots(list, 84, 142)
    list[#list + 1] = { 77, 62 }
    return 176, 166, list
  end,
}

local function point(g, gx, gy)
  return { x = g.content.x + gx * g.scale / g.backing, y = g.content.y + gy * g.scale / g.backing }
end

local function target(t, g)
  if type(t) ~= "table" then fail('a target is an object such as {"slot": 0}') end
  if t.slot or t.gui or t.at or t.px then g = g or geometry() end
  if t.slot then
    local menu = t.menu or "chest"
    local layout = layouts[menu] or fail("unknown menu " .. tostring(menu))
    local width, height, slots = layout(t.rows)
    local s = slots[t.slot + 1] or fail(("no slot %d in %s"):format(t.slot, menu))
    return point(g, (g.gw - width) // 2 + s[1] + 8, (g.gh - height) // 2 + s[2] + 8)
  elseif t.gui then
    return point(g, t.gui[1], t.gui[2])
  elseif t.at then
    return { x = g.content.x + t.at[1] * g.content.w, y = g.content.y + t.at[2] * g.content.h }
  elseif t.px then
    return { x = g.content.x + t.px[1] / g.backing, y = g.content.y + t.px[2] / g.backing }
  elseif t.pt then
    return { x = t.pt[1], y = t.pt[2] }
  elseif t.rel then
    local m = hs.mouse.absolutePosition()
    return { x = m.x + t.rel[1], y = m.y + t.rel[2] }
  end
  fail("unknown target " .. hs.json.encode(t))
end

-- Input.

local function flags(mods)
  local f = {}
  for _, m in ipairs(mods or {}) do f[m] = true end
  return f
end

local function mouse(kind, p, mods, clicks)
  local e = ev.newMouseEvent(kind, p)
  e:setFlags(flags(mods))
  if clicks then e:setProperty(ev.properties.mouseEventClickState, clicks) end
  e:post()
end

local buttons = { left = { T.leftMouseDown, T.leftMouseUp }, right = { T.rightMouseDown, T.rightMouseUp } }

local function press(button, down, mods, clicks)
  button = button or "left"
  local kinds = buttons[button] or fail("unknown button " .. tostring(button))
  mouse(down and kinds[1] or kinds[2], hs.mouse.absolutePosition(), mods, clicks)
  held.button = down and button or nil
end

local function key(name, down, mods)
  if not hs.keycodes.map[name] then fail("unknown key " .. tostring(name)) end
  ev.newKeyEvent(mods or {}, name, down):post()
  held.keys[name] = down or nil
end

local function release()
  for name in pairs(held.keys) do ev.newKeyEvent({}, name, false):post() end
  held.keys = {}
  if held.button then press(held.button, false) end
end

-- A run is a coroutine: sleep() yields to a timer, so Hammerspoon stays responsive while a scene plays.

local function resume(co)
  local ok, err = coroutine.resume(co)
  if not ok then
    run.status, run.error = "failed", tostring(err)
  elseif coroutine.status(co) == "dead" then
    run.status = "done"
  end
  if run.status ~= "running" then
    run.timer = nil
    release()
  end
end

local function sleep(seconds)
  local co = coroutine.running()
  run.timer = hs.timer.doAfter(seconds, function() resume(co) end)
  coroutine.yield()
  if run.stop then fail("stopped") end
end

local eases = {
  linear = function(t) return t end,
  outCubic = function(t) return 1 - (1 - t) ^ 3 end,
  inOutCubic = function(t) return t < 0.5 and 4 * t ^ 3 or 1 - (-2 * t + 2) ^ 3 / 2 end,
  inOutSine = function(t) return -(math.cos(math.pi * t) - 1) / 2 end,
}

-- Glides along a quadratic Bezier curve bent aside by curve, timed by the clock rather than by frames.
local function glide(p, s)
  local from = hs.mouse.absolutePosition()
  local dx, dy = p.x - from.x, p.y - from.y
  local ms = s.ms or math.min(900, 200 + math.sqrt(dx * dx + dy * dy) * 0.8)
  local bend = s.curve or 0.1
  local cx, cy = from.x + dx / 2 - dy * bend, from.y + dy / 2 + dx * bend
  local ease = eases[s.ease or "inOutCubic"] or fail("unknown ease " .. tostring(s.ease))
  local kind = held.button == "left" and T.leftMouseDragged or held.button == "right" and T.rightMouseDragged or T.mouseMoved
  local start = hs.timer.absoluteTime()
  repeat
    local t = ms > 0 and math.min(1, (hs.timer.absoluteTime() - start) / (ms * 1e6)) or 1
    local e = ease(t)
    local u = 1 - e
    mouse(kind, { x = u * u * from.x + 2 * u * e * cx + e * e * p.x, y = u * u * from.y + 2 * u * e * cy + e * e * p.y }, s.mods)
    if t < 1 then sleep(FRAME) end
  until t >= 1
end

local actions = {}

function actions.focus(_, g)
  g.win:focus()
  sleep(0.3)
  return geometry()
end

function actions.size(s, g)
  if g.full then fail("the game is fullscreen: press F11 first") end
  local w, h = s.size[1] / g.backing, s.size[2] / g.backing + TITLEBAR
  local sf = g.win:screen():frame()
  if w > sf.w or h > sf.h then fail(("%dx%d px doesn't fit this screen"):format(s.size[1], s.size[2])) end
  g.win:setFrame({ x = sf.x + (sf.w - w) / 2, y = sf.y + (sf.h - h) / 2, w = w, h = h }, 0)
  sleep(0.3)
  return geometry()
end

function actions.move(s, g) glide(target(s.move, g), s) end

function actions.click(s, g)
  if type(s.click) == "table" then glide(target(s.click, g), s) end
  for i = 1, s.count or 1 do
    press(s.button, true, s.mods, i)
    sleep(0.04)
    press(s.button, false, s.mods, i)
    sleep(0.06)
  end
end

function actions.drag(s, g)
  local path = s.drag
  if type(path) ~= "table" or #path < 2 then fail("drag takes two targets or more") end
  glide(target(path[1], g), s)
  press(s.button, true, s.mods)
  sleep(0.05)
  for i = 2, #path do
    glide(target(path[i], g), s)
    sleep(0.05)
  end
  press(s.button, false, s.mods)
end

function actions.key(s)
  key(s.key, true, s.mods)
  sleep(0.04)
  key(s.key, false, s.mods)
end

function actions.hold(s)
  key(s.hold, true, s.mods)
  sleep((s.ms or 1000) / 1000)
  key(s.hold, false, s.mods)
end

function actions.type(s) hs.eventtap.keyStrokes(s.type) end

function actions.scroll(s) ev.newScrollEvent({ 0, s.scroll }, {}, "line"):post() end

function actions.wait(s) sleep(s.wait / 1000) end

function actions.shot(s, g)
  local path = s.shot:gsub("^~/", HOME .. "/")
  local image = g.win:snapshot() or fail("no snapshot: give Hammerspoon Screen Recording")
  if s.width then
    local size = image:size()
    image = image:setSize({ w = s.width, h = math.floor(s.width * size.h / size.w) }, true)
  end
  if not image:saveToFile(path) then fail("couldn't save " .. path) end
end

local order = { "focus", "size", "move", "click", "drag", "key", "hold", "type", "scroll", "wait", "shot" }

-- Steps that need no window, so a scenario can wait or press keys before the game is up.
local windowless = { key = true, hold = true, type = true, scroll = true, wait = true, move = true, click = true, drag = true }

local function play(s, g)
  for _, name in ipairs(order) do
    if s[name] ~= nil then
      if not g and not windowless[name] then g = geometry() end
      return actions[name](s, g) or g
    end
  end
  fail("a step needs one of: " .. table.concat(order, ", "))
end

local function report()
  return { id = run.id, status = run.status, step = run.step, total = run.total, error = run.error }
end

local function start(body)
  if run.status == "running" then fail(("run %d is still playing"):format(run.id)) end
  local steps = body.steps or body
  local gap = (body.gap or 150) / 1000
  if type(steps) ~= "table" or #steps == 0 then fail("no steps") end
  run = { id = run.id + 1, status = "running", step = 0, total = #steps }
  run.co = coroutine.create(function()
    local g
    for i, s in ipairs(steps) do
      run.step = i
      g = play(s, g)
      if i < #steps and gap > 0 then sleep(gap) end
    end
  end)
  resume(run.co)
  return report()
end

local function stop()
  if run.status == "running" then
    run.stop = true
    if run.timer then run.timer:stop() resume(run.co) end
  end
  return report()
end

local function where()
  local g = geometry()
  local m = hs.mouse.absolutePosition()
  return { title = g.win:title(), fullscreen = g.full, content = g.content, backing = g.backing,
    framebuffer = { g.fbw, g.fbh }, guiScale = g.scale, gui = { g.gw, g.gh }, mouse = { m.x, m.y } }
end

local function handle(method, path, body)
  if path == "/status" then return report() end
  if path == "/where" then return where() end
  if path == "/stop" then return stop() end
  if method == "POST" and path == "/run" then return start(hs.json.decode(body)) end
  if method == "POST" and path == "/point" then return target(hs.json.decode(body), geometry()) end
  fail("unknown request " .. method .. " " .. path)
end

-- Only clients that can read the token file (this user) may drive the mouse.
os.execute("umask 077 && : > '" .. TOKEN_FILE .. "'")
local TOKEN = hs.host.uuid()
local tokenFile = io.open(TOKEN_FILE, "w")
tokenFile:write(TOKEN)
tokenFile:close()

local json = { ["Content-Type"] = "application/json" }
DirectorServer = hs.httpserver.new(false, false)
DirectorServer:setInterface("localhost")
DirectorServer:setPort(PORT)
DirectorServer:setCallback(function(method, path, headers, body)
  local given
  for name, value in pairs(headers or {}) do
    if name:lower() == "x-token" then given = value end
  end
  if given ~= TOKEN then return hs.json.encode({ error = "bad token" }), 403, json end
  local ok, result = pcall(handle, method, path:match("^[^?]*"), body)
  return hs.json.encode(ok and result or { error = tostring(result) }), ok and 200 or 400, json
end)
DirectorServer:start()

-- For checks from the hs CLI: hs -c 'return hs.json.encode(Director.target({slot = 0}, g))'.
Director = { target = target, geometry = geometry }
