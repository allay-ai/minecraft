package chat.allay.core

import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol as Http
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import java.io.InputStreamReader
import java.time.ZoneOffset
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import chat.allay.core.backend.ApiErrorException
import chat.allay.core.billing.BackendHealth
import chat.allay.core.billing.Billing
import chat.allay.core.billing.License
import chat.allay.core.billing.LicenseStatus
import chat.allay.core.billing.PanelCommands
import chat.allay.core.billing.PanelLayout

class PanelTest {
  private val texts by lazy {
    Texts(Texts.BUNDLED.associateWith { code -> InputStreamReader(javaClass.getResourceAsStream("/lang/$code.yml")!!, Charsets.UTF_8).use(Texts::read) }, "en")
  }
  private val json = Json { ignoreUnknownKeys = true }

  /** What the clicks asked for, in order. */
  private class Recorder : PanelLayout.Actions {
    val calls = mutableListOf<String>()
    override fun main() { calls += "main" }
    override fun close() { calls += "close" }
    override fun plans() { calls += "plans" }
    override fun topups() { calls += "topups" }
    override fun restore() { calls += "restore" }
    override fun panel() { calls += "panel" }
    override fun methods(plan: LicenseStatus.Plan) { calls += "methods ${plan.id}" }
    override fun pay(plan: LicenseStatus.Plan, method: String) { calls += "pay ${plan.id} $method" }
    override fun topup(preset: LicenseStatus.Preset) { calls += "topup ${preset.method} ${preset.eur ?: preset.stars}" }
    override fun reload() { calls += "reload" }
    override fun recover() { calls += "recover" }
    override fun legacyPay() { calls += "legacy" }
  }

  private val month = """
    {"billing":true,"license_id":"k3f9a2","linked":true,"active":true,"plan":"month","paid_until":"2099-01-14T10:00:00Z","renews":true,
     "quota":{"used_percent":62.4,"resets_at":"2099-01-14T10:00:00Z"},"trial":null,"tier":"basic","method":"stars","bonus_percent":null,"topup_percent":188,
     "plans":[{"id":"month","tier":"basic","days":30,"stars":null,"eur":7,"stars_renews":true,"card_renews":true},
              {"id":"advanced_month","tier":"advanced","days":30,"stars":1200,"eur":19,"stars_renews":true,"card_renews":true,"switch":{"bonus_percent":14,"limit_percent":304}}],
     "topups":{"available":true,"tier":"basic","presets":[{"method":"card","eur":7.5,"percent":176},{"method":"stars","stars":250,"percent":94}]},
     "methods":["stars","card"],"method_default":"stars"}
  """.trimIndent()

  private fun layout(buyer: Boolean = true, code: String = "en") = PanelLayout(texts.lang(code), ZoneOffset.UTC, buyer)

  private fun status(text: String = month) = json.decodeFromString<LicenseStatus>(text)

  @Test fun `the backend's account reads into the status, and an old backend's answer still does`() {
    val status = status()
    assertEquals("basic", status.tier)
    assertEquals(188.0, status.topup_percent)
    assertEquals(listOf("stars", "card"), status.methods)
    assertEquals(304.0, status.plans[1].switch?.limit_percent)
    assertEquals(2, status.topups?.presets?.size)
    val old = status("""{"billing":true,"license_id":"k","active":true,"plan":"month","paid_until":"2099-01-14T10:00:00Z"}""")
    assertTrue(old.plans.isEmpty() && old.methods.isEmpty())
    assertNull(old.topups)
  }

  @Test fun `an admin's chest buys, a read-only one only looks`() {
    val actions = Recorder()
    val chest = layout().hosted(status(), "k3f9a2", actions)
    assertEquals(5, chest.rows)
    listOf(PanelLayout.PLANS, PanelLayout.TOPUP, PanelLayout.RESTORE, PanelLayout.OPEN, PanelLayout.CLOSE).forEach { chest.at(it)!!.click!!() }
    assertEquals(listOf("plans", "topups", "restore", "panel", "close"), actions.calls)
    assertEquals("§6Allay · Basic · month".replace("§", "&"), chest.at(PanelLayout.HEADER)!!.name)
    val limit = chest.at(PanelLayout.LIMIT)!!
    assertEquals("&eLimit: 62% used", limit.name)
    assertTrue(limit.lore.any { "+188%" in it })

    val view = layout(buyer = false).hosted(status(), "k3f9a2", Recorder())
    assertNull(view.at(PanelLayout.PLANS))
    assertNull(view.at(PanelLayout.TOPUP))
    assertNull(view.at(PanelLayout.RESTORE))
    assertNotNull(view.at(PanelLayout.OPEN)?.click)
    assertTrue(view.at(PanelLayout.OPEN)!!.lore.any { "allay.admin" in it })
  }

  @Test fun `a plan sold one way pays at once, two ways ask how, and a switch says what it gives`() {
    val actions = Recorder()
    val chest = layout().plans(status(), actions)
    val basic = chest.tiles.first { "Basic" in it.name }
    val advanced = chest.tiles.first { "Advanced" in it.name }
    basic.click!!()
    advanced.click!!()
    assertEquals(listOf("pay month card", "methods advanced_month"), actions.calls)
    assertTrue(basic.name.startsWith("&6"), "the plan that runs is gold")
    assertTrue(chest.tiles.none { it.glint }, "only a year shines")
    val year = status(month.replace("\"id\":\"advanced_month\",\"tier\":\"advanced\",\"days\":30", "\"id\":\"advanced_year\",\"tier\":\"advanced\",\"days\":365"))
    assertTrue(layout().plans(year, Recorder()).tiles.single { it.item == "diamond" }.glint, "a year shines")
    assertEquals(listOf(12, 14), chest.tiles.filter { it.item != "arrow" }.map { it.slot }, "two plans either side of the middle")
    assertEquals(listOf(2, 3, 4, 5, 6), PanelLayout.centered(5))
    assertEquals(listOf(3, 5), PanelLayout.centered(2))
    assertEquals(listOf(4), PanelLayout.centered(1))
    assertTrue(advanced.lore.any { "+14%" in it } && advanced.lore.any { "304%" in it })
    // The default way comes first: Stars, since this license paid with them last.
    val methods = layout().methods(status(), status().plans[1], actions)
    assertEquals("&6Telegram Stars · 1200 ⭐", methods.at(11)!!.name)
    assertEquals("&aBy card · €19", methods.at(15)!!.name)
  }

  @Test fun `Russia and Belarus see Stars alone`() {
    val ru = status(month.replace("\"methods\":[\"stars\",\"card\"]", "\"methods\":[\"stars\"]").replace("\"eur\":19", "\"eur\":null").replace("\"eur\":7,", "\"eur\":null,"))
    val actions = Recorder()
    val chest = layout(code = "ru").plans(ru, actions)
    chest.tiles.filter { it.click != null && it.item != "arrow" }.forEach { it.click!!() }
    assertEquals(listOf("pay advanced_month stars"), actions.calls)
    assertTrue(chest.tiles.first { "Basic" in it.name }.lore.any { "не продаётся" in it })
    val topups = layout(code = "ru").topups(ru, actions)
    assertTrue(topups.tiles.filter { it.item != "arrow" }.all { tile -> tile.lore.none { "€" in it } })
  }

  @Test fun `top-ups go by card in one row and in Stars in the next, the default first`() {
    val actions = Recorder()
    val chest = layout().topups(status(), actions)
    chest.at(10)!!.click!!()
    chest.at(19)!!.click!!()
    assertEquals(listOf("topup stars 250", "topup card 7.5"), actions.calls)
    assertEquals("&a+94% to the limit", chest.at(10)!!.name)
    assertTrue(chest.at(19)!!.lore.any { "€7.50" in it })
  }

  @Test fun `plans read by tier and period, and prices as each language writes them`() {
    val en = layout()
    assertEquals("Advanced · year", en.planName("advanced_year"))
    assertEquals("Solo Basic · week", en.planName("solo_week"))
    assertEquals("Basic · 90 days", en.planName("custom", "basic", 90))
    assertEquals("€7.50", en.eur(7.5))
    assertEquals("7,50 €", layout(code = "ru").eur(7.5))
    assertEquals("19 €", layout(code = "de").eur(19.0))
    val named = LicenseStatus.Plan("offer_x", name = mapOf("en" to "Summer", "ru" to "Лето"))
    assertEquals("Лето", layout(code = "ru").planName(named))
  }

  @Test fun `an older backend lists nothing to buy, so the chest pays as the link command did`() {
    val actions = Recorder()
    val chest = layout().hosted(status("""{"billing":true,"license_id":"k","active":false}"""), "k", actions)
    chest.at(PanelLayout.PLANS)!!.click!!()
    assertEquals(listOf("legacy"), actions.calls)
    assertNull(chest.at(PanelLayout.RESTORE))
    assertNull(chest.at(PanelLayout.OPEN))
  }

  @Test fun `a trial shows its end, and a key of your own shows dollars`() {
    val trial = layout().hosted(status("""{"billing":true,"license_id":"k","active":true,"trial":"active","trial_ends_at":"2099-01-20T10:00:00Z","tier":"basic","quota":{"used_percent":40},"plans":[{"id":"month","tier":"basic","days":30,"eur":7,"stars":500}],"methods":["card","stars"]}"""), "k", Recorder())
    assertEquals("&6Allay · trial", trial.at(PanelLayout.HEADER)!!.name)
    assertTrue(trial.at(PanelLayout.HEADER)!!.lore.first().contains("20 January 2099"))
    assertEquals("&aChoose a plan", trial.at(PanelLayout.PLANS)!!.name)

    val config = Config(YamlConfig(YamlConfig.parse("provider:\n  mode: byok\n  byok:\n    api_key: \"sk-or-v1-0123456789abcdef0123456789a1b2\"")), "test")
    val byok = layout().byok(config.provider, PanelLayout.Spent(1.234, 12.5, 40), licensed = true, Recorder())
    val lines = layout().lines(byok)
    assertTrue(lines.any { "\$1.23" in it } && lines.any { "\$12.50" in it && "40 questions" in it })
    assertTrue(lines.none { "0123456789abcdef" in it }, "the key shows masked")
  }

  @Test fun `a self-hosted backend shows whether it answers, the plugin's limits, and Reload for those who may reload`() {
    val config = Config(YamlConfig(YamlConfig.parse("quota:\n  enabled: true\n  monthly_usd: 20\n  tiers:\n    default: 1\n    vip: 3\nmodels:\n  vip: openai/gpt-6")), "test")
    val actions = Recorder()
    val up = layout().selfHosted("https://mc.example/allay", "tok-0123456789abcdef", BackendHealth("7.0.0", false), config.models, config.quota, PanelLayout.Spent(3.21, 9.0, 12), reload = true, actions)
    val lines = layout().lines(up)
    assertTrue(lines.any { "version 7.0.0" in it })
    assertTrue(lines.any { "\$20.00" in it && "\$3.21" in it })
    assertTrue(lines.any { "vip" in it && "×3" in it })
    assertTrue(lines.any { "openai/gpt-6" in it })
    assertTrue(lines.none { "tok-0123456789abcdef" in it })
    up.at(PanelLayout.TOPUP)!!.click!!()
    up.at(PanelLayout.OPEN)!!.click!!()
    up.at(PanelLayout.RESTORE)!!.click!!()
    assertEquals(listOf("reload", "panel", "recover"), actions.calls)

    val down = layout(buyer = false).selfHosted("https://mc.example/allay", null, null, config.models, config.quota, PanelLayout.Spent(0.0, 0.0, 0), reload = false, Recorder())
    assertTrue(layout().lines(down).any { "Doesn’t answer" in it })
    assertNull(down.at(PanelLayout.TOPUP))
    assertNull(down.at(PanelLayout.RESTORE))
  }

  @Test fun `the pick goes into the address before the token, which stays in the fragment`() {
    assertEquals("https://allay.chat/panel/enter?plan=advanced_month#tok", PanelCommands.withQuery("https://allay.chat/panel/enter#tok", "plan" to "advanced_month"))
    assertEquals("https://allay.chat/panel/enter?a=1&topup=7.5#t", PanelCommands.withQuery("https://allay.chat/panel/enter?a=1#t", "topup" to "7.5"))
    assertEquals("https://x/y?open=restore", PanelCommands.withQuery("https://x/y", "open" to "restore"))
    assertEquals("https://x/y#t", PanelCommands.withQuery("https://x/y#t"))
    assertFailsWith<ApiErrorException> { PanelCommands.web("javascript:alert(1)") }
  }

  @Test fun `the backend calls send only what they need, the country's two letters, the role, the pick`() {
    val requests = mutableListOf<Request>()
    val bodies = mutableListOf<String>()
    val client = OkHttpClient.Builder().addInterceptor { chain ->
      val request = chain.request()
      requests += request
      bodies += request.body?.let { Buffer().also(it::writeTo).readUtf8() }.orEmpty()
      val answer = when (request.url.encodedPath) {
        "/api/v2/panel/link" -> """{"panel":"server","url":"https://allay.chat/panel/enter#tok","expires_at":"x","role":"full"}"""
        "/api/v2/license/stars" -> """{"url":"https://t.me/$/abc","stars":250,"renews":false}"""
        "/api/health" -> """{"name":"Allay","status":"ok","version":"7.0.0","billing":false}"""
        else -> month
      }
      Response.Builder().request(request).protocol(Http.HTTP_1_1).code(200).message("OK").body(answer.toResponseBody("application/json".toMediaType())).build()
    }.build()
    val folder = createTempDirectory("allay").toFile()
    val config = Config(YamlConfig(YamlConfig.parse("server:\n  url: \"https://allay.chat\"")), "test")
    val billing = Billing(client, config, License(folder))
    billing.status("ru")
    billing.status("Россия")
    assertEquals("https://allay.chat/api/v2/license?country=RU", requests[0].url.toString())
    assertEquals("https://allay.chat/api/v2/license", requests[1].url.toString())
    assertEquals("https://allay.chat/panel/enter#tok", billing.panelLink("uuid-1", full = false).url)
    assertEquals("""{"user_id":"uuid-1","role":"view"}""", bodies[2])
    billing.panelLink(null, full = true, recover = true)
    assertEquals("""{"role":"full","recover":true}""", bodies[3])
    assertEquals(250, billing.stars(topup = 250, locale = "de").stars)
    assertEquals("""{"topup":250,"locale":"de"}""", bodies[4])
    assertEquals("7.0.0", billing.health().version)
    folder.deleteRecursively()
  }
}
