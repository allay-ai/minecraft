---
paths:
  - "**/tools/**"
  - "**/menus/**"
  - "**/GameClicks.kt"
  - "**/Clicks.kt"
  - "**/Drafts.kt"
  - "**/Marks*.kt"
  - "**/Windows.kt"
---

# Tools, buttons, and windows

Rules for the client tools, the buttons in answers, and the chest windows on every platform. The rules about other players, containers, and operator tools are in CLAUDE.md.

- Redstone and drafts read the world only where the asker may build (`Claims.mayBuild`: outside claims, or with build trust). A draft lives in memory (`Drafts`), one per player, drawn with the same display entities as marks. The model never writes a build block by block: the owner removed that in 6.34, since it came out wrong; drafts come back as the preview of a schematic.
- Marks (`Marks`, `show_marks`) are display entities: hidden by default and shown to the asker alone, never persistent, gone on time, `/allay cancel`, quit, and disable. They glow through walls, so `Marks.secret` (ores, spawners, vaults) never glows; keep that list in step with what anti-xray hides.
- Buttons in answers come from the model's text, so treat them as untrusted: `InteractTools.fromTag` checks each as the old tool did, and a tag that fails shows as its label. A `command` button (runs as the presser, minus `blocked_commands`) and a `say` button (sends its text to the public chat as the presser, once, never a line starting with `/`) work only in private answers; in an answer everyone reads they stay labels, so nobody can talk Allay into a `/trust` button for everyone. Chat mode lets a say button's line through (`ChatMode.say`).
- One deliberate exception: `[Взять книгу]` gives anyone the written book with the assistant's own long answer, once per book. The owner allowed it: a book of text is no gear. Don't extend it to other items.
- Windows (`menus/`) only show pictures. `MenuListener` cancels every click, drag, and hopper move on a `Menu`; keep it that way, or the windows become a dupe.
- Buttons run `/allay do <id>`. Ids belong to the player who got them (`ButtonStore`) and expire after an hour, so a typed command can't trigger an action nobody offered.
- Never let the model's memory settle whether a thing exists: `search_items`, `get_recipes`, and brewing read the server (`Catalog`). A refusal never says “doesn't exist”; it names what this server has under close names, so the model can look again.
- Keep tool results compact: they cost tokens on every call. Spots are absolute `x`, `y`, `z` with `distance` and `direction` (`Facts.place`); dimensions are the game's ids through `Dimensions`.
