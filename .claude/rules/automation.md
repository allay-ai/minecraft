---
paths:
  - "**/tasks/**"
  - "**/automation/**"
  - "**/tools/Storage.kt"
  - "**/tools/Pins.kt"
  - "**/tools/Workshop.kt"
  - "**/TaskTools.kt"
---

# Automation agents

What agents may touch and how they change chests. For people: the wiki's “Automation agents”.

- Automation is the owner's other exception: its tools move and craft for non-operators, but only the player's own things. They touch only containers `Claims.mayOpen` allows, and furnaces, stands, crafting tables, other stations, and cauldrons that `Claims.mayOpen` allows too, within `automation.radius` and in plain sight (`Blocks.sees`: only a block Bukkit calls occluding hides it; glass, leaves, slabs, sea lanterns, and the like let the view through). Crafting needs a real crafting table and uses server recipes with plain ingredients only, or a plugin's or data pack's own items where its recipe asks for them, named as tools name them (`Crafting.key`); nothing comes from nowhere. Never inside shulker box items (a placed shulker box is a chest like any other, and takes no shulker box). The player's own ender chest counts as a chest (since 6.26) only through an ender chest block within reach, as in the game: `"ender_chest"` in place of coordinates (`Blocks.list`), a click while picking, or its coordinates, never by **All** or `nearby`; as a source of ingredients only once the player allowed it (`Task.scope`, the `sources` tool, since 6.35; the owner settled it on 2026-11-10); `Blocks.inventory(player, block)` reads it, and a job delivers there only while the player is present. Chests open in someone's window stay out; chests with a hopper on them (a sorter's input) only take things in: `Blocks.unsuitable(adding = true)`. Water bottles come only from the player's glass bottles at water or a cauldron near, which loses a level a bottle, as in the game (`Water`, for brewing and crafting alike).
- Chest changes are planned in memory, checked (totals equal, everything fits, nothing changed since the read), and written in one tick; otherwise nothing moves. Keep `Storage` the only place that plans them, with its tests. `Undo` keeps each player's last five changes, chest plans and inventory sorts, and puts back the newest only while nothing it touched changed.
- Furnace experience goes to the player only when the furnace's store can be emptied (`setRecipesUsed`, Paper); on Spigot it stays in the furnace, so it's never paid twice.
- An agent never gets operator tools (`Service` drops them for task runs and refuses them again). Whatever it plans to take later goes into `Reservations`; when it's gone at the next step, the agent stops and tells the player (`Automation.interfered`).
