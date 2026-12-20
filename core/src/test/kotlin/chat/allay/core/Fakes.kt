package chat.allay.core

import chat.allay.core.tools.CommandCatalog
import java.io.File
import java.io.InputStream
import java.util.UUID
import java.util.logging.Logger

/** An asker for code that only holds on to it. */
val FakeAsker: Asker = object : Asker {
  override val name = "Tester"
  override val uuid: UUID? = null
  override val operator = false
  override val locale: String? = null
  override fun can(permission: String) = false
}

/** A platform with a folder and a log, and nobody on it. */
class BarePlatform(override val folder: File, override val log: Logger, override val version: String, private val clock: Scheduler?) : Platform {
  override fun resource(path: String): InputStream? = null
  override val scheduler get() = clock ?: error("no scheduler")
  override val enabled = true
  override val players = emptyList<PlayerAudience>()
  override val console get() = error("no console")
  override fun player(id: UUID): PlayerAudience? = null
  override fun player(name: String): PlayerAudience? = null
  override fun known(who: String): Pair<UUID, String?>? = null
  override fun dispatch(who: Audience, command: String) = false
  override fun check(who: Audience, command: String): CommandCatalog.Check? = null
  override val motd = ""
  override fun asker(who: Audience, language: String?): Asker = FakeAsker
}
