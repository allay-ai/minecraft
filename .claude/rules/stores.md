---
paths:
  - "MODRINTH.md"
  - "tools/modrinth.py"
  - "tools/curseforge.py"
  - "tools/central.py"
  - "build.gradle.kts"
  - "*/build.gradle.kts"
  - ".github/workflows/**"
---

# Platforms and stores

How the family ships to more than one platform, and the stores Allay publishes to. The release command itself is in CLAUDE.md (“Building and releasing”).

## Platforms

How the family ships a project to more than one platform. A project that builds only for Paper keeps its jar's present name until it gains a second platform, so links and Moonlands' `jars.txt` keep working.

- **Modules.** One Gradle module per platform, `paper/`, `fabric/`, `neoforge/`, next to a `core/` module with what they share: the rules as plain Kotlin without game imports, data, and assets. A project with both mods adds `modcore/`, the game without a loader, compiled against NeoForm and packed into both mods' jars, so `fabric/` and `neoforge/` stay thin adapters (Allay and Red Bull do; their game tests live in `modcore/src/gametest` and run on both loaders). Every module builds from one version, and one release ships them all.
- **Jars.** `<name>-paper-X.Y.Z.jar`, `<name>-fabric-X.Y.Z.jar`, and `<name>-neoforge-X.Y.Z.jar`, each attached again without the version, so `releases/latest/download/<name>-<platform>.jar` always fetches the newest.
- **Modrinth.** One project for every platform. Each platform is its own version, numbered `X.Y.Z+paper`, `X.Y.Z+fabric`, or `X.Y.Z+neoforge`, with its own loaders and dependencies; a mod's version says it runs on the client and the server.
- **Hangar.** Paper only, numbered `X.Y.Z`.
- **CurseForge.** Two projects, since one holds a single class: Paper's jar in a Bukkit Plugins project, numbered `X.Y.Z`, and both mods as files of one Mods project, “X.Y.Z for Fabric” and “X.Y.Z for NeoForge”. A Paper-only project has the plugin project alone.
- **Moonlands** runs the Paper jar only.

Allay keeps `spigot` where the family says `paper` (the owner decided on 2026-10-23): the module, `allay-spigot-X.Y.Z.jar`, and Modrinth's `X.Y.Z+spigot`. The mods run on either side, so their Modrinth versions say `client_or_server`. Between `core` and the mods sits `modcore`, what both mods share, so `fabric` and `neoforge` stay thin (the owner decided on 2026-10-24).

## Modrinth and Hangar

`build.gradle.kts` is ready for both, as in Mo’Joins: `./gradlew :spigot:modrinthSyncBody` syncs MODRINTH.md as the description of the Modrinth project `allay-ai`; `tools/modrinth.py` uploads the plugin as `X.Y.Z+spigot` (`server_only`) and the mods as `X.Y.Z+fabric` (Fabric API required) and `X.Y.Z+neoforge` (nothing required, both `client_or_server`) through Modrinth's v3 API, with the environment Minotaur can't set: while the project is in review, Modrinth refuses a version without one (“project cannot have required validation nags while in review”), which stopped Minotaur's uploads of 6.24.0 and 6.25.0; `./gradlew publishPluginPublicationToHangar` uploads to `MairwunNx/AllayAI`. On both stores the project is called “Allay AI”, so people know which allay it is; in the game it's plain Allay. Both read the version from `-PreleaseVersion` and the notes from `-PchangelogFile`, and need `--no-configuration-cache`. Both projects exist since 6.18.1 (2026-10-25): Modrinth's `allay-ai` (id `HXfURAj9`), created through its API and sent to review that day, and Hangar's `MairwunNx/AllayAI` (id 7538), created through `POST /api/internal/projects/create` with the key's JWT, its first version uploaded through `/api/v1/projects/AllayAI/upload`. Releases publish to both, and to CurseForge, with `-f modrinth=true -f hangar=true -f curseforge=true`. Tokens are the `MODRINTH_TOKEN` and `HANGAR_TOKEN` secrets; never put them in the repo. MODRINTH.md is for server owners: the pitch, “What you get”, “Get started”, a link to the wiki, and “Related projects”; no build, stack, or license, and no Moonlands banner.

## CurseForge

The plugin is project `1766142` (Bukkit Plugins, on dev.bukkit.org) and the mods project `1766195` (Mods, on minecraft.curseforge.com), MIT, created by the owner on authors.curseforge.com on 2026-10-25: CurseForge has no API to create a project. The “Release” workflow's `curseforge` switch, off by default, runs `tools/curseforge.py` for each jar after the build, with Fabric API as required projects of the Fabric file; it takes the game version from the build files and looks up CurseForge's ids by name. The step may fail without failing the release, so the deploy to Moonlands still runs: when CurseForge doesn't know a new game version yet, upload the jars later with the same script, as the step does. Settings, the icon, and the page are edited on the site; the mods’ page is MODRINTH.md without the Paper parts, and each page links to the other. The token is the `CURSEFORGE_TOKEN` secret, also in `~/.secrets/cloud.env`; never put it in the repo.
