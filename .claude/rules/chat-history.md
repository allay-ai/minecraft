---
paths:
  - "**/ChatHistory*.kt"
  - "**/ChatMode.kt"
  - "**/PaperChat*.kt"
  - "**/MsgMixin*"
  - "**/Chat.kt"
---

# The server's chat

The one place the plugin sends players' nicks without consent. The backend's side is in allay-ai/server's `.claude/rules/chat-history.md`.

- The chat history is the exception to “Player N” (the owner settled it on 2026-11-11): `ChatHistory` (core) sends the server's chat to `POST /api/v2/chat-history` with nicks as they are and nobody's consent, since everyone on the server reads the chat. Public lines, local ones with who saw them (Bukkit's recipients), and private messages (`tools.chat_history.private_commands` on Bukkit, modcore's `MsgMixin` on the mods), never chat mode's lines, and nothing on disk. The backend shows a reader only what they saw or wrote. A line Allay sends for a player (`ChatMode.say`, `whisper`) goes through `ChatHistory.sent` and the platform's own pipeline, never around it: the public chat through `PlayerAudience.chat` (Paper's and Spigot's chat events, Fabric's `PlayerList` events, NeoForge's `ServerChatEvent` fired by `Loader.chatting`), a private message through `Platform.type` (on Bukkit a typed `/msg`, so `PlayerCommandPreprocessEvent` and the mute plugins see it). A hook hears it on the sending thread; a line no hook heard was refused and is neither kept nor reported as sent, except where hooks can't hear it (`Platform.hearsTyped` false: a mod's own `/msg`). Texts go out in the game's 256-character lines (`ChatMode.lines`). On Paper the chat is read from `AsyncChatEvent` (`PaperChat`), whose viewers a channel plugin narrows after Spigot's event. `/allay privacy` says it's kept. The consent notice doesn't, so nobody agrees again.
