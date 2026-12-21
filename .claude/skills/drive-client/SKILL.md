---
name: drive-client
description: Drives the Minecraft client window on this Mac for screenshots and videos: smooth cursor glides, clicks on menu slots by number, drags, keys, and window shots, played by Hammerspoon from one JSON scenario. Use when the owner wants to film or screenshot Allay in the game, or to click through a menu in the client.
argument-hint: "[what to show]"
---

# Drive the client

Hammerspoon runs `director.lua` (next to this file) and plays a whole scenario in real time: the cursor glides along a curve with easing, clicks land on slots worked out from the window and the GUI scale, keys go to the game. You write the scenario once, send it with one command, and look at one shot at the end. Don't take screenshots between steps to find where to click: the slot math already knows.

The world (time, weather, teleports, items, Allay's commands) is set up through the project's MCP, not typed into chat. Type in the scenario only what the viewer should see a player type. The README's screenshots and clips have their own pipeline, `tools/shots/shoot.py` (`.claude/rules/screenshots.md`): this skill is for new and one-off scenes.

## Before the first run

1. Hammerspoon runs (`open -a Hammerspoon`) and loads `director.lua` through `~/.hammerspoon/init.lua`. After editing `director.lua`, reload: `hs -c 'hs.reload()'` or the menu bar icon.
2. Hammerspoon has Accessibility (clicks and keys) and Screen Recording (`shot`) in System Settings → Privacy & Security.
3. `python3 -I .claude/skills/drive-client/director.py where` answers with the game window, its framebuffer, and the GUI scale.

## Running

```sh
python3 -I .claude/skills/drive-client/director.py run scene.json                   # a file, a JSON literal, or - for stdin
python3 -I .claude/skills/drive-client/director.py point '{"slot":13,"rows":6}'   # where a target lands, nothing pressed
python3 -I .claude/skills/drive-client/director.py stop
```

`run` waits until the scenario has played and prints one line: `"status":"done"`, or `"failed"` with the step number and the error. Exit code 0 means every step played. Held keys and buttons are let go when a run ends, fails, or stops.

A scenario is a list of steps, or `{"gap": 150, "steps": […]}`. `gap` is the pause between steps in ms (150 by default), so the game has a frame to open a menu before the cursor moves into it.

## Steps

| Step | What it does |
|---|---|
| `{"focus": true}` | Brings the game window to the front. Start every scenario with it. |
| `{"size": [1920, 1080]}` | Makes the game's area that many framebuffer pixels and centers the window. Windowed mode only: F11 leaves fullscreen. |
| `{"move": TARGET}` | Glides the cursor to the target. |
| `{"click": TARGET}` | Glides there and clicks. `{"click": true}` clicks where the cursor is. |
| `{"drag": [TARGET, TARGET, …]}` | Holds the button from the first target through the others: spreading a stack over slots. |
| `{"key": "e"}` | Taps a key, named as in `hs.keycodes.map`: `escape`, `return`, `space`, `tab`, `f1`, `t`, `/`. |
| `{"hold": "w", "ms": 1500}` | Holds a key: walking, sneaking. |
| `{"type": "/ask how do I…"}` | Types text into the chat or a sign. |
| `{"scroll": 1}` | Turns the wheel by lines: the hotbar slot. |
| `{"wait": 800}` | Pauses. |
| `{"shot": "~/shots/menu.png", "width": 1280}` | Saves the game window, scaled to `width` when given. |

`move`, `click`, and `drag` take `ms` (the glide's length: 200 ms plus 0.8 ms a point by default, 900 at most), `ease` (`inOutCubic` by default, `outCubic`, `inOutSine`, `linear`), and `curve` (how far the path bends aside: 0.1 by default, 0 for a straight line, negative for the other side). `click` and `drag` also take `button` (`left` or `right`) and `mods` (`["shift"]` for a shift-click), `click` takes `count`. `key` and `hold` take `mods`.

## Targets

| Target | Where |
|---|---|
| `{"slot": 13, "rows": 6}` | A slot of a chest menu with that many rows (3 by default). |
| `{"slot": 2, "menu": "hopper"}` | A slot of another menu: `chest`, `hopper`, `dispenser` or `dropper`, `inventory` (the player's own screen, E). |
| `{"gui": [x, y]}` | GUI units from the game area's corner, the way the game lays out its screens. |
| `{"at": [0.5, 0.62]}` | A fraction of the game's area: buttons on the title and pause screens. |
| `{"px": [x, y]}` | Framebuffer pixels from the game area's corner, as in a full-size shot of it. |
| `{"pt": [x, y]}` | Screen points. |
| `{"rel": [dx, dy]}` | Points from where the cursor is. |

Slots are numbered as Bukkit's raw slots in that view, the numbers the plugin's code uses: the menu's own slots row by row, then the player's 27 inventory slots, then the 9 of the hotbar. In a 6-row chest that's 0–53 for the menu, 54–80 for the inventory, 81–89 for the hotbar. In `inventory`, 0 is the crafting result, 1–4 the crafting grid, 5–8 the armor from the helmet down, 9–35 the inventory, 36–44 the hotbar, 45 the offhand.

The director places them as the game does: a menu sits in the middle of the GUI-scaled screen, slots are 18 units apart, and a slot's center lies 8 units in from its corner. The GUI scale is `guiScale` from `~/Library/Application Support/minecraft/options.txt`, capped by the window's size (0 means the largest that fits). The game writes that file when you leave its options screen. Two things move a menu away from the math: an open recipe book in the inventory and crafting screens (close it), and the creative inventory, which has its own layout.

## Camera and video

Don't turn the camera with posted mouse moves: in the game, Minecraft reads raw mouse deltas, and a glide comes out as jerks. For stills, set the view through the MCP (a teleport with yaw and pitch) and hide the HUD with `{"key": "f1"}`.

For moving shots, record with ReplayMod (Fabric, https://modrinth.com/mod/replaymod: check it has a build for the game version). Play the scene while it records, then place camera keyframes in its replay editor. ReplayMod smooths the path between them and renders the video at any resolution and frame rate, however fast the Mac played the scene. The director can play the scene while ReplayMod records, so menu clicks come out the same on every take.

## A scenario

Open a 6-row menu, linger on one button, click another, and save the result. Swap `/menu` for the command that opens the menu you film:

```json
{"steps": [
  {"focus": true},
  {"key": "t"}, {"type": "/menu"}, {"key": "return"},
  {"wait": 400},
  {"move": {"slot": 22, "rows": 6}, "ms": 700},
  {"wait": 600},
  {"click": {"slot": 31, "rows": 6}},
  {"wait": 500},
  {"shot": "~/shots/menu.png", "width": 1280}
]}
```
