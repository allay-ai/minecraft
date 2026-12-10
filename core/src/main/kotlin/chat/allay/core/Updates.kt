package chat.allay.core

import chat.allay.core.tools.Button
import chat.allay.core.tools.ButtonStore
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * “What's new” after an update (since 6.39): one line in the log at the first start of a new version, and a short
 * message to each player with `allay.notify.updates` at their first join after it, summing every version they missed
 * ([WhatsNew]). `whats-new.json` keeps only the server's versions; who saw which version and who hid the message stay
 * in `whats-new.bin` ([SealedFile]), or in memory until the server has a license or a token to seal it with.
 */
class Updates(
  private val platform: Platform,
  private val locales: Locales,
  private val config: () -> Config,
  private val buttons: ButtonStore,
  private val sealed: SealedFile,
  private val releases: List<WhatsNew.Release> = WhatsNew.releases,
  private val version: String = platform.version,
  private val folder: File = platform.shared,
) {
  /** The version the log last heard about, and the one the server ran before it. */
  @Serializable
  data class Server(val announced: String, val previous: String)

  /** Each reader's last version by UUID, and who pressed “don't show”. */
  @Serializable
  data class Readers(val seen: Map<String, String> = emptyMap(), val hidden: Set<String> = emptySet())

  private val file = File(folder, FILE)
  private val json = Json { ignoreUnknownKeys = true }

  /** What a reader without a record has seen: the version the server ran before this one; null for a dev build. */
  @Volatile var baseline: String? = null; private set
  private var readers: Readers? = null

  /**
   * At start. [installed] says whether Allay ran here before this start (a config.yml or a license.key): a fresh
   * install remembers this version and says nothing, a first update to a version with “What's new” tells only its own.
   */
  fun start(installed: Boolean) {
    if (WhatsNew.number(version) == null) return
    val stored = if (file.isFile) runCatching { json.decodeFromString<Server>(file.readText()) }.getOrNull() else null
    val order = stored?.let { WhatsNew.compare(version, it.announced) }
    val previous = when {
      stored == null || order == null -> if (installed || stored != null) WhatsNew.before(version, releases) ?: version else version
      order > 0 -> stored.announced
      order == 0 -> return run { baseline = stored.previous }
      // A rollback says nothing and forgets nothing.
      else -> return run { baseline = version }
    }
    baseline = previous
    save(Server(version, previous))
    WhatsNew.since(previous, version, releases)?.let { platform.log.info(console(it)) }
  }

  /** At a join, after the join messages: the message once a version, to whoever may get it. */
  fun joined(player: PlayerAudience) {
    val base = baseline ?: return
    if (!config().ui.whatsNew || !player.can(Permissions.NOTIFY_UPDATES)) return
    val id = player.uuid.toString()
    val known = readers()
    if (id in known.hidden) return
    val seen = known.seen[id] ?: base
    if ((WhatsNew.compare(version, seen) ?: return) <= 0) return
    // Remembered at once, so a quick rejoin doesn't bring it twice.
    remember(id)
    val summary = WhatsNew.since(seen, version, releases) ?: return
    platform.scheduler.later(60L) { if (player.online) show(player, summary) }
  }

  /** The message itself: the versions and counts, up to three points in the reader's language, and two buttons. */
  fun show(player: PlayerAudience, summary: WhatsNew.Summary) {
    val lang = locales.of(player)
    val changes = listOfNotNull(
      summary.new.takeIf { it > 0 }?.let { lang.text("whats_new.new", "n" to it) },
      summary.improved.takeIf { it > 0 }?.let { lang.text("whats_new.improved", "n" to it) },
      summary.fixed.takeIf { it > 0 }?.let { lang.text("whats_new.fixed", "n" to it) },
    ).joinToString(", ")
    val title = if (summary.many) lang.text("whats_new.title_since", "from" to summary.from, "version" to summary.to, "changes" to changes)
      else lang.text("whats_new.title", "version" to summary.to, "changes" to changes)
    // A server that emptied the title turned the message off.
    if (title.isEmpty()) return
    player.send(Legacy.color(title))
    val point = lang.text("whats_new.point", "text" to Legacy.SLOT)
    summary.points(lang.code.substringBefore('_')).forEach { player.send(Legacy.withText(point, it)) }
    val hide = buttons.add(player.uuid, Button.HideWhatsNew(""))
    player.send(Line(
      Line.Button(Legacy.color(lang.text("whats_new.all")), Legacy.color(lang.text("whats_new.all_hover")), Line.Click.Open(summary.link)),
      Line.SPACE,
      Line.Button(Legacy.color(lang.text("whats_new.hide")), Legacy.color(lang.text("whats_new.hide_hover")), Line.Click.Run("/allay do $hide")),
    ))
  }

  /** The “don't show” button: no more messages about updates for this player. */
  fun hide(player: PlayerAudience) {
    update { it.copy(hidden = it.hidden + player.uuid.toString()) }
    locales.of(player).send(player, "whats_new.hidden")
  }

  private fun remember(id: String) = update { it.copy(seen = it.seen + (id to version)) }

  @Synchronized private fun readers(): Readers =
    readers ?: (sealed.read()?.let { runCatching { json.decodeFromString<Readers>(it) }.getOrNull() } ?: Readers()).also { readers = it }

  @Synchronized private fun update(change: (Readers) -> Readers) {
    val next = change(readers())
    if (next == readers) return
    readers = next
    sealed.write(json.encodeToString(next))
  }

  private fun save(server: Server) = runCatching {
    folder.mkdirs()
    val temp = File(folder, "$FILE.tmp")
    temp.writeText(json.encodeToString(server))
    Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
  }.onFailure { platform.log.warning("Couldn't save $FILE: ${it.message}") }

  companion object {
    const val FILE = "whats-new.json"
    const val SEALED = "whats-new.bin"

    /** The log's line, in English like the rest of the log: “Allay 6.39.0: 4 new features, 7 fixes – <link>”. */
    fun console(summary: WhatsNew.Summary): String {
      fun count(n: Int, one: String, many: String) = if (n == 1) "1 $one" else "$n $many"
      val changes = listOfNotNull(
        summary.new.takeIf { it > 0 }?.let { count(it, "new feature", "new features") },
        summary.improved.takeIf { it > 0 }?.let { count(it, "improvement", "improvements") },
        summary.fixed.takeIf { it > 0 }?.let { count(it, "fix", "fixes") },
      ).joinToString(", ")
      val since = if (summary.many) " (since ${summary.from})" else ""
      return "Allay ${summary.to}$since: $changes – ${summary.link}"
    }
  }
}
