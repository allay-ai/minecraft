---
paths:
  - "modcore/**"
  - "fabric/**"
  - "neoforge/**"
---

# Mods

Two mods for 26.4.1, on Fabric and NeoForge, built without remapping (the game ships unobfuscated). Each builds the core's `Allay` for each server the game starts, a dedicated one or the one under a singleplayer world, and drops it when that server stops; a singleplayer game may start many. Kotlin and the libraries are shaded and relocated under `chat.allay.libs`, as in the plugin, so a player needs only Fabric API on Fabric and nothing on NeoForge.

## modcore

What both mods share: the game without a loader, compiled against NeoForm's Minecraft through ModDevGradle (`neoFormVersion`, no NeoForge). `fabric` and `neoforge` take its classes and resources into their jars and their dev runs; neither copies its code. It never imports a loader's API: what differs goes through `Loader`.

| Path | What it does |
|---|---|
| `modcore/…/Mod.kt`, `Loader.kt` | `Mod` starts and stops Allay with each server, registers `/ask`, `/askall`, `/askx`, `/allay` with Brigadier (the words after them go to the core's `Commands`), and takes joins, quits, chat mode, and ticks from the loader's entry. `Loader` is what a loader hands in: its id (the backend's `loader`), its name for `get_server`, Allay's version, `config/`, the mod list, Text Placeholder API's mod id, its own ingredients, its permissions API, and loader-only integrations |
| `ModPlatform.kt`, `Asker.kt` | `ModSender` and `ModPlayer` (follows the player by UUID: a respawn makes a new `ServerPlayer`), `ModScheduler` (work at the end of a server tick; `main` on the next tick, as Bukkit's `runTask`), `Folders`, `ModEffects` (sounds and particles by Bukkit's names or the game's ids) |
| `ModGame.kt` | `Allay.Game` in the mods: the tools, the stores, what `/allay cancel` hides; `loader` from `Loader`, `side` `server` or `integrated` |
| `Hooks.kt`, `mixin/` | The game's events as listener lists, cleared when a server stops. The loader's events where they exist (each `AllayMod` hands them in), narrow mixins where they don't, on both loaders: a dying player's drops, picking up, an advancement's criterion, a change of the game's language, a furnace's smelt, a stand's brew. Placing a block and a death come from Fabric's own mixins (`fabric/…/mixin/`) and from NeoForge's events, which a claims or revive mod may cancel after a mixin would have fired. Accessor mixins read what the game keeps private (display entities, recipes' results, furnace and stand state) |
| `Texts.kt`, `Windows.kt`, `Sounds.kt` | `§` text as the game's components and back, `Window` as the game's dialog, a sound only one player hears |
| `Perms.kt`, `integrations/Vanish.kt`, `Claims.kt`, `Placeholders.kt` | Permissions through the loader's API, else `plugin.yml`'s defaults (`Permissions.byDefault`) with operators at level 2, and the singleplayer world's owner as admin; Vanish on Fabric and Vanishmod on NeoForge; claims from Flan, Open Parties and Claims, and Common Protection API (Fabric); Text Placeholder API and its NeoForge port. Each optional, asked only when its mod is loaded |
| `Elsewhere.kt` | What the mod in a player's game says on a server without Allay (`messages.not_on_this_server`), and whether the server's command tree has any of the four commands; each loader's client registers them and feeds the tree |
| `tools/` | The client tools in the mods, one file per Bukkit file with the same tools. `BlockAt` is Bukkit's `Block`, `Worlds` names ids and worlds as the model reads them, `ItemStacks` turns the game's items into `ItemData` as Bukkit's item meta sees them, `Ghosts` draws display entities only one client knows about (marks, drafts, picking), `Recipes` reads the server's recipes |
| `automation/`, `menus/`, `GameClicks.kt` | Automation, the chest windows, and the buttons that reach into the world, as on Bukkit |
| `modcore/src/gametest/` | The game tests both mods run, with real survival players (`Players.survivor`), one class per group. They name `GameTest` from their own package: Fabric's typealias to Fabric API's annotation, or `src/gametestPlain`'s for NeoForge, which also holds a claims mod for the tests (`Claim`); Fabric's `Claim` sits behind Common Protection API |

## Fabric

| Path | What it does |
|---|---|
| `fabric/…/AllayMod.kt`, `OnFabric.kt`, `mixin/` | The entry: Fabric API's events to `Mod` and `Hooks`, and the two mixins for what Fabric API has no event for (`PlaceMixin`, `DyingMixin`, in `allay.fabric.mixins.json`); `OnFabric` is the `Loader` (Fabric Loader's mod list, `FabricIngredient`, fabric-permissions-api, Plan) |
| `Plan.kt` | Plan's Fabric build, optional: registers core's `PlanExtension`, the same block as on Bukkit, usage included (since 7.0) |
| `fabric/src/client/` | `AllayClient`: the four commands on the client, only while the server's command tree has none of them (`CommandTreeMixin` reads it before Fabric adds the client's), and never in singleplayer. Client-only classes live here, never in `main` |
| `fabric/src/gametest/` | Fabric's `GameTest` and `Claim` for the shared tests, the test environments, and the singleplayer client test (`SingleplayerClientTest`) |

## NeoForge

| Path | What it does |
|---|---|
| `neoforge/…/AllayMod.kt`, `OnNeoForge.kt` | The entry (`@Mod("allay")`): NeoForge's events to `Mod` and `Hooks` (chat at `HIGHEST`; a placed block and a death at `LOWEST` unless cancelled; a break a tick later if the block is gone, as Fabric's `AFTER`; a left click on its `START`, giving the client the block back when Allay takes it); `OnNeoForge` is the `Loader` (FML's mod list without `minecraft` and `neoforge`, `Ingredient.isCustom`, NeoForge's PermissionAPI). Allay registers a node for every permission at `PermissionGatherEvent.Nodes`, from `Permissions.all` and the tiers in `config/allay/config.yml` then |
| `neoforge.mods.toml` | Only NeoForge and the game required; modcore's `allay.mixins.json` and the client's `allay.client.mixins.json`; the dev version is `0.0.0-dev` |
| `neoforge/src/client/` | `AllayClient` (`@Mod(dist = CLIENT)`): the four commands through `RegisterClientCommandsEvent`, only while the server's tree has none of them. `CommandMergeMixin` reads that tree at the top of NeoForge's `ClientCommandHandler.mergeServerCommands`, which asks for the client's commands right after |
| `neoforge/src/gametest/` | The `allay_gametest` dev mod: `AllayTests` registers every shared test as Fabric API would (functions, environments, and instances in code, in the 8×8×8 `empty` structure), `NeoForgeGameTests` checks PermissionAPI, and `ClientCheck` is the singleplayer check of `runClientGameTest` |

Rules on top of the ones above:

- Every tool keeps its name, arguments, result, errors, and summaries exactly as on Bukkit: the model must not tell where it runs. `CLIENT_TOOLS` in core lists them; `ToolsTest` and the game tests hold every platform to it. A change to a tool goes into `spigot` and `modcore`, and pure logic into core.
- Bukkit's view of the world is the reference: a stack's own components where Bukkit reads item meta, a block's corner where Bukkit reads `block.location`, `level.maxY` inclusive where Bukkit's `maxHeight` is exclusive. Worlds are named by dimension (`overworld`), since the mods have no world folders.
- What only the asker may see goes by packet to them alone (`Ghosts`, `Trails.particles`, `Sounds`), never into the world.
- The game signs chat: chat mode can't change a line on its way, so `~text` goes out again as a plain line from the player (`ChatMode.say`).
- A server's files: `config/allay/` (`Platform.shared`) holds everything that goes with the license, shared by every singleplayer world; a singleplayer world's save holds only `allay/server-id`.
- Without a claims mod nothing is claimed, but an unopened structure chest stays closed; on a dedicated server the game's spawn protection counts for building, as `Claims.mayBuild` says.
- The mods add no blocks, items, or registries, so a game with one joins any server and any game joins a server with one. The `client` side (a mod working for a player on a server without Allay) is not built: there it only says it can't work.
- A singleplayer world's owner may link and reload without cheats (`Perms.owner`), but operator tools still need operator rights.
- A new event goes through `Hooks`, fed by both loaders' `AllayMod` or by a mixin in modcore, so both mods see the same moment. A loader-only difference goes into `Loader`, never into modcore's code as an `if`.
