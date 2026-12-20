package chat.allay.core

import chat.allay.core.tools.CommandCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.util.UUID
import java.util.logging.Logger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import chat.allay.core.privacy.Ages
import chat.allay.core.privacy.ConsentPrompt
import chat.allay.core.privacy.Consents

/** The notice and the age question before a first question, with the backend's store in memory and the bundled texts. */
class ConsentPromptTest {
  private val folder: File = Files.createTempDirectory("consent").toFile()
  private val log = Logger.getAnonymousLogger().apply { useParentHandlers = false }
  // Unconfined: the fakes never suspend, so each step runs to its end before the call returns.
  private val scope = CoroutineScope(Dispatchers.Unconfined)
  private val config = Config(YamlConfig(YamlConfig.parse("server:\n  token: \"${"t".repeat(32)}\"\ngeoip:\n  enabled: false")), "test")
  private val platform = Bare(folder, log)
  private val locales = Locales(platform).also { it.load(config) }
  private val player = Player(UUID.fromString("00000000-0000-0000-0000-000000000001"))
  private val lang = locales.of(player)

  /** The backend's store of agreements. */
  private class Store : Consents.Backend {
    val given = mutableMapOf<String, Consents.Given>()
    var asked = 0

    override suspend fun consent(userId: String): Consents.Answer {
      asked++
      return Consents.Answer(given[userId], "2026-10-23")
    }

    override suspend fun giveConsent(userId: String, version: Int, hash: String?, ageConfirmed: Boolean?) {
      given[userId] = Consents.Given(version, hash, "2026-10-20T10:00:00Z", ageConfirmed)
    }

    override suspend fun withdrawConsent(userId: String) = given.remove(userId) != null
  }

  private val store = Store()
  private val consents = Consents(store, { listOf("Allay is an AI helper.") })
  private val data = PlayerData(object : PlayerData.Backend {
    override suspend fun state(userId: String): PlayerState? = null
    override suspend fun saveState(userId: String, state: PlayerState) {}
    override suspend fun death(userId: String, death: chat.allay.core.tools.Death) {}
  }, scope, null, log, { false }, { false }, { false })
  private val ages = Ages(SealedFile(File(folder, Ages.FILE), { "secret" }, "test", log), log)
  private val prompt = ConsentPrompt(platform, config, locales, consents, data, ages, scope)

  @Test fun `a first question waits for the age, then the notice, and goes on once the player agrees`() {
    var asked = 0
    prompt.ask(player) { asked++ }
    // No country is known, so the strictest law asks the age first.
    assertEquals(lang.text("consent.age_question"), player.windows.last().title)
    assertEquals(Legacy.color(lang.text("consent.reopen")), (player.lines.single().parts.first() as Line.Text).text)
    prompt.age(player, "18")
    assertEquals(lang.text("consent.title"), player.windows.last().title)
    prompt.agree(player)
    assertEquals(1, asked)
    assertEquals(true, store.given.getValue(player.uuid.toString()).ageConfirmed)
    assertEquals(Legacy.color(lang.text("consent.given")), player.texts.last())
    // Agreed now: the next question goes on at once.
    prompt.ask(player) { asked++ }
    assertEquals(2, asked)
  }

  @Test fun `a player too young is told so and asked nothing for a year`() {
    prompt.ask(player) { error("must not run") }
    prompt.age(player, "under13")
    assertEquals(Legacy.color(lang.text("consent.age_under")), player.texts.last())
    assertTrue(ages.blocked(player.uuid))
    val before = store.asked
    prompt.ask(player) { error("must not run") }
    assertEquals(before, store.asked)
    assertEquals(Legacy.color(lang.text("consent.age_blocked")), player.texts.last())
  }

  @Test fun `declining drops the question and sends nothing`() {
    prompt.ask(player) { error("must not run") }
    prompt.age(player, "18")
    prompt.decline(player)
    assertEquals(Legacy.color(lang.text("consent.declined")), player.texts.last())
    assertNull(store.given[player.uuid.toString()])
  }

  @Test fun `a dropped question doesn't go on after a later agreement`() {
    prompt.ask(player) { error("must not run") }
    prompt.age(player, "18")
    prompt.drop(player.uuid)
    prompt.agree(player)
    assertEquals(Legacy.color(lang.text("consent.given_idle")), player.texts.last())
  }

  /** A player who keeps what Allay shows and says to them. */
  private class Player(override val uuid: UUID) : PlayerAudience {
    val windows = mutableListOf<Window>()
    val texts = mutableListOf<String>()
    val lines = mutableListOf<Line>()
    override val name = "Steve"
    override val operator = false
    override fun can(permission: String) = false
    override fun send(text: String) { texts += text }
    override fun send(line: Line) { lines += line }
    override val online = true
    override val locale = "en_us"
    override val address = null
    override val position get() = error("no position")
    override fun actionBar(text: String) {}
    override fun show(window: Window) { windows += window }
    override fun closeWindow() {}
    override fun chat(text: String) {}
  }

  /** A platform with a folder, a log, the bundled texts, and a server thread that runs everything at once. */
  private class Bare(override val folder: File, override val log: Logger) : Platform {
    override val version = "test"
    override fun resource(path: String): InputStream? = javaClass.classLoader.getResourceAsStream(path)
    override val scheduler = object : Scheduler {
      override fun main(block: () -> Unit) = block()
      override fun later(ticks: Long, block: () -> Unit) = AutoCloseable {}
      override fun every(delay: Long, period: Long, async: Boolean, block: () -> Unit) = AutoCloseable {}
      override fun <T> call(seconds: Long, block: () -> T) = block()
      override val onMain = true
    }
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
}
