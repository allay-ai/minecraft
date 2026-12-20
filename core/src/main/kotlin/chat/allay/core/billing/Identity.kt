package chat.allay.core.billing

import java.util.logging.Logger
import chat.allay.core.Config
import chat.allay.core.backend.ApiErrorException

/**
 * A byok server's identity on a hosted backend (since 6.0): the backend wants a license from every server, and gives one
 * free. Before a request, a byok server without `server.token` and without a license gets one and keeps it in
 * `license.key`. A self-hosted backend answers `billing: false`, and the server asks no more. Blocking; off the server thread.
 */
class Identity(
  private val billing: Billing,
  private val config: Config,
  private val serverName: () -> String?,
  private val log: Logger,
  private val maxPlayers: () -> Int? = { null },
  private val now: () -> Long = System::currentTimeMillis,
) {
  @Volatile private var settled = false
  @Volatile private var lastTry: Long? = null

  fun ensure() {
    if (settled || !config.provider.byok || config.server.token.isNotEmpty() || billing.license.read() != null || billing.license.broken) return
    synchronized(this) {
      if (settled || billing.license.read() != null || lastTry?.let { now() - it < RETRY_MS } == true) return
      lastTry = now()
      try {
        val claim = billing.link(serverName(), maxPlayers())
        settled = true
        if (claim.billing && claim.license != null) log.info("The backend gave this server a license as its identity; it's in ${License.FILE} (it pays for nothing)")
      } catch (error: Exception) {
        log.warning("Couldn't get a license as this server's identity: ${(error as? ApiErrorException)?.apiError?.code ?: error.javaClass.simpleName}")
      }
    }
  }

  companion object {
    /** After a failure, the next question tries again no sooner than this. */
    const val RETRY_MS = 60_000L
  }
}
