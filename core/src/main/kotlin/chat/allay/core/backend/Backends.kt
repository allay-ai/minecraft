package chat.allay.core.backend

import java.net.URI

/** Which backend `server.url` names: allay.chat itself, or another one (a copy of allay.chat, or a server's own). */
object Backends {
  /** Whether [url] is allay.chat or one of its subdomains. */
  fun isAllayChat(url: String): Boolean = host(url)?.let { it == "allay.chat" || it.endsWith(".allay.chat") } ?: false

  fun host(url: String): String? = runCatching { URI(url.trim()).host?.lowercase()?.removeSuffix(".") }.getOrNull()

  /**
   * The paragraph of the consent notice that says who keeps a player's data (TASK-2.7, the owner settled it on
   * 2026-12-20): a server's own backend (`server.token`), allay.chat with its Helsinki, GDPR, and LOPDGDD, or a copy of
   * allay.chat on another domain, which promises nothing allay.chat promises and names whoever runs it instead.
   */
  fun consentKey(url: String, token: String): String = when {
    token.isNotEmpty() -> "consent.self"
    isAllayChat(url) -> "consent.hosted"
    else -> "consent.copy"
  }
}
