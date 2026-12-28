# Changelog

The “Release” workflow takes the notes for a version from its section here, unless you type them into its `changelog` field. Since 6.37.0 each version sorts its points under “### New”, “### Improved”, “### Fixed”, and “### Updated” (dependencies), and Allay counts the first three in “What’s new”, the message operators get after an update. Its short summaries for players live in `whats-new/`.

## 7.1.0

### New

- 🧊 **Runs on Minecraft 26.4.1.** Allay runs on Paper and Spigot, Fabric, and NeoForge 26.4.1; Paper's and NeoForge's builds for it are still beta. It knows the new Freezing potion and sorts ice balls with the other mob drops.
- ⚠️ **Before you update:** move the server to 26.4.1 first. This version of Allay doesn't start on 26.3; Allay 7.0.1 stays on the stores for it.

### Fixed

- 🔨 **Anvil prices for Loyalty and Lunge.** Allay's anvil cost estimate now matches the game for both.

### Updated

- ⬆️ Updated ModDevGradle to 2.0.152, Fabric API to 0.170.1, NeoForge to 26.4.1.7-beta, NeoForm to 26.4.1-1, paper-api to build 93, Text Placeholder API to 3.3.0, Open Parties and Claims' API to 0.34.2, Flan's API to its 26.4 build, and fabric-permissions-api to 0.7.2.

## 7.0.1

### Updated

- ⬆️ Updated Fabric API to 0.170.0, NeoForm to 26.3-2, and ModDevGradle to 2.0.151.

## 7.0.0

### New

- 🧰 **`/allay panel`: your server in a chest.** Operators see the plan or the trial and how much of the limit is used, and change the plan, top up, restore a purchase, or open the server control panel from there. Payment links open in a window only you see. [Paying for the model](https://github.com/allay-ai/minecraft/wiki/Paying-for-the-model#the-panel)
- 🖥️ **The server control panel in the browser.** One click in `/allay panel` signs you in to your server’s own page on allay.chat, no account or password needed: usage, players, the license, and plans. It never shows what players asked.
- 🎁 **A free trial on allay.chat.** A new server tries Allay for free before it pays, and `/allay panel` shows when the trial ends. When it’s over, players read so plainly and admins get a **[Subscribe]** button.
- 💡 **A hint before the limit runs out.** From 80% of the limit used, admins see a quiet line under an answer with **[Subscribe]**, at most once an hour.

### Improved

- 🧾 **Texts about paying match 7.0.** The help, the pay buttons, and the note on a taken Solo license no longer send you to the Telegram bot: paying and handing a Solo license on happen in `/allay panel`.
- ⏳ **A busy server makes questions wait, not fail.** When allay.chat already works on many of a server’s questions, a new one waits its turn, and the action bar shows its place in line. [Asking Allay](https://github.com/allay-ai/minecraft/wiki/Asking-Allay)
- ⚡ **A payment shows up at once.** Right after you pay, Allay checks often, so the new plan works within moments.
- 🖥️ **allay.chat knows your server better.** Allay sends the server’s player count along with its name and MOTD. The wiki now explains how one license serves a whole BungeeCord or Velocity network. [Paying for the model](https://github.com/allay-ai/minecraft/wiki/Paying-for-the-model)
- 🔏 **An honest consent notice on a copy of allay.chat.** On a backend that copies allay.chat under another domain, players read that whoever runs it keeps their data. allay.chat’s own notice stays the same, so nobody agrees again.
- 📊 **Plan on Fabric counts Allay’s use too.** Questions, tokens, cost, and answer times show for the server and each player, as on Bukkit.
- 🏷️ **The mods introduce themselves.** Their requests to the backend name Fabric or NeoForge instead of Spigot.

### Fixed

- 🧭 **Output chests in a mod’s dimension.** On Fabric and NeoForge an agent no longer forgets the chests you chose for its output when you stand in a dimension a mod adds.
- 🧱 **The builder keeps its pace on Fabric and NeoForge.** After a pause it no longer puts down a second’s worth of blocks at once.

## 6.39.2

### Updated

- ⬆️ Updated Gradle to 9.9.4, Fabric Loom to 1.20.2, ModDevGradle to 2.0.150, Fabric API to 0.169.4, and paper-api to build 277.

## 6.39.1

### Improved

- 👥 **License limits read plainly.** allay.chat limits how many players and servers one license serves. A player past the limit now reads that the server’s license is full instead of “Access denied”, and the log tells operators why and what fixes it.

## 6.39.0

### New

- 📰 **What’s new after an update.** At their first join after an update, operators see what it brought, in their language, with **[Full list]**. Skipped versions add up into one message, and **[Don’t show again]** stops it. [Installation](https://github.com/allay-ai/minecraft/wiki/Installation)
- 📬 **A newer Allay is news too.** Allay checks GitHub for a newer release at start and twice a day, writes a line to the log, and tells operators once, with **[Download]**. You can turn the check off. [Configuration](https://github.com/allay-ai/minecraft/wiki/Configuration)

### Fixed

- 🗣️ **`/allay language <code>` works again.** Picking a language by its code no longer crashes the server.

## 6.38.6

### Updated

- ⬆️ Updated Kotlin to 2.5.0, Fabric API to 0.169.0, NeoForge to 26.3.0.119, paper-api to build 273, and Plan's API to 5.9-R1.5.

## 6.38.5

### Updated

- ⬆️ Updated Fabric API to 0.167.0, NeoForge to 26.3.0.118, paper-api to build 271, Plan's API to 5.9-R1.4, and Open Parties and Claims' API to 0.34.1.

## 6.38.4

### Updated

- ⬆️ Updated NeoForge to 26.3.0.115, paper-api to build 259, and Flan's API to 1.12.9.

## 6.38.3

### Updated

- ⬆️ Updated kotlinx-serialization to 1.13.0, Fabric API to 0.166.2, NeoForge to 26.3.0.103, paper-api to build 253, and the WorldAPI expansion library to 2.1.0.

## 6.38.2

### New

- 👻 **The preview stands as the build will.** You see it whole, in full-size blocks only you see, and walk into its walls as into a real house. The world itself never changes, and the preview costs the server nothing. [Builds](https://github.com/allay-ai/minecraft/wiki/Builds)

### Improved

- 📋 **The estimate is a chest.** Each material shows as its item, what’s short first, with how many the build takes and how many you have.
- ⛏️ **Drops as a player gets them.** Stone and ores drop only for a fitting pickaxe from your things, which wears as in the game, so a wooden pickaxe no longer eats diamond ore.
- 🛠️ **No author’s tools.** Builds leave out command blocks, barriers, light, and structure blocks, so the builder no longer asks for them.
- 📚 **A catalog checked by hand.** Every build was tried in the game: 33 remain, from a watchtower to a baroque palace.
- 📦 **Smaller things.** Spare items fall at your feet in full stacks, paintings hang where their author put them, and a waiting builder remembers what it waits for across a restart.

### Fixed

- ⏯️ **A skip or a swap frees a waiting builder.** Leave out the block it waited for, and it goes on at once.
- 🚫 **No free blocks.** A swap to water, lava, fire, or a free head is refused, so a build is no endless source of lava.
- 🧱 **Builds look as their authors saved them.** Old slabs, signs, doors, and stone floors sunk into a hillside come out right.
- 📏 **Within the world’s height.** A preview too high or too low moves until it fits.
- 🕳️ **Basements and pits are dug out.** Cellars, tunnels, and arena pits no longer stay full of earth.
- 🌾 **Grass and flowers never get in the way.** A build’s own plants pass over spots where something already stands.
- 🔁 **A finished builder makes room.** One that only waits for you to clear spots counts as done, so a new build can start.

## 6.38.1

### Improved

- 📏 **Long messages in the game’s lines.** Text over 256 characters goes out as several lines, split between words, colors kept. Needs Allay Server 6.34.1.

### Fixed

- 🔇 **Mutes count for Allay too.** A muted player can no longer whisper through Allay: its private messages go out as if typed, so mute plugins see them.
- ✅ **“Sent” means sent.** A line a mute or a chat filter stopped is no longer reported as sent or kept in the chat history.
- 🔒 **Paper’s chat channels stay closed.** Staff, party, and local lines of chat plugins like CarbonChat are no longer kept as public.
- 📦 **Smaller things.** One bad batch of chat lines no longer blocks every line after it, and a line you typed while Allay sent one no longer passes for Allay’s.

## 6.38.0

### New

- 📜 **Allay reads the chat with you.** Ask “what did he just write?”, “translate what Steve said”, or “is his offer a scam?”, and Allay reads the last 72 hours of the chat you could see. Needs Allay Server 6.34. [What Allay can do](https://github.com/allay-ai/minecraft/wiki/What-Allay-can-do#the-servers-chat)
- ✉️ **Replies that go back the right way.** “Tell him I have no diamonds” gets a reply in his language with a **Reply** button, private for a private message. Say “send it”, and Allay sends it at once.
- 🔧 **For server owners.** The backend keeps the chat sealed for 72 hours, and `/allay privacy` tells players so. You can turn it off, and `/allay chathistory reset` erases everything kept. [Configuration](https://github.com/allay-ai/minecraft/wiki/Configuration)

## 6.37.1

### Improved

- 🏷️ **Labels in your language.** Labels over chests, furnaces, and brewing stands name things in the player’s language, and a chest’s label is two short lines that no longer run into its neighbor’s.

## 6.37.0

### New

- 🏠 **Builds from Allay’s catalog.** Ask for “a modern villa”, and Allay finds real builds by their authors and shows one in front of you as a preview only you see. Move it, turn it, mirror it, or swap its blocks. [Builds](https://github.com/allay-ai/minecraft/wiki/Builds)
- 👷 **The builder.** Say “build it”, and an agent builds the preview from your inventory and the chests around, layer by layer. Short of something, it says what and goes on once it’s there, and it survives restarts.
- 🖼️ **The details of a build.** Banners, heads, item frames, paintings, and armor stands go up too, and builds from older game versions ask for blocks by today’s names.
- 🌳 **The site makes way.** The builder clears the world’s ground and trees first and gives you what drops. What a player built stays, and fences, stairs, and doors join as in the game.
- 📋 **What a build takes.** The estimate shows each material, what you have, and what’s short. In creative it just lists the blocks.
- 🧩 **The chunk you stand in.** “Is this a slime chunk?” or “which region file?”: Allay tells you, and operators get the seed too.
- 🕐 **Pick your time zone in `/allay`.** The clock opens a window with your country’s zones and the time in each.
- ⚠️ **Before you update: builds are off by default.** Turn them on with `building.enabled: true` in `config.yml`. They need Allay Server 6.33. [Builds](https://github.com/allay-ai/minecraft/wiki/Builds#for-server-owners)

### Improved

- 🧭 **The way’s bar shows how far you got.** A trail’s boss bar adds how much of the way is behind you.
- 🕰️ **Each player’s own time.** A player who never set a time zone gets their country’s, and Allay no longer falls back to Moscow time. A zone you set in `config.yml` stays.
- 🎮 **Allay knows your game mode.** Every question carries your game mode, the day, the time, and the weather, so Allay never asks for blocks you don’t need in creative. An agent’s last line no longer shows twice.

### Fixed

- 🗣️ **Better wording sticks.** A release’s new texts no longer fall back to the old ones after a restart. If your copy already fell back, delete its lang file to get the new texts. [Languages](https://github.com/allay-ai/minecraft/wiki/Languages)

## 6.36.0

- 🔌 **A stop button while Allay can’t reach its server.** After a few failed tries the chat says so and offers **[Cancel]**.
- ⏹️ **Waiting agents have a stop button.** **[Stop]** shows under a waiting agent’s line and under each reminder.

## 6.35.0

- 🔌 **Allay rides out a lost connection.** When its server restarts or the network drops, Allay keeps reconnecting for a few minutes and says so. With Allay Server 6.31 a cut answer goes on where it stopped, and a question never runs or costs twice.
- 🤖 **Agents outlive a restart.** An agent no longer ends when you leave or the server stops: with Allay Server 6.31 it comes back when you join, counting what furnaces made meanwhile.
- ⏳ **Agents wait for your items.** When a job needs something only you can get, the agent waits without taking a slot, reminds you what’s missing, and carries on once it’s there. [Automation agents](https://github.com/allay-ai/minecraft/wiki/Automation-agents)
- 🔒 **The ender chest only when you allow it.** Agents ask before they take from your ender chest, and “take only from these chests” keeps them to the ones you click.

## 6.34.0

- 🧱 **No more builds drawn block by block.** The experimental drafts came out wrong too often, so they’re gone. Builds come back as previews of real schematics.

## 6.33.1

- 🏆 **Allay sees how far you are.** Advancements of many steps come with their progress, like 3/26, so Allay can tell you what’s left.

## 6.33.0

- 🧩 **Expansion API 2.** Plugins and mods add tools to Allay in fewer lines, and Allay checks every argument before their code runs. Plugins built for API 1 keep working. [Expansions](https://github.com/allay-ai/minecraft/wiki/Expansions)

## 6.32.0

- ⚠️ **Before you update: Allay in WorldAPI needs WorldAPI 4.5.0.** With an older one, Allay logs a line and runs on without it. Paths and fields stay the same, so the Grafana dashboard keeps working. [Integrations](https://github.com/allay-ai/minecraft/wiki/Integrations#worldapi)
- 🌐 **WorldAPI clients ask right the first time.** Each path says what it takes, a player is found by name or UUID, and leaderboards return 50 players by default.

## 6.31.0

- 📊 **bStats.** The Paper and Spigot plugin reports to bStats how servers use Allay: languages, plans, questions, and answer times. You can turn it off in `config.yml`. [Integrations](https://github.com/allay-ai/minecraft/wiki/Integrations#bstats)
- 🌐 **Allay in WorldAPI.** WorldAPI serves Allay’s questions, tokens, and answer times for the server and each player, and every release carries a Grafana dashboard for them.
- 📈 **More in Plan.** Allay’s block shows questions, tokens, cost, and answer times for each player and for the whole server.

## 6.30.1

- 📦 **Fresher dependencies.** Built with Gradle 9.9.0, Fabric Loom 1.19.4, Fabric API 0.165.2, and Paper API 26.3 build 245.

## 6.30.0

- 🏷️ **Tool lines name things in your language.** “Searching for Diamond” instead of an item id.

## 6.29.0

- 🗣️ **New wording reaches your server.** A release’s better texts now replace the lines you never changed, and the lines you edited stay yours. [Languages](https://github.com/allay-ai/minecraft/wiki/Languages)
- 🗂️ **A tidier memory window.** Only tags that several memories share get a filter button.
- 🔎 **Finding items got smarter.** Allay finds items by their names in any language, plugins’ items too, up to 8 at once, and glowing chests name the item in your language. Several at once needs Allay Server 6.28.
- 📦 **Smaller things.** Allay knows what you hold, crafting reads names in any language, and the anvil and chest tools forgive more mistakes.

## 6.28.0

- 🗂️ **A memory window with order.** `/allay memory` shows pinned memories first, then places nearest first, each marked by its kind, with your most used tags as filters. A memory opens with buttons to pin, edit, or forget it. Needs Allay Server 6.27.

## 6.27.0

- 🧮 **A count for each item.** “One redstone torch and six repeaters” now plans one and six. Needs Allay Server 6.26.

## 6.26.0

- 🟪 **Agents reach your ender chest.** “Put the iron blocks into my ender chest” now works while you stand by one: agents fill, empty, and sort it, and furnaces and stands can deliver there. Needs Allay Server 6.25.
- 👀 **The way stays out of your face.** The trail runs knee-high and starts two blocks ahead of you, even in a boat.
- 📦 **Smaller things.** Crafting says what it made, and a wall of chests no longer hides a rare block from Allay.

## 6.25.0

- 🏠 **The way home has no clock.** A way button’s trail lasts as long as you keep getting closer, over 50 000 blocks too, and a trail Allay draws lasts up to 12 minutes. A server whose `config.yml` already says 10 minutes keeps that.

## 6.24.0

- ⏱️ **Tools say how long they took.** With OpenTelemetry on, Allay Server 6.24 shows how long each tool waited for the server thread and ran there, so a busy main thread is easy to spot. [Telemetry](https://github.com/allay-ai/server/wiki/Telemetry)

## 6.23.1

- 📦 **Fresh dependencies.** Built against Paper API 26.3 build 237, NeoForge 26.3.0.101, and GriefPrevention 16.18.8. Nothing changes for players.

## 6.23.0

- 🧭 **The way lasts while you walk it.** A trail stays while you get closer and goes out a minute after you stop, so detours and fights no longer end it. It ends the moment you arrive.
- ▶️ **[Continue the way].** When a trail runs out before you get there, a button shows the rest, without a new question.
- 🟦 **A boss bar shows the way.** It shrinks as you get there and shows an arrow, the blocks left, and how far up or down the spot lies. You can pick another display or color. [Configuration](https://github.com/allay-ai/minecraft/wiki/Configuration)
- ⛰️ **The trail goes over hills, not into them.** Its marker shows from 48 blocks, and its particles the whole way.
- 📦 **Smaller things.** The compass works in the Nether and the End and points back at spawn when a trail ends, and “1 block” is no longer “1 blocks”.

## 6.22.1

- 🧭 **The way home lasts until you get there.** A trail to a far spot no longer goes dark after 30 seconds: it lasts about a second per two blocks and ends when you arrive.

## 6.22.0

Agents you can trust with your base. The higher limits need Allay Server 6.22.

- 🤖 **Up to eight agents and hour-long waits.** Server owners can now let each player run up to 8 agents, waiting up to an hour between steps. [Configuration](https://github.com/allay-ai/minecraft/wiki/Configuration)
- 🧱 **No more doubled diamonds.** A chest that became half of a double chest could duplicate items. Every chest now counts once, and Allay checks every item before anything moves.
- 🔒 **Someone else’s claim stays theirs.** Agents no longer use stations or cauldrons in a claim you can’t open.
- 🧹 **Erasing your data stops your agents.** Agents end before an erasure, and they wake only while their player agrees to Allay’s notice.
- 💪 **Agents survive hiccups and say why they stop.** A step cut off by a backend restart goes on, and an agent that ends tells you why.
- 💀 **Nothing lost to the death screen.** While you’re dead or away, smelted items and potions wait at their block, never in an inventory you could lose.
- 📦 **Smaller things.** Plugins’ items no longer pass for the game’s in brewing and crafting, the grindstone keeps names, chest plans hit fewer dead ends, and jobs weigh less on the server.

## 6.21.1

- 🪟 **`/allay status` opens again.** With nothing to pay, the window showed nothing. Now it opens.
- 🔘 **Every button in Allay’s menus clicks.** Every menu button now answers with the game’s click, which only you hear.

## 6.21.0

With Allay Server 6.21, Allay knows about all of this and says where to look and what really happened.

- 🧭 **The way trail points behind you too.** An arrow above the hotbar turns with your view and counts the blocks left.
- 🪧 **No trail ends without a word.** Running out, leaving the dimension, and arriving each get a line.
- 🎆 **Fireworks to your design.** Allay knows the recipes no grid shows, from fireworks to banners and dyed leather, and a crafting agent makes rockets and stars to your description.
- 🧱 **Crafting that finishes.** One request crafts a whole order, a recipe that returns its own item works, and ingredients come from bundles and your ender chest too.
- 📦 **“Give me 20 lapis” gives 20.** A chests agent that finds too few lets a crafting agent make the rest.
- 🔒 **No X-ray through Allay.** Allay sees ores, spawners, and containers only where you could see or open them, and no mobs through walls.
- 🎯 **Answers that match what happened.** A failure shows in red, “none found” says what it couldn’t check, and operator tools report what really happened.
- 🗺️ **Structures by their common names.** “Woodland mansion” or “witch hut” finds the right structure, and an unknown name comes with close ones.
- 🧹 **Two tools fewer.** The farm scan and the light spawn check are gone.

## 6.20.0

Needs Allay Server 6.20.0.

- 🏰 **Tell Allay about your server.** Describe your rules, places, site, and map in `config.yml`, and say how Allay should talk with players. Allay answers with it in mind, its own rules still first. [Configuration](https://github.com/allay-ai/minecraft/wiki/Configuration)

## 6.19.0

Works best with Allay Server 6.19.0.

- 🧾 **“What am I missing for a beacon?”** Allay says what crafting an item takes from your inventory, ender chest, and nearby chests, parts included, and what’s short, without taking anything. The answer matches what the crafting agent would really do.
- ⛏️ **Crafting from scratch.** Iron armor from raw iron, or netherite gear without a diamond piece, now works end to end: the agents smelt and craft the parts on the way, up to four levels deep. Your own pieces, enchanted or worn, still go first.
- 💎 **Clearer shortfalls.** Three diamonds short reads as three diamonds, each part says what it’s for, and nothing you have counts twice, even across a whole set.
- 🪨 **The grindstone.** The crafting agent takes enchantments off an item at a grindstone near you, curses aside, or joins two worn pieces into one. With an anvil near too, it asks which you want. [Automation agents](https://github.com/allay-ai/minecraft/wiki/Automation-agents)
- 🏛️ **Pillars don’t hide tables.** A furnace, stand, or table behind a post counts as in sight when a step aside shows it. A wall still hides it.

## 6.18.2

Nothing changes in the game.

- 🔧 **Fresher libraries.** Newer libraries inside every jar, built against newer Paper and NeoForge.

## 6.18.1

Nothing changes in the game: this is the same Allay, now on Modrinth.

- 📦 **On Modrinth.** [Allay AI](https://modrinth.com/project/allay-ai) is one Modrinth project for the plugin and both mods, built from the same release as on GitHub.
- 💳 **Safer payments on allay.chat.** The backend books every Telegram payment, sells one monthly subscription at a time, stops renewal when someone else takes your server over, and never charges for a license that’s gone. Nothing to update on your side.
- 👤 **Solo plans for the mods.** In your own singleplayer or LAN world, `/allay link` gives a Solo license for one player: 50 ⭐ a week, 150 ⭐ a month, 3000 ⭐ a year.

## 6.18.0

Works best with Allay Server 6.18.3, which allay.chat runs.

- 🥫 **Plugins’ items craft.** The crafting agent makes a plugin’s or data pack’s item from its own recipes, like a Red Bull can, with the parts made on the way. A data pack’s item no longer stands in for the game item it’s built on.
- 💧 **Water bottles.** Crafting and brewing fill glass bottles at water or a nearby cauldron, as in the game, and craft the bottles from glass first. Brewing with only water bottles no longer fails.

## 6.17.0

- 🏷️ **Names in the language Allay answers in.** Items, recipes, and anvil plans use the language Allay talks to you in, not your game’s. Plugins’ items get their translated names too, when the plugin ships them.
- 🧩 **Expansion API 1.3.** An expansion’s tool learns the language Allay answers the player in, so it can name its items in it. [Expansions](https://github.com/allay-ai/minecraft/wiki/Expansions)

## 6.16.1

- 🔘 **Recipe buttons for plugins’ items.** A recipe button for an item like a Red Bull can opens its own recipes instead of showing as plain text, and its ingredients open theirs. A game item’s window no longer lists plugins’ items built on it.

## 6.16.0

The commands lookup needs Allay Server 6.18, which allay.chat runs.

- ⌨️ **Allay knows this server’s commands.** Ask about a plugin’s or mod’s commands, and Allay reads the ones you may run here, with their aliases, source, and usage. Hidden plugins and commands you can’t run never show. [What Allay can do](https://github.com/allay-ai/minecraft/wiki/What-Allay-can-do)
- 🛡️ **`/askx` runs all or nothing.** Allay checks that every command exists and is yours to run before it runs any, and tells you which one failed and why. With Allay Server 6.18 the model fixes it before answering.

## 6.15.0

- 🧩 **Expansion API 1.2.** An expansion decides who gets its tool, so a tool for one world or one item reaches the model only where it fits. [Expansions](https://github.com/allay-ai/minecraft/wiki/Expansions)

## 6.14.0

- 🧩 **Expansion API 1.1.** Other plugins’ tools can answer from a database or the web without holding up the server, and their schemas take nested objects, lists, and bounds. [Expansions](https://github.com/allay-ai/minecraft/wiki/Expansions)

## 6.13.0

Several names at once need Allay Server 6.15, which allay.chat runs.

- 🔎 **Several names in one call.** Allay looks up several items or recipes at once, and the chat shows one line for them all.
- ⚡ **Faster lookups.** Allay builds the server’s catalog of items, potions, recipes, and names once, and again when plugins, data packs, or names change. A search over every item in five languages takes about a sixth of the time.

## 6.12.0

Search and expansions need Allay Server 6.14, which allay.chat runs.

- 🔎 **This server’s things, by any name.** Allay finds items and potions by their name in any language or by id, the game’s, mods’, data packs’, and plugins’ alike: “Potion of Infestation” and «зелье заражения» both brew. A miss names close matches instead of saying a thing doesn’t exist.
- 🧪 **The server’s brews and recipes.** Brewing reads the server’s own recipes, so mods’, data packs’, and Paper plugins’ potion mixes count.
- ⚒️ **The anvil finds the item.** The anvil plan works on any item you have, worn or in the offhand, by name or by the one your books improve. With several, Allay asks which.
- 🧩 **Expansions.** Other plugins and mods add tools, items, and advice to Allay through one library that runs on every platform, under Allay’s safety rules. [Expansions](https://github.com/allay-ai/minecraft/wiki/Expansions)
- 📦 **Smaller things.** Allay downloads the game’s item names in Russian, German, Spanish, and Portuguese once per game version. Server info lists data packs and experiments, and data packs’ enchantments count on the anvil.

## 6.11.0

Allay comes to Fabric and NeoForge. The plugin for Spigot and Paper works as before.

- 🧱 **Two mods.** Allay runs on Fabric 26.3 with Fabric API and on NeoForge 26.3, on dedicated servers and in singleplayer or LAN worlds, with every tool, window, and agent the plugin has. [Installation](https://github.com/allay-ai/minecraft/wiki/Installation)
- 🙅 **Only where Allay runs.** On a server without Allay, a player with the mod hears in one line that Allay can’t answer there. The mods add no blocks or items, so a game with one joins any server.
- 🔑 **One setup for every singleplayer world.** One license and one config serve all your worlds, and a world’s owner links and reloads without cheats. Operator tools still need cheats.
- 🧩 **Integrations in the mods.** Claims mods, Text Placeholder API, LuckPerms, vanish mods, and Plan on Fabric take the place of their Bukkit counterparts. [Integrations](https://github.com/allay-ai/minecraft/wiki/Integrations)
- 🔁 **Nothing doubles after a death.** Automation jobs take ingredients from your inventory as it is after a respawn, so a refill with `keepInventory` can’t copy items.
- 📦 **Smaller things.** Enchanted books Allay gives operators work on an anvil. Spawn protection now counts for the redstone debugger and drafts, and claims for brewing stands everywhere. Sounds take the game’s ids too, and releases carry all three jars.

## 6.10.0

Ready for the Fabric and NeoForge mods to come. Nothing changes in the game.

- 🧱 **More of Allay in its core.** Most of Allay moved into a shared core, so the mods to come behave exactly like the plugin.
- 📦 **Smaller things.** Allay Server 6.12 shows in its admin panel where Allay runs, and a player who meets someone else’s Solo license reads why.

## 6.9.0

Buttons in answers need Allay Server 6.11. With an older backend, answers come without them.

- 🔘 **Buttons in the answer.** Follow-ups, the way, coordinates, notes, and windows sit where they belong in the text, not in a row below it.
- ✉️ **Messages to send.** Ask Allay to write to the others for you, and it shows the message with a **Send** button: nothing goes out until you press it. It can also offer a command for you to run. Neither shows in an answer everyone reads.
- 🧠 **Memory and privacy in windows.** `/allay memory` and `/allay privacy` open windows where you see, add, or forget memories, and download, withdraw, or erase your data.
- 🛠️ **Admins in `/allay`.** Reload, the subscription’s status, and the payment link are buttons now.
- ✂️ **Fewer commands.** `/allay forget`, `recipe`, `enchants`, `villagers`, `brewing`, and `anvil` are gone: Allay offers those windows as buttons when they help.

## 6.8.0

- 🪟 **The notice and the age question in a window.** Allay asks for agreement in the game’s own window instead of thirty-odd lines of chat. One line in chat opens it again.
- 🌍 **The age question only where the law asks it.** Only players from the EU, the EEA, the US, or an unknown country say their age first.

## 6.7.1

- 🏷️ **Your server’s name, not its MOTD.** `/allay link` and the admin panel use the name you gave your server, and the panel shows the whole MOTD.

## 6.7.0

- ⚠️ **Before you update:** move the backend to Allay Server 6.9 first. With an older one, settings, goals, and time zones last only until the server stops, deaths aren’t kept, and exports have no link. A server coming straight from MCBuddy runs Allay 6.6 once first. [Coming from MCBuddy](https://github.com/allay-ai/minecraft/wiki/Coming-from-MCBuddy)
- 🔐 **Nothing personal on your server.** Players’ settings, time zones, goals, and deaths live on Allay’s backend, encrypted, not in the plugin’s folder. What can’t be sent waits safely until the backend is back. [FAQ](https://github.com/allay-ai/minecraft/wiki/FAQ)
- 📍 **Memories with a place.** “Remember there’s a fletcher here” keeps the spot, and Allay finds memories nearest first, measured from where you stand.
- 💀 **Deaths as they lie now.** Allay tells what dropped at your last death, whether the area is loaded, and when the items despawn.
- ✋ **Stricter consent.** Players agree again when the notice or the privacy policy changes, say their age first, and get nothing when too young. allay.chat always asks, and withdrawing erases what the agreement covered.
- 👥 **Other players stay unnamed.** A player who didn’t agree on this server shows as “Player 1”, “Player 2”, and their name never reaches the backend or the AI.
- 📦 **Smaller things.** `/allay privacy export` gives a link good for 24 hours. Allay looks up only players who agreed when they join.

## 6.6.0

Works best with Allay Server 6.8, which pages the history.

- 💀 **Every death, remembered.** Allay keeps each player’s last 100 deaths, so “what killed me last time?” gets an answer, and the last death’s drops survive a restart.
- 🧭 **The right world spawn.** Allay reads the spawn from the respawn world, whatever its dimension, and knows where new players land.
- 🔒 **Your data, all of it.** Export and erasure now cover what the plugin keeps on the server too, even when the backend can’t be reached.

## 6.5.0

- 🏷️ **Name your server.** Give your server a name in `config.yml`, and the admin panel of Allay Server 6.7 heads your server with it. Each name is unique on a backend. [Configuration](https://github.com/allay-ai/minecraft/wiki/Configuration)

## 6.4.0

- 🌐 **Your server’s address in the admin panel.** Set your server’s address in `config.yml`, and the admin panel of Allay Server 6.6 shows where players join.

## 6.3.0

- 🕶️ **Full privacy.** A player turns it on in the `/allay` window or with `/allay privacy full on`, and the admin panel knows them by a pseudonym only. Allay still remembers what they told it. Needs Allay Server 6.5.
- 🪟 **A tidier `/allay` window.** It holds settings only. The recipe, enchanting, and villager windows open from buttons under answers.

## 6.2.0

- 🚫 **A blocked player hears why.** A player the backend’s operators blocked reads “Allay is switched off for you on this server” instead of a general error.

## 6.1.2

- 🌐 **Buttons in your language.** The backend now gets the language of Allay’s messages for you, not your game’s, so buttons come in the language you read. The language of your question still wins.

## 6.1.1

- 🔁 **An updated backend starts answering within the hour.** After the backend moves to 6.1, Allay notices by itself, no reload needed.

## 6.1.0

Pairs with Allay Server 6.1, which keeps each player’s consent.

- ✅ **Players agree before Allay answers.** Before a first question, Allay says what it sends and keeps, where, and that AI writes the answers, with **[I agree]** and **[No, thanks]**. Nothing about a player reaches the backend first. [Configuration](https://github.com/allay-ai/minecraft/wiki/Configuration)
- ↩️ **Take it back.** `/allay privacy withdraw` takes the agreement back and stops the player’s agents, `/allay privacy agree` gives it without a question waiting.
- 📦 **Smaller things.** Russian speaks to every player as «ты». A `license.key` Allay couldn’t read counts as soon as it can, and the log says when it can’t.

## 6.0.0

- ⚠️ **Before you update:** update the plugin before the backend, since Allay 5.x can’t sign in to Allay Server 6.0. A self-hosted backend needs its `PLUGIN_TOKEN` in the new `server.token` in `config.yml`. With allay.chat, nothing changes for a subscription. [Installation](https://github.com/allay-ai/minecraft/wiki/Installation)
- 🔐 **The plugin signs in.** Every request carries your token or license. Both go only to the backend’s own host and stay masked in the log.
- 🔑 **Your own key on allay.chat.** Allay gets itself a free license as identity on the first question. It pays for nothing.
- 🛡️ **`/allay privacy`.** Players see what Allay keeps about them and erase it, and admins export or erase a player’s data on request.
- 🧭 **Clear sign-in errors.** Players read that Allay can’t sign in, and admins read what to set.

## 5.14.3

- 🧪 **Stands kept ready stay ready.** Brewing uses only as many stands of water bottles as the potions asked need, and tops up a half-filled stand before taking another.
- 🛑 **Taking bottles out mid-brew stops the agent** with the reason, instead of leaving it waiting forever.
- 🔍 **It says why a stand doesn’t fit.** Each skipped stand comes with its reason: still brewing, a reagent left in, or finished potions to collect.
- 📦 **Smaller things.** Blaze powder in the fuel slot counts. Water bottles fill only once nothing else is missing, flowing water no longer counts, and filled bottles go back where they were. Status names each stand’s potion and bottles.

## 5.14.2

- 📏 **Agents reach 32 blocks.** Agents and chest searches reach 32 blocks by default, and a player at the edge no longer pauses their agent. A server that set its own radius keeps it.
- 🏷️ **Item names forgive.** Plurals, spaces, and common words like “iron” or “seeds” work, and a miss suggests the names that come close.
- 🔥 **Smelt what you want out.** “Smelt iron” smelts everything you have that cooks into iron ingots, raw iron first.
- 🧪 **Potions and enchantments by any name.** “Speed”, “splash healing”, or “extended night vision” brew the right potion, and “Sharpness V” works on the anvil.

## 5.14.1

- 🔁 **A backend restart no longer fails questions.** Allay tries again a few times and tells the asker it’s restarting or busy.
- 🪵 **Chests know “logs” and “planks”.** “Take 2 logs” finds any kind of log, and planks and ingots work the same.
- 📦 **Smaller things.** A chest plan that moves nothing no longer passes for done, and item searches look 16 blocks around by default.

## 5.14.0

- 🔗 **Sub-agents report what they did.** An agent wakes with its helper’s summary and a record of what the helper really did, so it carries on with facts.
- ⏳ **No helper left behind.** An agent waits for its sub-agents before it finishes, and steers or cancels its own helpers.
- ❓ **Questions don’t get lost.** An agent’s question stays open until you answer, whatever happens in between.
- 🛑 **Cancel means stop.** `/allay cancel` stops the agent’s request at once, and its tools refuse to act after it.
- 🔁 **A backend restart doesn’t kill an agent.** It tries again a few times before it gives up.
- 🐛 **Smaller fixes.** Long wake messages and tool errors no longer get cut or refused, and two players’ agents never share an id.

## 5.13.1

- 🧪 **“My infestation potions” finds the splash ones.** Chest agents match drinkable, splash, and lingering potions alike.

## 5.13.0

- ✅ **A click answers back.** When you press a button an agent asked for, the chat confirms it went through.
- 👀 **Glass doesn’t hide a furnace.** Only a wall of opaque blocks hides a furnace, stand, or table from an agent.
- 🏗️ **Drafts are experimental and off.** They cost many tokens and often drew builds wrong, so they’re off by default.
- 💬 **Plainer tool lines** in every language, like “Running the numbers”.

## 5.12.1

- 🔗 **An agent hears when its sub-agent ends**, and goes on with the next step or tells you what failed.
- 🔥 **Out of reach isn’t busy.** When no furnace or stand is within reach, the agent names the nearest one and asks you to come closer.

## 5.12.0

- 🔑 **A forgotten panel password.** `/allay init` gives a link to set a new admin panel password, good for 30 minutes and shown only to whoever ran it. Needs Allay Server 5.10.

## 5.11.1

- 🔢 **A number for each item.** “Get me 6 lapis and 8 coal” works in one go, each item with its own count.

## 5.11.0

- 📥 **Take things out of chests.** “Get me 64 iron” or “top my torches up to a stack” fetches from the chests around.
- 🗃️ **Put your loot away.** Each item goes into a chest that already holds it or that a sign names for it, merging stacks first.
- 🎯 **Say what to move your way.** “All the iron”, “tools”, or “except the enchanted” work for moving and taking.
- ↩️ **Undo goes five steps back**, and sorting the inventory gets the same button.
- 🔥 **Smelting delivers by itself.** Full furnaces empty into the output, you get the experience on Paper, and “add 20 more ore” tops up a running smelt. Without coal the agent burns planks, sticks, or bamboo.
- 🧪 **Several potions at once.** Brewing takes several potions, in rounds when the stands can’t hold them, and fills your glass bottles at water or a cauldron.
- 📦 **Smaller things.** Copper chests and placed shulker boxes count as chests, and a sorter’s input chest takes things in. Say “always into my inventory” once, and the agent remembers.

## 5.10.2

- 📦 **Move from your inventory and every chest around.** “Put all my wood into this chest” works without clicking each chest, and undo puts your inventory back too.

## 5.10.1

- 🧪 **Your own potions get upgraded.** “Make my night vision potions longer” uses the potions you carry or keep nearby, not new ones.
- 🍶 **Three potions take one stand.** Brewing counts potions in all, three to a stand, instead of filling every stand in sight.

## 5.10.0

The new crafting stations, the anvil, and fuel need Allay Server 5.8.

- 🪨 **Stonecutter and smithing table.** Crafting cuts at a stonecutter when there’s one, and a smithing table turns your best diamond gear into netherite, enchantments kept.
- ⚒️ **Anvil work.** The crafting agent puts books and items onto an item in the cheapest order and renames it. It shows the cost first and works only after your yes.
- 🌍 **Pick your language.** `/allay language <code>` or the Language button sets the language Allay speaks to you, and `auto` hands the choice back. [Languages](https://github.com/allay-ai/minecraft/wiki/Languages)
- 🔥 **Fuel alone.** “Put the coal in the furnaces” spreads fuel the way you say, with nothing to cook.
- 👀 **A furnace you can click counts as in sight.** A blast furnace next to glass no longer gets skipped.
- ⏱️ **Marks glow 30 seconds by default**, not 120.

## 5.9.1

- 🪵 **Crafting uses the wood you carry.** A chest or anything else made of planks now comes from your jungle, birch, or other logs, mixing kinds when one runs short. Before, the agent asked for dark oak you didn’t have.
- 🧰 **Small recipes need no crafting table**, as in the game. Planks, sticks, and the crafting table itself now craft from your 2×2 grid.
- 📖 **Recipes name whole groups.** A chest asks for “any planks”, not three kinds that look like the only ones.

## 5.9.0

- ⚠️ **Before you update:** this needs Allay Server 5.7. An older backend answers that it has no panel.
- 🖥️ **`/allay init` sets up your backend’s web panel.** It gives you a one-time link where you create the first account and become the panel’s owner. The link goes only to you, never to the log.

## 5.8.0

- ⚠️ **Before you update:** layouts and pins in the main inventory need Allay Server 5.6.
- 🗂️ **Layouts for the inventory and chests.** Say how things should lie: “iron first”, “food in the last row”, “don’t touch the books”, or just “merge the stacks”. Nothing moves if a total would change. [Automation agents](https://github.com/allay-ai/minecraft/wiki/Automation-agents#chests)
- 📌 **Pins in the main inventory.** “Three bundles at the start of the inventory” now works, row by row like the hotbar.
- 🔎 **Allay checks the layout it made** against your real rows, hotbar, and offhand.

## 5.7.1

- 🧹 **A sorted hotbar holds what you asked for.** With pins, everything else goes into the main inventory instead of filling the gaps alphabetically. Without pins, weapons, tools, food, and torches stay on the hotbar.
- 🧱 **“64 blocks in slot 4” takes your fullest stack**, not a smaller one that came first.

## 5.7.0

- ⚠️ **Before you update:** this works with any Allay Server 5.x, but automation agents, pinned slots, and models by tier need 5.5.
- 🤖 **Automation agents.** “Sort my chests”, “smelt all my raw gold”, “brew three night vision potions”: an agent does the job in the background while you keep chatting, and talks to you with buttons. `/allay cancel` stops it. [Automation agents](https://github.com/allay-ai/minecraft/wiki/Automation-agents)
- 📦 **Chests.** Pick chests with a click or take every chest nearby. The agent reads their signs and frames, then sorts each one, groups everything by category, or moves what you name. **[Put back]** undoes it for a few minutes.
- 🔥 **Furnaces, brewing, and crafting.** Smelting spreads over every free furnace, blast furnace, and smoker so they finish together. Brewing follows the game’s recipes step by step, and crafting makes missing parts first at a real table.
- 🛡️ **Nobody gets robbed.** Agents touch only what you could open yourself, near you and in plain sight. When someone takes what an agent counted on, it stops and tells you why.
- 💸 **Spending limits and models by tier.** Give VIPs a bigger share of the monthly budget or a better model, set with permissions. [Paying for the model](https://github.com/allay-ai/minecraft/wiki/Paying-for-the-model#limits-per-player)
- 📦 **Smaller things.** Allay sorts your hotbar and offhand with pinned slots (“sword first, water second”). Found items light up in their chests with a way button. A double chest no longer counts twice. Admins can keep automation for some players with permissions.

## 5.6.0

- ⚠️ **Before you update:** drafts and the redstone debugger need Allay Server 5.4.
- 🏗️ **Drafts of any build.** Allay puts a build in front of you as glowing ghosts only you see, one layer at a time. Wrong blocks get a red box, and the next layer lights up once one is done.
- 🔌 **A redstone debugger.** Allay reads the machine you look at and names the faults the game’s rules make certain: a dot of dust, a burned-out torch, a jammed piston, a locked repeater. It works only where you may build.

## 5.5.0

- ⚠️ **Before you update:** marks need Allay Server 5.3.
- ✨ **Marks over blocks.** “Where’s my redstone?” lights up the chests that hold it, and “where do I put torches?” shows ghost torches on the dark spots. Only you see them, and they go away on their own.
- 🔒 **Only containers you could open.** Allay tells you about a container only outside a claim or with container trust in it, and an unopened structure chest stays hidden. [Integrations](https://github.com/allay-ai/minecraft/wiki/Integrations#griefprevention)

## 5.4.0

- ⚠️ **Before you update:** the way to players needs Allay Server 5.2.
- 📍 **The way to another player.** “Who’s around?” and “take me to Sergey” now work. Allay sees only what your locator bar shows: a name, a distance, and a direction.
- 🏃 **The trail follows them** as they run and ends when you reach them. When they hide from the bar, the trail goes dark too.
- 🔘 **Up to six buttons under an answer**, so “to whom?” can offer the way to each player around.

## 5.3.0

- ⚠️ **Before you update:** this works with any Allay Server 5.x, but the new parts need 5.1.
- 🧭 **Allay knows which dimension you’re in**, so a portal remembered in the Nether stays in the Nether.
- ✨ **Way trails last as long as you need** and come in twelve looks, from flames to hearts. A trail goes out once you arrive.
- 🔘 **Buttons under public answers work for everyone**, and a new button copies coordinates or text to your clipboard.
- 🧪 **Brewing from the game itself.** “How do I brew night vision?” now gets every step from a water bottle, in a window too.
- ⚒️ **The anvil plans with what you have.** Allay tries every order of your books and items and prices it exactly as the game does.
- 📦 **Smaller things.** Smelting recipes get a recipe button. `/allay memory <text>` keeps a note or a fact without asking the assistant.

## 5.2.0

- 📊 **Plan.** With Plan installed, each player’s page shows Allay’s block: chat mode, language, goals, notes, and reminders. The server overview shows who pays and how many players use chat mode. [Integrations](https://github.com/allay-ai/minecraft/wiki/Integrations#plan)
- 👻 **Vanish support.** A player hidden by a vanish plugin no longer shows through Allay to anyone but themself and operators. Their public questions go private.

## 5.1.0

- 🧩 **PlaceholderAPI in your texts.** Put a rank or any placeholder into Allay’s messages, like a LuckPerms prefix before a name. Players can’t use it to read other players’ data. [Integrations](https://github.com/allay-ai/minecraft/wiki/Integrations)
- 📊 **Allay’s own placeholders** for TAB, scoreboards, and other plugins: chat mode, thinking, goals, and language.

## 5.0.2

- ✦ **Your own line in chat mode gets the star too**, so your side of the talk matches Allay’s.

## 5.0.1

- ✦ **Every answer carries Allay’s name**, private ones too, so it stands out in a busy chat.

## 5.0.0

- ⚠️ **Before you update:** choose who pays for the model with `provider.mode`: `hosted` (the default, a subscription) or `byok` (your own key). Both need Allay Server 5.0. [Paying for the model](https://github.com/allay-ai/minecraft/wiki/Paying-for-the-model)
- 💳 **A subscription in Telegram Stars.** `/allay link` gets your server a license and a payment link: a week, a month, or a year.
- 🔑 **Your own key** from any OpenAI-compatible API, with its own model and web search model.
- 📊 **`/allay status` shows who pays**, the plan, the date it’s paid until, and how much of the limit is used.
- 🔔 **Operators hear about the subscription**: a payment, a limit at 80% and 100%, and three days before it ends.
- ☕ **Friendly notes when Allay can’t answer.** Players read that Allay is taking a break, and operators get what to fix.
- 📦 **Smaller things.** `/allay locale` shows which language a player reads and why. Keys and the license never reach the log. A new `allay.admin` permission covers the admin commands.

## 4.0.1

- 🔧 **The move from MCBuddy keeps only your own texts.** Texts an old MCBuddy release shipped now give way to Allay’s.

## 4.0.0

MCBuddy is now **Allay**, after the friendly mob that brings players what they need.

- ⚠️ **Before you update:** swap `mcbuddy-spigot-*.jar` for `allay-spigot-*.jar` (don’t keep both). `/buddy` is now `/allay` with no alias, and permissions move from `mcbuddy.*` to `allay.*`, so update your permission plugin. Needs Allay Server 4.0. [Coming from MCBuddy](https://github.com/allay-ai/minecraft/wiki/Coming-from-MCBuddy)
- 📦 **Your data moves by itself** into the new folder on the first start, and the shared thread of public questions carries on.
- ✏️ **Texts take the new name** where you didn’t change them. Lines you changed stay, with the name updated.
- 🪽 **Allay sounds like an allay:** a hum while it works, a chortle with the answer, a sigh on errors.
- 🌐 **The backend lives at allay.chat.** A config that still points at mcbuddy.ru switches by itself.

## 3.1.0

- ⚙️ **`/buddy` opens a settings window** with chat mode, your time zone, what MCBuddy remembers, starting over, and the recipe, enchanting, and villager windows. The assistant can point players there.

## 3.0.0

- ⚠️ **Before you update:** this needs MCBuddy Server 3.0. `/ask` only asks now: `cancel`, `new`, `memory`, `forget`, the windows, and `reload` moved to `/buddy`. New permissions: `mcbuddy.askall`, `mcbuddy.chat`, `mcbuddy.askall.nocooldown`.
- 🗨️ **Chat mode.** `/buddy chat` sends whatever a player writes to the assistant. Prefixes run commands, ask in public, or write to the ordinary chat.
- 📣 **`/askall`** shows the question and the answer to everyone, and friends can follow up on each other’s questions.
- 💡 **A tip under the second `/ask`** offers chat mode with one click.
- 📦 **Smaller things.** The assistant explains MCBuddy’s commands and can switch chat mode when asked. It also lists the server’s plugins.

## 2.4.0

- ⚠️ **Before you update:** texts moved from `config.yml` to `lang/`, so move your changed texts there. Tool switches follow the new tool names. Needs MCBuddy Server 2.4.
- 🌍 **Each player reads their own language**: English, Russian, Spanish, Portuguese, or German, picked by their country and their game’s language. [Languages](https://github.com/allay-ai/minecraft/wiki/Languages)
- 👀 **One look tells the assistant everything** under your crosshair: a block, a container, a mob, a villager’s trades.
- 🔍 **Find any item and count it**, in the inventory, the ender chest, nearby containers, and inside shulker boxes and bundles.
- 🔎 **Inspect one item in full**: damage, potion effects, trims, maps, and what a shulker box or bundle holds.
- 📦 **Smaller things.** Exact coordinates everywhere, one jar per release, and README in English with a Russian copy under the MIT license.

## 2.3.0

- 🔘 **Buttons, windows, goals, and books.** Buttons under answers, the recipe, enchanting, and villager windows, goals with a boss bar, long answers as books, and each player’s time zone.

## 2.2.0

- 📓 **A notebook of places** and tools that read containers, blocks, maps, mobs, dark spots, farms, gear wear, experience, and food.

## 2.1.0

- 🧭 **Places, the way, and memory.** Villager trades, a compass pointing the way, inventory sorting, reminders, operator-only tools, and `/ask new`, `/ask memory`, and `/ask forget`.

## 2.0.0

A rewrite for Spigot 26.3 and Java 25.

- ⚡ **Streamed answers with game tools.** Answers appear as they’re written, and the assistant looks into the game around you.
- ⏳ **A live status while it works**, plus `/ask cancel` and tab completion.

## 1.4.2

- 🔧 Build fixes and newer dependencies.

## 1.3.0

- 💬 **Clear error messages** for backend, network, and plugin problems, and timeouts you can set.

## 1.2.0

- 🔄 **`/ask reload` and `/askx reload`** reload the config, and sounds load reliably.

## 1.0.0

- 🎉 **`/ask` and `/askx`** with the MCBuddy backend.
