package chat.allay.core

import chat.allay.core.tools.CommandCatalog
import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.util.UUID
import java.util.logging.Handler
import java.util.logging.LogRecord
import java.util.logging.Logger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UpdatesTest {
  private val releases = listOf(
    WhatsNew.Release("6.40.0", 1, 0, 2, mapOf("en" to listOf("Forty"), "ru" to listOf("Сорок"))),
    WhatsNew.Release("6.39.1", 0, 0, 0),
    WhatsNew.Release("6.39.0", 2, 1, 0, mapOf("en" to listOf("Thirty-nine a", "Thirty-nine b", "Thirty-nine c"))),
    WhatsNew.Release("6.38.0", 0, 1, 4, mapOf("en" to listOf("Thirty-eight"))),
  )

  @Test
  fun `sums the versions after the one seen, up to the current`() {
    val summary = WhatsNew.since("6.38.0", "6.40.0", releases)!!
    assertEquals(listOf("6.40.0", "6.39.1", "6.39.0"), summary.releases.map { it.version })
    assertEquals(Triple(3, 1, 2), Triple(summary.new, summary.improved, summary.fixed))
    assertEquals(listOf("Forty", "Thirty-nine a", "Thirty-nine b"), summary.points("en"))
    assertEquals(listOf("Сорок", "Thirty-nine a", "Thirty-nine b"), summary.points("ru"))
    assertTrue(summary.many)
    assertEquals(WhatsNew.CHANGELOG, summary.link)
  }

  @Test
  fun `one version links its release`() {
    val summary = WhatsNew.since("6.39.1", "6.40.0", releases)!!
    assertEquals("https://github.com/allay-ai/minecraft/releases/tag/v6.40.0", summary.link)
    assertEquals("Allay 6.40.0: 1 new feature, 2 fixes – https://github.com/allay-ai/minecraft/releases/tag/v6.40.0", Updates.console(summary))
    assertEquals("Allay 6.40.0 (since 6.38.0): 3 new features, 1 improvement, 2 fixes – ${WhatsNew.CHANGELOG}", Updates.console(WhatsNew.since("6.38.0", "6.40.0", releases)!!))
  }

  @Test
  fun `nothing for the same version, a rollback, a dev build, or only dependencies`() {
    assertNull(WhatsNew.since("6.40.0", "6.40.0", releases))
    assertNull(WhatsNew.since("6.40.0", "6.39.0", releases))
    assertNull(WhatsNew.since("6.39.0", "dev", releases))
    assertNull(WhatsNew.since("6.39.0", "6.39.1", releases))
    // Semver, not text: 6.10 comes after 6.9.
    assertEquals(1, WhatsNew.compare("6.10.0", "6.9.0"))
  }

  @Test
  fun `a fresh install says nothing`() {
    val (updates, log) = updates("6.40.0")
    updates.start(installed = false)
    assertEquals("6.40.0", updates.baseline)
    assertTrue(log.isEmpty())
  }

  @Test
  fun `a first update tells only its own version`() {
    val (updates, log) = updates("6.40.0")
    updates.start(installed = true)
    assertEquals("6.39.1", updates.baseline)
    assertEquals(listOf("Allay 6.40.0: 1 new feature, 2 fixes – https://github.com/allay-ai/minecraft/releases/tag/v6.40.0"), log)
  }

  @Test
  fun `an update after skipped versions sums them, once`() {
    val folder = Files.createTempDirectory("updates").toFile()
    updates("6.38.0", folder).first.start(installed = false)
    val (later, log) = updates("6.40.0", folder)
    later.start(installed = true)
    assertEquals("6.38.0", later.baseline)
    assertEquals(1, log.size)
    assertTrue(log.single().startsWith("Allay 6.40.0 (since 6.38.0): 3 new features"))
    // The next start of the same version says nothing and keeps the baseline.
    val (again, quiet) = updates("6.40.0", folder)
    again.start(installed = true)
    assertEquals("6.38.0", again.baseline)
    assertTrue(quiet.isEmpty())
  }

  @Test
  fun `a rollback says nothing and forgets nothing`() {
    val folder = Files.createTempDirectory("updates").toFile()
    updates("6.40.0", folder).first.start(installed = false)
    val (older, log) = updates("6.39.0", folder)
    older.start(installed = true)
    assertEquals("6.39.0", older.baseline)
    assertTrue(log.isEmpty())
    assertTrue(File(folder, Updates.FILE).readText().contains("\"announced\":\"6.40.0\""))
  }

  @Test
  fun `a dev build keeps out`() {
    val (updates, log) = updates("dev")
    updates.start(installed = true)
    assertNull(updates.baseline)
    assertTrue(log.isEmpty())
  }

  @Test
  fun `a join shows it once, only to whoever may see it`() {
    val folder = Files.createTempDirectory("updates").toFile()
    File(folder, Updates.FILE).writeText("""{"announced":"6.38.0","previous":"6.38.0"}""")
    val hidden = UUID.randomUUID()
    SealedFile(File(folder, Updates.SEALED), { "secret" }, "test", Logger.getAnonymousLogger())
      .write(kotlinx.serialization.json.Json.encodeToString(Updates.Readers(hidden = setOf(hidden.toString()))))
    var scheduled = 0
    val scheduler = object : Scheduler {
      override fun main(block: () -> Unit) {}
      override fun later(ticks: Long, block: () -> Unit): AutoCloseable { scheduled++; return AutoCloseable {} }
      override fun every(delay: Long, period: Long, async: Boolean, block: () -> Unit) = AutoCloseable {}
      override fun <T> call(seconds: Long, block: () -> T) = block()
      override val onMain = true
    }
    fun config(on: Boolean) = Config(YamlConfig(mapOf("ui" to mapOf("whats_new" to on))), "6.40.0")
    var on = true
    val (updates, _) = updates("6.40.0", folder, scheduler, config = { config(on) })
    updates.start(installed = true)
    val operator = Reader(UUID.randomUUID(), may = true)
    updates.joined(Reader(UUID.randomUUID(), may = false))
    updates.joined(Reader(hidden, may = true))
    on = false
    updates.joined(operator)
    assertEquals(0, scheduled, "no permission, hidden, or switched off")
    on = true
    updates.joined(operator)
    updates.joined(operator)
    assertEquals(1, scheduled, "once a version")
  }

  private val newest = """{"releases":[
    {"version":"6.42.0","new":1,"improved":0,"fixed":2,"points":{"en":["Forty-two"],"ru":["Сорок два"]}},
    {"version":"6.41.1","new":0,"improved":0,"fixed":0,"points":{}},
    {"version":"6.41.0","new":2,"improved":1,"fixed":0,"points":{"en":["Forty-one"]}},
    {"version":"6.40.0","new":1,"improved":0,"fixed":2,"points":{"en":["Forty"]}}
  ]}"""

  private fun config(check: Boolean = true) = Config(YamlConfig(mapOf("releases" to mapOf("check" to check))), "6.40.0")

  @Test
  fun `a newer release adds up everything after this version, and the log hears it once`() {
    val asked = mutableListOf<String>()
    val (updates, log) = updates("6.40.0", config = { config() }, fetch = { asked += it; newest })
    updates.check()
    updates.check()
    val latest = updates.latest!!
    assertEquals("6.42.0", latest.to)
    assertEquals(listOf("6.42.0", "6.41.1", "6.41.0"), latest.releases.map { it.version })
    assertEquals(Triple(3, 1, 2), Triple(latest.new, latest.improved, latest.fixed))
    assertEquals(listOf(Updates.LATEST, Updates.LATEST), asked)
    assertEquals(listOf("Allay 6.42.0 is out, this server runs 6.40.0: 3 new features, 1 improvement, 2 fixes – https://github.com/allay-ai/minecraft/releases/tag/v6.42.0"), log)
  }

  @Test
  fun `nothing newer, nothing readable, or no asking says nothing`() {
    for (body in listOf(null, "<html>rate limited</html>", """{"releases":[]}""", newest)) {
      val (updates, log) = updates("6.42.0", config = { config() }, fetch = { body })
      updates.check()
      assertNull(updates.latest, "for $body")
      assertTrue(log.isEmpty(), "for $body")
    }
    var asked = false
    val (off, _) = updates("6.40.0", config = { config(check = false) }, fetch = { asked = true; newest })
    off.check()
    assertTrue(!asked, "releases.check: false never asks")
    val (dev, _) = updates("dev", config = { config() }, fetch = { asked = true; newest })
    dev.check()
    assertTrue(!asked, "a dev build never asks")
  }

  @Test
  fun `a newer release reaches each reader once a version`() {
    val folder = Files.createTempDirectory("updates").toFile()
    var scheduled = 0
    val scheduler = object : Scheduler {
      override fun main(block: () -> Unit) {}
      override fun later(ticks: Long, block: () -> Unit): AutoCloseable { scheduled++; return AutoCloseable {} }
      override fun every(delay: Long, period: Long, async: Boolean, block: () -> Unit) = AutoCloseable {}
      override fun <T> call(seconds: Long, block: () -> T) = block()
      override val onMain = true
    }
    var body = newest.replace("6.42.0", "6.41.5")
    val (updates, _) = updates("6.40.0", folder, scheduler, { config() }) { body }
    updates.start(installed = false)
    updates.check()
    val operator = Reader(UUID.randomUUID(), may = true)
    updates.joined(operator)
    updates.joined(operator)
    assertEquals(1, scheduled, "6.41.5 once")
    body = newest
    updates.check()
    updates.joined(operator)
    assertEquals(2, scheduled, "6.42.0 is news again")
  }

  @Test
  fun `the download takes a 200 through redirects and nothing else`() {
    val server = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1", 0), 0)
    server.createContext("/latest") { it.responseHeaders.add("Location", "/file"); it.sendResponseHeaders(302, -1); it.close() }
    server.createContext("/file") { exchange ->
      assertEquals("Allay/6.40.0", exchange.requestHeaders.getFirst("User-Agent"))
      assertNull(exchange.requestHeaders.getFirst("Authorization"))
      val bytes = newest.toByteArray()
      exchange.sendResponseHeaders(200, bytes.size.toLong())
      exchange.responseBody.use { it.write(bytes) }
    }
    server.createContext("/missing") { it.sendResponseHeaders(404, -1); it.close() }
    server.start()
    try {
      val base = "http://127.0.0.1:${server.address.port}"
      assertEquals(newest, Updates.download("$base/latest", "6.40.0"))
      assertNull(Updates.download("$base/missing", "6.40.0"))
      assertNull(Updates.download("http://127.0.0.1:1/nothing", "6.40.0"))
    } finally {
      server.stop(0)
    }
  }

  /** A player who may or may not get the message; nothing else of them is asked. */
  private class Reader(override val uuid: UUID, private val may: Boolean) : PlayerAudience {
    override val name = "Reader"
    override val operator = may
    override fun can(permission: String) = may && permission == Permissions.NOTIFY_UPDATES
    override fun send(text: String) {}
    override fun send(line: Line) {}
    override val online = true
    override val locale = "en_us"
    override val address = null
    override val position get() = error("no position")
    override fun actionBar(text: String) {}
    override fun show(window: Window) {}
    override fun closeWindow() {}
    override fun chat(text: String) {}
  }

  private fun updates(
    version: String,
    folder: File = Files.createTempDirectory("updates").toFile(),
    scheduler: Scheduler? = null,
    config: () -> Config = { error("no config") },
    fetch: (String) -> String? = { error("no network") },
  ): Pair<Updates, MutableList<String>> {
    val lines = mutableListOf<String>()
    val log = Logger.getAnonymousLogger().apply {
      useParentHandlers = false
      addHandler(object : Handler() {
        override fun publish(record: LogRecord) { lines += record.message }
        override fun flush() {}
        override fun close() {}
      })
    }
    val platform = Bare(folder, log, version, scheduler)
    val sealed = SealedFile(File(folder, Updates.SEALED), { "secret" }, "test", log)
    return Updates(platform, Locales(platform), config, chat.allay.core.tools.ButtonStore(), sealed, releases, version, folder, fetch) to lines
  }

  /** A platform with a folder and a log, and nobody on it. */
  private class Bare(override val folder: File, override val log: Logger, override val version: String, private val clock: Scheduler?) : Platform {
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
}
