# Allay for Minecraft: notes for AI agents

The Minecraft plugin and the Fabric and NeoForge mods of Allay. `/ask` asks the AI helper a question, `/askall` asks in front of everyone, `/askx` turns a request into commands, and chat mode (`/allay chat`) sends whatever a player writes in chat to Allay. The plugin streams the answer from Allay Server (allay-ai/server) over protocol v2, runs the game tools the agent asks for, and shows a live Claude Code style status while it works. README.md is the shop window (what Allay gives, how to start, links), README.RU.md its Russian copy, MODRINTH.md the Modrinth page. The manual for players, server owners, and developers is the GitHub wiki (https://github.com/allay-ai/minecraft/wiki, English only, cloned from `allay-ai/minecraft.wiki.git`); read it first.

## Talking to the owner

- Reply in Russian, address the owner as «вы». Quotes «ёлочки», an em dash with spaces « — ».
- Code, comments, commit messages, and `config.yml` are in English. Player-facing texts live in `core/src/main/resources/lang/<code>.yml` (en, ru, es, pt, de); a new text goes into every one of them, and `LangTest` checks that each has every English key. README.md is English; README.RU.md follows Russian typography. Change both READMEs and MODRINTH.md together. A new command, permission, config key, or feature also goes into its wiki page (“Commands and permissions”, “Configuration”, and so on).

## Where the rules live

This file holds what every change needs: how the plugin fits together, the rules that keep players safe and the plugin working, and how to build, check, and release. The rest lives where it's used, so each fact has one home.

| Where | What it holds |
|---|---|
| The `plugin-structure` skill | Which module and package new code goes into, and what may import what |
| `.claude/rules/code.md` | What each file of `core` and `spigot` does, Allay's sounds, the way from MCBuddy |
| `.claude/rules/mods.md` | `modcore`, the Fabric and NeoForge mods, and the rules on top for them |
| `.claude/rules/tools.md` | Drafts, marks, buttons in answers, windows, the catalog, compact results |
| `.claude/rules/automation.md` | What automation agents may touch, chest plans, furnace experience |
| `.claude/rules/chat-history.md` | The server's chat, sent with nicks and without consent |
| `.claude/rules/expansion-api.md` | The expansion API: design, versions, security, releasing |
| `.claude/rules/screenshots.md` | The README's and the site's captures and how to take them again |
| `.claude/rules/stores.md` | Platforms, Modrinth, Hangar, and CurseForge |
| `/update-deps`, `/update-minecraft`, `drive-client` | Moving versions (from “Versions” below), and driving the game client for captures |
| The wiki (`minecraft.wiki`) | What people read: installation, commands and permissions, configuration, paying, expansions, architecture |
| allay-ai/server's wiki | The plugin protocol, billing, security and privacy on the backend |
| The Backlog (`backlog decision list`, `backlog doc list`) | The owner's decisions with their reasons, research, and audit reports |

Claude Code loads a rules file by itself when you open a file its `paths` name. Another agent, or a change that starts elsewhere, reads the file before working in that area.

## How it fits together

Six Gradle modules. `expansion` is the expansion API other plugins and mods build against (see “The expansion API” below). `core` holds everything that doesn't touch a game platform and never imports `org.bukkit` or `net.minecraft`: the whole flow of a question, the commands, chat mode, billing, memory, privacy, the agents' wakes, and the tools that need no world. `spigot` is the plugin for Spigot, Paper, and their forks, an adapter around `core`: it hands in a `Platform` and a `Game` and forwards Bukkit's events and commands. `modcore` is what both mods share, the game without a loader, and `fabric` and `neoforge` are the mods, thin adapters around it (see “Mods” below). The wiki's “Architecture” says what a new platform must bring.

Load the `plugin-structure` skill before you write, move, change, or review the plugin's code: it says which module and package new code goes into.

The contract with the backend is the Plugin protocol in allay-ai/server's wiki: https://github.com/allay-ai/server/wiki/Plugin-protocol and the pages it links (client tools, expansions and server tools, automation agents and memory, billing). Change both sides together.


## Rules that keep it working

- Spigot API only (`org.spigotmc:spigot-api`), so the jar runs on Spigot and Paper. Watch for types that differ between them: `GameRule` is an interface in Spigot and a class in Paper, so read rules through `Registry.GAME_RULE`. One exception: Paper leaves out Spigot's dialog API (BungeeCord's `net.md_5.bungee.api.dialog`), so windows (`Window` in core) go through `Windows`, which draws them with `spigot/src/paper/` (compiled against paper-api, loaded only on Paper) or with Spigot's API elsewhere. A dialog that doesn't pause the game: `NONE` after an action needs `pause(false)`.
- Bukkit calls happen on the server thread; network calls never do. Chat arrives off it: `ChatMode` only decides and cancels there, then hands the line to the server thread.
- A player's own words go into a template through `Minecraft.withText`, so an `&` they typed never becomes a color.
- PlaceholderAPI goes through `{papi:…}` in the template only, filled in `Lang.fill`'s single pass. Never run `%…%` replacement over a finished line: a player's question or the model's answer could then read other players' data through PlaceholderAPI. `%allay_…%` may be asked from TAB's thread, so it reads only thread-safe state.
- A vanished player never shows through Allay to anyone but themself and operators: anything that counts, names, sees, or completes players goes through `Vanish.visible` (on the server thread, where metadata lives). Their public question goes private (`Handler.ask`), since everyone would read their name. An operator tool may still target them by name.
- Containers reach the model, and glow, only when the asker could open them (`Claims.mayOpen`): outside a GriefPrevention claim or with container trust in it, and never an unopened structure chest, which Paper's anti-xray hides. Every tool that reads or marks a container asks it.
- Other players reach the model only through `Locator`, the game's locator bar rules (26.4.1's `ServerWaypointManager` and `WaypointTransmitter`): a name, a distance, and a direction, for players on the asker's bar. The owner allowed exactly that, since the player sees it anyway; never add their coordinates, inventories, or anything the bar doesn't show. Read the rules again from the jar when the game version moves.
- A tool that creates items or changes the world is an operator tool (`operator = true`). The registry offers it only to operators, `Service` refuses it for anyone else, and the tool checks `isOp()` once more. Keep all three checks; non-operators must not be able to get gear through the assistant.
- Kotlin, kotlinx, OkHttp, Okio, the MaxMind reader, and SnakeYAML are shaded and relocated under `chat.allay.libs`.
- Every request to the backend signs in (server 6.0): keep `Credentials` on the client as a network interceptor, so nothing goes to another host, redirects included. A new backend call goes through that client. A player's data is the backend's per server; the plugin never sends one player's id for another.
- Nothing about a player reaches the backend before they agree to the notice (`Consents` in core, the gate at the top of `Handler.ask`, the notice in `PrivacyCommands`); every way to ask goes through `Handler.ask`. The agreement carries the SHA-256 of the English notice as the jar ships it and the backend's policy revision (6.9): a change to either asks everyone again, with a notice that says what changed; raise `Consents.VERSION` too when the notice says something new. The notice and the age question are windows (`PrivacyCommands`), with one line in chat to open them again. A player from the EU, the EEA, or the US, or from an unknown country, first says their age in neutral bands (`AgeGate.asks`; the owner chose to spare everyone else); it must reach their country's age of consent (GDPR Art. 8, LOPDGDD Art. 7, COPPA; 16 when the country is unknown). The agreement goes with `age_confirmed`, and one without it asks such a player again; too young keeps only a sealed note in `ages.bin` for a year. With allay.chat (no `server.token`) neither `privacy.consent` nor `geoip.enabled` may skip any of it.
- Other players reach the model by name only when they agreed on this server (`consented.bin`); anyone else is “Player N” for the run (`OtherPlayers`, `ToolContext.nameOf` and `playerNamed`). A new tool that names another player goes through `nameOf`.
- Full privacy (`Settings.full_privacy`, `/allay privacy full`, the `/allay` window) goes with every question as `player.private` and, for a player who agreed, to `PUT /api/v2/users/{id}/privacy` at once (backend 6.5): the admin panel then knows them by pseudonym only. It hides nothing from the model; memories and the session work as before.
- A player's data on request: `/allay privacy`. An export is a 24-hour link from the backend (6.9), shown only to whoever asked, never in the log; the log never says who asked to be erased.
- No personal data in the plugin's folder (since 6.7). `PlayerData` (core) holds each player's time zone, settings, and goals in memory while they play: it loads them from the backend when a player on `consented.bin` joins (the sealed list of UUIDs that agreed here; nobody else is looked up until they use Allay), sends a change a few seconds later, on quit, and at shutdown, and sends each death as it happens, all off the server thread. Nothing reaches the backend for a player who didn't agree, and their changes leave with them. What can't be sent at shutdown goes into `pending.bin`, AES-256-GCM under a key derived from the license or `server.token`, and out on the next start. A new per-player setting goes into `PlayerState`, never into a file.
- Never log, print, or put into chat the BYOK key, the license, or `server.token`. Mask them with `Secrets.mask` (first 5 and last 4 characters at most) and pass error texts through `Credentials.scrub`. `/allay panel`'s links go only into a window of whoever clicked (`/allay link`, `init`, and `status` are its hidden synonyms since 7.0), and the pay page by code for a backend before 7.0 only to the chat of whoever asked; the console's own output is the exception, since the console asked. `license.key` stays out of `config.yml` and is owner-only; never overwrite one that holds something else.
- Billing errors read light and never blame the player (“Allay is taking a break on this server…”); operators get the fix under them. Never show dollars: the subscription's limit is a percentage.
- `core` never imports `org.bukkit` or `net.minecraft`. Where it needs the game, it asks through `Platform`, `Audience`, `Allay.Game`, `Host`, or `ItemData`. Anything that doesn't touch the world goes into `core`, so the mods get it for free; a new Bukkit-only piece needs a reason it can't live there.
- Every platform reports `loader` (`spigot`, `fabric`, `neoforge`) and `side` (`server`; `integrated` for a mod in singleplayer or LAN) through `Allay.Game`; the backend shows them and tells the model, and makes a license from a player's own game Solo (backend 6.12). A Solo license answers one player and refuses the rest with `SOLO_PLAYER_TAKEN`.
- **The server's chat** is the exception to “Player N”: the plugin sends it with nicks as they are and nobody's consent, and a line Allay sends for a player goes through the platform's own pipeline. The full rules are in `.claude/rules/chat-history.md`.
- Tools, buttons, windows, and automation have rules of their own in `.claude/rules/tools.md` and `automation.md`: buttons from the model are untrusted, windows only show pictures, agents never get operator tools, and nothing moves in a chest unless the whole plan checks out.
- An expansion's tool runs only in a run that offered it, operator tools only for operators: `.claude/rules/expansion-api.md`.

## Building and releasing

- `./gradlew build` runs every module's tests, both mods' game tests included, and builds `spigot/build/libs/allay-spigot-<version>.jar`, `fabric/build/libs/allay-fabric-<version>.jar`, and `neoforge/build/libs/allay-neoforge-<version>.jar`, all shaded; Java 25. Nothing in the repo holds the version: local builds are `dev`, CI builds on `master` and pull requests are `dev-<sha>`; FML wants a number, so the NeoForge jar says `0.0.0-dev` (`0.0.0-dev-<sha>`), and `OnNeoForge.version` drops the `0.0.0-` again.
- After a change that reaches what the project ships, add it to CHANGELOG.md in the same push: under the topmost “## X.Y.Z” section while that version isn't released (`gh release view vX.Y.Z` fails), or under a new section with the next version: patch for fixes, minor for features, major for breaking changes. A release then needs only the workflow, and the workflow runs only when the owner asks or the autopilot runs.
- CHANGELOG.md is for server owners and players: each point an emoji, a **bold headline**, and a sentence or two of what they get, what works better, or what no longer goes wrong, usually under 250 characters. Leave out setting, variable, and permission names, API paths and fields, error codes, collections, classes, file names, and internal numbers or math, except what someone must do when updating (“⚠️ **Before you update:** …”). Those details go to the wiki page that owns them in the same push, and the point links that page when a reader needs them (TASK-14, 2026-12-21).
- CHANGELOG.md sorts each version's points under “### New”, “### Improved”, “### Fixed”, and “### Updated”, in that order, leaving out an empty one (the owner settled it on 2026-12-10). New is what Allay couldn't do before, a move to a new game version too (“Runs on Paper 26.4”), Improved what it does better, Fixed what went wrong, and Updated the dependencies (“⬆️ Updated …”). Each point leads with an emoji, and outside Updated most go on with a **bold headline**. “What's new”, the message operators get after an update, counts the points of the first three, a closing point that gathers small things (“📦 …”) once, and never Updated. Sections before 6.37.0 have no subsections and stay as they are.
- In the same push, a version with New, Improved, or Fixed gets a “## X.Y.Z” section in each of `whats-new/en.md`, `ru.md`, `es.md`, `pt.md`, and `de.md`, the languages of `lang/`: one to three points for players and server owners, the most important first, each a sentence or two that fits a chat line or two. Write what a player or server owner gets, in their words: what they can do now, what works better, what no longer goes wrong. Leave out the technical side (permissions, config keys, commands to turn it off, internals): that goes to CHANGELOG.md and the wiki, and a point that has nothing else to say stays out. They are “What's new”'s points, so plain text without Markdown, in each language's typography, and addressing the reader as that language's `lang/*.yml` does. A version with only Updated gets no section and no message. Core's `whatsNew` task packs both into `whats-new.json` in every jar (`WhatsNew` reads it) and fails the build on a slip: a version since 6.37.0 without the subsections, an unknown, empty, repeated, or misplaced one, a release with no section of its own, a version with New, Improved, or Fixed missing from `whats-new/en.md`, Markdown or more than three points in `whats-new/`. A missing translation shows the English points.
- Releases are made by hand when the owner asks, or by the autopilot (below). Add a “## X.Y.Z” section to CHANGELOG.md, push, then run `gh workflow run release.yml -R allay-ai/minecraft -f version=X.Y.Z` (its `changelog` field overrides the section; one of the two must be there; `-f modrinth=true -f hangar=true -f curseforge=true` also publish there). It builds with `-PreleaseVersion`, tags `vX.Y.Z`, and attaches `allay-spigot-X.Y.Z.jar`, `allay-fabric-X.Y.Z.jar`, and `allay-neoforge-X.Y.Z.jar` to a GitHub release, each also without its version. Watch it with `gh run watch`. Never delete or re-tag a published release.

## Checking a change

1. `./gradlew build`: the tests and the jar.
2. A real Paper with the jar, started and stopped by the script, which fails on any error about the plugin:
   ```sh
   python3 -I .claude/scripts/paper_smoke.py --game 26.4.1 --plugin spigot/build/libs/allay-spigot-dev.jar --modrinth placeholderapi --modrinth plan --command "papi list" --expect "registered internal expansion: allay" --expect "Registered extension: Allay" --ignore 'Plan\] Failed to enable geolocation'
   ```
   Pass `--game` the version the project targets, and `--build` to pin a Paper build. The script downloads Paper and Modrinth plugins into `~/.cache/paper-smoke` and keeps the server folder when something fails.
3. The mods: `./gradlew build` runs the game tests on a real server with real survival players, the same tests on both (`modcore/src/gametest`; `./gradlew :fabric:runGameTest` or `:neoforge:runGameTestServer` alone). Then the built jar on a clean Fabric server, failing on any error about the mod:
   ```sh
   python3 -I .claude/scripts/fabric_smoke.py --game 26.4.1 --mod fabric/build/libs/allay-fabric-dev.jar --modrinth fabric-api --modrinth placeholder-api --modrinth luckperms --expect "Allay dev is on" --command "allay locale"
   ```
   It downloads the server and Modrinth mods into `~/.cache/fabric-smoke`; `fabric_smoke.py` is shared by the family like `paper_smoke.py`. With `--modrinth plan` the log must show `Registered extension: Allay`, but the script then fails on Plan's own “Failed to enable geolocation”, which it has no way to ignore. A singleplayer world: `./gradlew :fabric:runClientGameTest` opens a game window, creates a world, and checks Allay runs there as `integrated`. What only a player can judge goes to the owner, who runs `./gradlew :fabric:runClient`.
   The NeoForge mod the same way, on a clean NeoForge server installed into `~/.cache/neoforge-smoke` (`neoforge_smoke.py` is this repo's, made like `fabric_smoke.py`):
   ```sh
   python3 -I .claude/scripts/neoforge_smoke.py --game 26.4.1 --mod neoforge/build/libs/allay-neoforge-dev.jar --modrinth luckperms --modrinth placeholder-api-neoforge --expect "Allay dev is on" --command "allay locale"
   ```
   With `--modrinth flan` add `--ignore "Couldn't parse data file 'flan:"`: Flan ships data for mods that aren't there. A singleplayer world: `./gradlew :neoforge:runClientGameTest` opens a game window, creates a world without cheats, checks Allay runs there as `integrated` with the owner allowed to link, and closes; the run fails unless `run/clientgametest/allay-check.txt` says `ok`. By hand: `./gradlew :neoforge:runClient`.
4. A question needs a backend and a player. After a release reaches Moonlands, the log shows `Allay X.Y.Z is on`, `papi list` lists `allay`, and the owner asks `/ask` once. Plan's server values show up right away; a player's block fills on their next join or leave. Allay builds against the Spigot API, so it runs on Spigot too; the check uses Paper, which Moonlands runs.

## Expansions in checks

A smoke run with an expansion's jar beside Allay's (`--plugin` on Paper, `--mod` on Fabric and NeoForge) must log `Expansion <Name> <version> is on: …`, with its tools, items, and prompt counted. To try an unreleased API in an expansion, `./gradlew :expansion:publishToMavenLocal` and add `mavenLocal()` to its repositories for that build only.

## Autopilot

`.github/workflows/autopilot.yml` runs Claude every Monday at 03:00 UTC: `/update-deps`, then `/update-minecraft`, a fix for whatever they break, a push to `master`, and the “Release” workflow when what the project ships changed. The release's `deploy` job then starts Moonlands' `ship-plugin.yml` with the `FAMILY_ACTIONS_TOKEN` secret, and Claude puts the new version on the server there. The run itself needs the `CLAUDE_CODE_OAUTH_TOKEN` secret. “Autopilot” in `~/c/personal/minecraft/CLAUDE.md` explains the family's runs.

## Versions

Where the versions live, for `/update-deps` and `/update-minecraft` (both in `.claude/skills/`, the same files in every project of the family):

- The game: `org.spigotmc:spigot-api` (twice) and `gameVersions` (Modrinth) and `platformVersions` (Hangar) in `spigot/build.gradle.kts`, `api-version` in `spigot/src/main/resources/plugin.yml`, `minecraft` in `fabric/build.gradle.kts` and `neoforge/build.gradle.kts` (`fabric.mod.json` and `neoforge.mods.toml` take it from there, `tools/modrinth.py` too), and `neoFormVersion` in `modcore/build.gradle.kts` (NeoForm's `26.4.1-N`, the newest for the game). `ToolsTest` and `ProtocolTest` spell out version strings. What Allay knows about the game (`Mechanics`, `Items`, `Facts`, the tools' tables) comes from the game: read the new jar when the version moves.
- paper-api: `"paperCompileOnly"("io.papermc.paper:paper-api:…")` in `spigot/build.gradle.kts`, for the `paper` source set only (windows on Paper), from `repo.papermc.io` (root `build.gradle.kts`); keep it on the game version.
- GriefPrevention: `compileOnly("com.github.GriefPrevention:GriefPrevention:…")` in `spigot/build.gradle.kts`, from JitPack (root `build.gradle.kts`); Moonlands pins its version in `minecraft/extras/plugins.txt`.
- PlaceholderAPI: `compileOnly("me.clip:placeholderapi:…")` in `spigot/build.gradle.kts`, from `repo.extendedclip.com` (root `build.gradle.kts`).
- Plan: `compileOnly("com.djrapitops:plan-api:…")` in `core/build.gradle.kts`, from `repo.playeranalytics.net`. The API can run ahead of the Plan servers use: `PlanExtension.REQUIRED` lists the capabilities Allay relies on; graphs and statistics need Plan 5.9.
- modcore, in `modcore/build.gradle.kts`: `neoFormVersion`; Mixin's annotations (`net.fabricmc:sponge-mixin`, from Fabric's Maven) and `io.github.llamalad7:mixinextras-common`, compile only, since both loaders bring them; the optional mods, `compileOnly`: `eu.pb4:placeholder-api` (Text Placeholder API, its version carries the game's), `eu.pb4:common-protection-api` (both from `maven.nucleoid.xyz`), `maven.modrinth:flan` and `maven.modrinth:open-parties-and-claims` (Modrinth's Maven, their versions carry the game's).
- Fabric, in `fabric/build.gradle.kts`: `minecraft`, `loader` (Fabric Loader), and `fabricApi` at the top; Loom (`net.fabricmc.fabric-loom`) in the root `build.gradle.kts`. Its own optional mods are `compileOnly`: `me.lucko:fabric-permissions-api` and `com.djrapitops:plan-api` like spigot's. The game tests also run with Text Placeholder API and Common Protection API (`gametestImplementation`). There's no Fabric Language Kotlin: Kotlin is shaded into the jar.
- NeoForge, in `neoforge/build.gradle.kts`: `minecraft` and `neoforgeVersion` (NeoForge `26.4.1.N`) at the top; ModDevGradle (`net.neoforged.moddev`) in the root `build.gradle.kts`, also for modcore. The game tests run with `maven.modrinth:placeholder-api-neoforge` (`gametestRuntimeOnly`). No Kotlin for Forge: Kotlin is shaded into the jar.
- Java: `jvmToolchain` in every module; CI's `setup-java`.
- The wiki names the game and Java versions too (“Installation”, “Building from source”, “Development”): clone `https://github.com/allay-ai/minecraft.wiki.git` and change them with the rest.
- Gradle in `gradle/wrapper/gradle-wrapper.properties`; Kotlin and the Gradle plugins in the root `build.gradle.kts`; libraries (kotlinx, OkHttp, the MaxMind reader, SnakeYAML) in each module's `dependencies`, relocated by `shadowJar`.

## Installing on Moonlands

The owner's server, Moonlands, runs this plugin. When the owner asks to put a change “on the server”, release it here (the “Release” workflow above), then follow “Shipping a plugin or backend update” in `~/c/personal/minecraft/CLAUDE.md` (MairwunNx/minecraft). That repo's rules about restarts and the live world apply.

## Commits

Short one-line imperative English messages, one logical change per commit: “Show tool results as ⎿ lines”.
