---
name: plugin-structure
description: Where code goes in Allay for Minecraft – the six Gradle modules (expansion, core, spigot, modcore, fabric, neoforge), the packages inside them, and what may import what. Load it before you write, move, change, or review Kotlin or Java in minecraft/, and before you add a file, a tool, a menu, an event, or an integration.
---

# Allay for Minecraft: where code goes

The plugin and both mods are one program with thin edges. Everything that can run without the game lives in `core`, and each platform adapts the game to it. The wiki’s [Architecture](https://github.com/allay-ai/minecraft/wiki/Architecture) explains the design for people, and the file tables in `.claude/rules/code.md` and `.claude/rules/mods.md` say what each file holds. This skill gives the rules for placing new code.

## Modules and what they may import

| Module | Holds | Imports |
|---|---|---|
| `expansion` | The public API for other plugins and mods: plain Java, its own version | nothing but the JDK |
| `core` | Everything that doesn’t touch a game: the question’s flow, commands, chat mode, billing, privacy, agents, planners, texts, the tools that need no world | `expansion` and libraries, never `org.bukkit` or `net.minecraft` |
| `spigot` | The plugin: Bukkit’s events, commands, tools, menus, automation, integrations | `core`, Spigot API, Paper only in `src/paper` |
| `modcore` | What both mods share: the game without a loader, mixins, game tests | `core`, the game through NeoForm, never Fabric or NeoForge |
| `fabric`, `neoforge` | The entry, the `Loader`, the client part, loader-only integrations | `modcore` and their loader |

An import never goes up this table, and `modcore` never names a loader. A loader-only difference becomes a member of `Loader` (as `placeholderApi`), never an `if` in `modcore`.

## Placing new code

1. **Does it need the game’s types?** If not, it goes into `core` with a unit test there, even when only one platform calls it today. Texts, JSON, maths, decisions, parsing, and snapshots of a job’s state are `core`’s.
2. **It needs the game:** write it in `spigot` and in `modcore`, in files with the same name and path (“one file per Bukkit file”), so both keep the same tool names, arguments, results, and texts. Then lift what the two copies share without the game into `core`, and call it from both.
3. **A chest window:** `core` lays it out as a `Chest` (as `PanelLayout` and `SettingsLayout` do), and each platform draws it with its `ChestMenu`. A window that shows real item stacks (recipes, enchanting, villagers) stays per platform.
4. **A new event:** through `Hooks` in `modcore`, fed by both loaders or a mixin there. On Bukkit, `Events` hands it to `core`.
5. **An optional plugin or mod** (claims, vanish, placeholders, Plan, bStats): its own file in the platform’s `integrations` package, asked only when that plugin or mod is loaded, with the shared part in `core` (as `PlanExtension`).

## Packages in core

- `chat.allay.core` – the seam to a platform (`Platform`, `Allay`, `Commands`), the question’s flow (`Handler`, the status, buttons), chat mode, memory, languages, config, permissions, usage.
- `core.backend` – the backend client: `Service` for the chat stream, `UserApi` for players’ and the server’s data, the protocol, retries, errors.
- `core.billing` – the license (one type per file: `License`, `Credentials`, `Identity`, `Secrets`, `LicenseApi`), quotas, the subscription’s watch and notices, `/allay panel`.
- `core.privacy` – consent (`ConsentPrompt`, `Consents`, `Ages`) and `/allay privacy`.
- `core.menus` – chest windows as data (`Chest`) and their layouts; each platform draws them with its `ChestMenu`.
- `core.tools` – what tools share: `ClientTool`, `ToolRegistry`, items as the model reads them, formulas (`Mechanics`), goals, books, deaths.
- `core.tasks` – automation agents as data, their store and snapshots, reservations and the `Pool`, outputs.
- `core.building` – builds from the catalog: blueprints, placement, previews, estimates, reports, the builder’s progress and pace.

In `spigot` and `modcore` the root holds the platform’s glue (entry, platform, game, events, windows, clicks), and `tools`, `automation`, `menus`, and `integrations` hold the rest.

A file holds one concern. Split a file that has grown a second one (as `Billing.kt` was split), but keep one `object` whole when its members share state or callers (`Mechanics`, `Allay`).

## Before you finish

- `./gradlew build` and the smoke checks from CLAUDE.md’s “Checking a change”.
- `rg "^import (org\.bukkit|net\.minecraft)" core expansion` finds nothing, and `rg "net\.fabricmc|net\.neoforged" modcore/src/main` finds nothing.
- A moved or new file gets its row in the file table of `.claude/rules/code.md` or, for the mods, `.claude/rules/mods.md`. The wiki’s Architecture changes only when the design does.
