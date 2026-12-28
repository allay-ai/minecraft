# Allay

![Allay: an AI helper in your Minecraft chat](https://raw.githubusercontent.com/allay-ai/.github/master/media/preview-minecraft.png)

<p align="center">
  <a href="https://www.curseforge.com/projects/1766142"><img alt="CurseForge for Paper" src="https://img.shields.io/curseforge/dt/1766142?logo=curseforge&label=CurseForge%20for%20Paper&color=F16436"></a>
  <a href="https://www.curseforge.com/projects/1766195"><img alt="CurseForge for Fabric &amp; NeoForge" src="https://img.shields.io/curseforge/dt/1766195?logo=curseforge&label=CurseForge%20for%20Fabric%20%26%20NeoForge&color=F16436"></a>
  <a href="https://github.com/allay-ai/minecraft/releases/latest"><img alt="Release" src="https://img.shields.io/github/v/release/allay-ai/minecraft?label=release"></a>
  <a href="https://github.com/allay-ai/minecraft/actions/workflows/build.yml"><img alt="Build" src="https://img.shields.io/github/actions/workflow/status/allay-ai/minecraft/build.yml?branch=master&label=build"></a>
  <a href="LICENSE"><img alt="License" src="https://img.shields.io/github/license/allay-ai/minecraft"></a>
</p>

**Allay** puts an AI helper into your server’s chat, named after the friendly mob that brings players what they need. A player types `/ask`, or just writes in chat mode, and gets an answer grounded in their real game: their inventory, what they’re looking at, the chests around them, this server’s recipes and rules.

[Русская версия](https://github.com/allay-ai/minecraft/blob/master/README.RU.md)

## In the game

<details>
<summary><h3>Short clips</h3></summary>

<p align="center"><img src="https://raw.githubusercontent.com/allay-ai/minecraft/master/media/screenshots/en/status.gif" width="760" alt="Allay answering: the status above the hotbar, the tools it uses, then the answer with buttons"></p>

<p align="center"><img src="https://raw.githubusercontent.com/allay-ai/minecraft/master/media/screenshots/en/say.gif" width="760" alt="A player asks Allay to ask the others for diamonds politely, clicks Send under the answer, and the line goes out in chat as theirs">
  <br><sub>Allay writes to the others for you, and nothing goes out until you press Send</sub></p>

<p align="center"><img src="https://raw.githubusercontent.com/allay-ai/minecraft/master/media/screenshots/en/chat.gif" width="760" alt="Notch writes in Spanish, the player asks what he wrote and to answer, Allay reads the chat, translates the line, and offers a reply in Spanish with a Reply button, which sends it">
  <br><sub>Ask what someone wrote, and Allay translates it and drafts your reply in their language</sub></p>

<p align="center"><img src="https://raw.githubusercontent.com/allay-ai/minecraft/master/media/screenshots/en/recipe.gif" width="760" alt="A player asks how to craft a beacon, clicks Recipe in the answer, and the recipe window opens">
  <br><sub>Ask for a recipe, press Recipe, and the server’s own recipe opens</sub></p>

<p align="center"><img src="https://raw.githubusercontent.com/allay-ai/minecraft/master/media/screenshots/en/trail.gif" width="760" alt="A player asks the way to the village. A trail of cherry petals appears across the river, and the bar on top counts the blocks down as they walk">
  <br><sub>Ask for the way, and a trail leads there with an arrow on top</sub></p>

<p align="center"><img src="https://raw.githubusercontent.com/allay-ai/minecraft/master/media/screenshots/en/chests.gif" width="760" alt="A player asks where their diamonds are, and three chests by the river glow with labels Diamond ×12, ×14, and ×8">
  <br><sub>Ask where something lies, and its chests glow, even through the ground</sub></p>

<p align="center"><a href="https://allay.chat/gallery/"><img src="https://raw.githubusercontent.com/allay-ai/minecraft/master/media/buttons/gallery-en.png" height="40" alt="All videos on allay.chat"></a></p>

</details>

<details>
<summary><h3>Screenshots</h3></summary>

<p align="center">
  <img src="https://raw.githubusercontent.com/allay-ai/minecraft/master/media/screenshots/en/answer.webp" width="49%" alt="Allay’s answer with Recipe, Way, Copy, Remember, and Yes buttons in the text">
  <img src="https://raw.githubusercontent.com/allay-ai/minecraft/master/media/screenshots/en/say.webp" width="49%" alt="A polite message with a Send button, and the line it sent">
  <br><sub>Buttons sit right in the answer · The message Allay wrote, sent by its button</sub>
</p>

<p align="center">
  <img src="https://raw.githubusercontent.com/allay-ai/minecraft/master/media/screenshots/en/memory.webp" width="49%" alt="The memory window with tags to filter by, two pinned memories with a star, and places marked by kind">
  <img src="https://raw.githubusercontent.com/allay-ai/minecraft/master/media/screenshots/en/memory-one.webp" width="49%" alt="One memory: the iron farm with its tags, place, distance, and buttons to show the way, pin, edit, or forget it">
  <br><sub>What Allay remembers, in the game’s own window · A memory with its tags and the way there, to pin, edit, or forget</sub>
</p>

<p align="center">
  <img src="https://raw.githubusercontent.com/allay-ai/minecraft/master/media/screenshots/en/trail.webp" width="49%" alt="A trail of cherry petals runs across a river to a savanna village, and the bar at the top reads Village, 100 blocks">
  <img src="https://raw.githubusercontent.com/allay-ai/minecraft/master/media/screenshots/en/chests.webp" width="49%" alt="Three chests by a river glow yellow with labels Diamond ×12, ×14, and ×8">
  <br><sub>The trail to the village · Chests that hold diamonds, lit up</sub>
</p>

<p align="center">
  <img src="https://raw.githubusercontent.com/allay-ai/minecraft/master/media/screenshots/en/recipe.webp" width="49%" alt="The recipe window for a beacon: glass, a Nether Star, and obsidian on a crafting table">
  <img src="https://raw.githubusercontent.com/allay-ai/minecraft/master/media/screenshots/en/consent.webp" width="49%" alt="The data notice window">
  <br><sub>The recipe window · Every player reads what Allay sends and keeps before the first question</sub>
</p>

</details>

## What you get

- **Answers from the real game.** “Which sword is better?” or “where did I put my redstone?”: Allay looks into the inventory, the block under the crosshair, and the chests around instead of guessing.
- **It knows this server’s things.** Mods’ items, data packs’ recipes and brews, and plugins’ own items count: Allay finds them by name in any language or by id, and never says a thing doesn’t exist before it looked. It knows the commands you may run here too, and whose each is, so `/askx` writes a plugin’s command the way the plugin wants it.
- **Chat mode.** `/allay chat` sends whatever a player writes to Allay, and `/askall` asks in front of everyone.
- **It reads the chat with you.** “What did he just write?”, “translate that”, “who swore the most today?”, “is his offer a scam?”: Allay reads the server’s chat of the last 72 hours, as you saw it. “Tell him I have no diamonds” gets a reply in his language with a **Reply** button, privately when he wrote to you privately.
- **It shows and marks.** A particle trail to a death point, a village, or a friend on the locator bar. Glowing marks on the chests that hold what you look for.
- **Automation agents do the chores.** They sort chests, smelt evenly, brew potions in rounds, and craft at a real table while you keep playing.
- **Builds from your blocks.** “Find me a modern villa” brings builds by their authors from Allay’s catalog. You see one as a preview only you see, turn it, swap its materials, and Allay builds it block by block from your chests, waiting for what’s short. Off until the server owner turns it on.
- **A tidy inventory.** “Sword first, food in the last row”, and **[Put back]** undoes it.
- **Buttons and windows.** Buttons sit right in the answer: the way somewhere, a recipe, brewing steps, the cheapest anvil order, enchantments, villager trades, or a message Allay wrote for you to send. Memory and privacy open as the game’s own windows.
- **Every player reads their own language.** English, Russian, Spanish, Portuguese, and German, picked by country or chosen with `/allay language`.
- **Who sees what.** Allay sees only the asker’s things, never gives items to regular players, and respects claims and vanish.
- **A plugin and a mod.** The same Allay runs as a plugin on Spigot and Paper, and as a mod on Fabric and NeoForge: on a dedicated server, or in your own singleplayer world, where it helps just you.
- **Privacy.** Your server signs in to the backend, which keeps each server’s players apart. `/allay privacy` tells a player what’s kept and erases it on request, and full privacy hides their name from the backend’s admin panel.
- **A control panel for your server.** On allay.chat, `/allay panel` shows your server’s plan and limit in a chest and opens its control panel in the browser: spending, players and bans, your servers, and the license, where you buy, switch, top up, and restore a plan. No account or password: the link from the game signs you in.

## Privacy and the law

Allay is **EU (GDPR) and US privacy law friendly**. Here is what it does with players’ data on the hosted backend, [allay.chat](https://allay.chat/privacy/), under the GDPR, Spain’s LOPDGDD, COPPA, and the CCPA/CPRA:

- **Stored in the EU**, on servers in Helsinki, Finland. Encrypted nightly backups sit with Cloudflare R2 for up to 12 months.
- **Sealed with AES-256-GCM:** conversations, memories and places, deaths, settings and goals, and records of questions. Not sealed: the players directory (name, UUID, operator status), the numbers of each question, and the record of each agreement.
- **Kept for:** a conversation 30 days. Memories, places, deaths, and settings a year after the player’s last question. Records of questions 30 days. The numbers and the players directory 2 years.
- **Every question goes through OpenRouter in the USA** to the AI provider that writes the answer.
- **Age and agreement first.** Before the first question a window asks a player from the EU or the US their age, which must reach their country’s age of consent (13 to 16 in the EU, 14 in Spain, 13 in the US), and every player agrees to a short notice, again whenever it changes. Below that age, Allay answers nothing and sends nothing. With allay.chat no setting in `config.yml` switches this off.
- **Players control their data.** `/allay privacy` shows what’s kept, gives a 24-hour download link, and erases it. `/allay privacy withdraw` takes the agreement back and erases what it covered.
- **Other players stay unnamed.** A player who didn’t agree reaches the AI only as “Player 1”, “Player 2”. The chat history is the exception: the chat shows everyone’s name to everyone anyway.
- **The chat, 72 hours, sealed.** While the owner keeps chat history on, the backend keeps the server’s chat for 72 hours: public lines for everyone, local lines for those who saw them, private messages for their two players only. `/allay chathistory reset` erases it.
- **Your server keeps almost nothing:** a player’s data stays in memory while they play, and Allay’s folder holds only sealed lists of who agreed and who was too young.

## Get started

1. Install Allay on Java 25:
   - **Spigot or Paper 26.4.1:** [`allay-spigot.jar`](https://github.com/allay-ai/minecraft/releases/latest/download/allay-spigot.jar) into `plugins/`, then restart the server.
   - **Fabric 26.4.1:** [`allay-fabric.jar`](https://github.com/allay-ai/minecraft/releases/latest/download/allay-fabric.jar) and [Fabric API](https://modrinth.com/mod/fabric-api) into `mods/` of a server or of your own game. Kotlin is inside, so nothing else is needed.
   - **NeoForge 26.4.1:** [`allay-neoforge.jar`](https://github.com/allay-ai/minecraft/releases/latest/download/allay-neoforge.jar) into `mods/` of a server or of your own game. Kotlin is inside, so nothing else is needed.

   The plugin is on [Hangar](https://hangar.papermc.io/MairwunNx/AllayAI) too, and the plugin and both mods on Modrinth once its review there ends.
2. As an operator, run `/allay panel` for a subscription, or put your own OpenRouter key into `provider.byok` and run `/allay reload`. In singleplayer the world’s owner can do it, cheats or not.
3. Type `/ask how do I craft a beacon?`. [Installation](https://github.com/allay-ai/minecraft/wiki/Installation) goes further: Docker, your own backend, and limits.

## Documentation

The [wiki](https://github.com/allay-ai/minecraft/wiki) holds the manual.

**For players and server owners:** [Installation](https://github.com/allay-ai/minecraft/wiki/Installation) · [Paying for the model](https://github.com/allay-ai/minecraft/wiki/Paying-for-the-model) · [First steps](https://github.com/allay-ai/minecraft/wiki/First-steps) · [Asking Allay](https://github.com/allay-ai/minecraft/wiki/Asking-Allay) · [What Allay can do](https://github.com/allay-ai/minecraft/wiki/What-Allay-can-do) · [Automation agents](https://github.com/allay-ai/minecraft/wiki/Automation-agents) · [Builds](https://github.com/allay-ai/minecraft/wiki/Builds) · [Commands and permissions](https://github.com/allay-ai/minecraft/wiki/Commands-and-permissions) · [Configuration](https://github.com/allay-ai/minecraft/wiki/Configuration) · [Languages](https://github.com/allay-ai/minecraft/wiki/Languages) · [Integrations](https://github.com/allay-ai/minecraft/wiki/Integrations) · [Coming from MCBuddy](https://github.com/allay-ai/minecraft/wiki/Coming-from-MCBuddy) · [FAQ](https://github.com/allay-ai/minecraft/wiki/FAQ)

**For developers:** [Building from source](https://github.com/allay-ai/minecraft/wiki/Building-from-source) · [Architecture](https://github.com/allay-ai/minecraft/wiki/Architecture) · [Releasing](https://github.com/allay-ai/minecraft/wiki/Releasing) · [Development](https://github.com/allay-ai/minecraft/wiki/Development) · [Expansions](https://github.com/allay-ai/minecraft/wiki/Expansions)

**Extend Allay from your plugin or mod.** With `chat.allay:allay-expansion` from Maven Central, one class gives Allay tools that call your code, your items and recipes, and a few lines of advice for the model, on Paper, Spigot, Fabric, and NeoForge alike. [Expansions](https://github.com/allay-ai/minecraft/wiki/Expansions) shows how, with an example for each platform.

## Try it live

Allay runs on Moonlands, my hard survival server. Join at `minecraft.mairwunnx.com` and ask it something.

## Related projects

- **[Moonlands](https://minecraft.mairwunnx.com)** – the hard-survival server where all of these run.
- **[WorldAPI](https://github.com/MairwunNx/minecraft-worldapi)** – REST and WebSocket API to the world, players, and stats of a Paper, Fabric, or NeoForge server.
- **[Minecraft MCP](https://github.com/MairwunNx/minecraft-mcp)** – lets an AI client read and run a server through WorldAPI.
- **[Allay Server](https://github.com/allay-ai/server)** – the backend behind Allay.
- **[Mo’Joins](https://github.com/MairwunNx/mojoins)** – join and quit messages in each player’s language.
- **[Mo’Afks](https://github.com/MairwunNx/moafks)** – a safe AFK mode that doesn’t block the night.
- **[Mo’Bosses](https://github.com/MairwunNx/mobosses)** – monsters that spawn as bosses with classes, abilities, and loot.
- **[minecraft-exporter](https://github.com/MairwunNx/minecraft-exporter)** – Prometheus metrics from WorldAPI.
- **[minecraft-grafana](https://github.com/MairwunNx/minecraft-grafana)** – the Grafana dashboard for WorldAPI.

[IP Geolocation by DB-IP](https://db-ip.com), licensed under CC BY 4.0.

## Content disclosures

- **AI-generated code.** AI agents wrote much of the code.
- **Generative AI.** Allay is an AI helper: `/ask` sends the question to a language model, which answers from the asker’s inventory and surroundings.
- **Data, with consent.** Before a first question, each player reads what Allay sends and agrees: the question with their game context, how long the game tools ran, and the server’s id and license.
- **Paid features.** Answers through allay.chat need a subscription. Your own OpenRouter key or a self-hosted Allay Server work without one.
- No ads, no one else’s work, and no flashing lights.

> Made by Pavel Erokhin (Павел Ерохин), aka mairwunnx.
