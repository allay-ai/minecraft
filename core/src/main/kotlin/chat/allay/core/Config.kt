package chat.allay.core

import chat.allay.core.building.BuildTiers
import chat.allay.core.tasks.Kind
import chat.allay.core.tools.BUILD_TOOLS
import chat.allay.core.tools.EXPERIMENTAL_TOOLS
import chat.allay.core.tools.GameNames
import chat.allay.core.tools.OPERATOR_TOOLS
import chat.allay.core.tools.TimeZones
import chat.allay.core.tools.TrailBar
import chat.allay.core.tools.TrailClock

import java.time.ZoneId
import chat.allay.core.billing.ModelTiers
import chat.allay.core.billing.QuotaSettings

/**
 * Settings from `config.yml`. Every key has a default; texts live in `lang/`, so the message keys of 2.3 configs are ignored.
 * Sounds and particles stay names here: what a name means is up to the platform.
 */
class Config(private val config: YamlConfig, private val pluginVersion: String, private val loader: String = "spigot") {
  val server = Server() ; inner class Server {
    val url = config.string("server.url", "https://allay.chat")
    /** A self-hosted backend's `PLUGIN_TOKEN` (since 6.0); empty for a hosted one, which knows the server by its license. */
    val token = config.string("server.token", "").trim()
    /** Where players join, like `mc.example.com`, for the backend's admin panel (since 6.4); empty: the game's `server-ip`, if set. */
    val address = config.string("server.address", "").trim()
    /** The server's name in the backend's admin panel, like `Moonlands` (since 6.5); unique on the backend. Empty: its random id. */
    val name = config.string("server.name", "").trim()
    /** What the operator wrote about the server for the model (since 6.20); empty sends nothing. */
    val about = config.string("server.about", "").trim()
  }

  /** Who pays for the model: the backend's key with a subscription (hosted), or the server's own key (byok). */
  val provider = Provider() ; inner class Provider {
    /** Anything but `byok` is hosted, so a typo never sends a key nobody meant to send. */
    val mode = if (config.string("provider.mode", HOSTED).trim().equals(BYOK, ignoreCase = true)) BYOK else HOSTED
    val byok get() = mode == BYOK
    val baseUrl = config.string("provider.byok.base_url", "https://openrouter.ai/api/v1").trim().trimEnd('/')
    val apiKey = config.string("provider.byok.api_key", "").trim()
    val model = config.string("provider.byok.model", "").trim()
    /** Empty: runs get no web search. */
    val searchModel = config.string("provider.byok.search_model", "").trim()
    /** A key from before 5.0, sent as is through `http.custom_headers`; the backend reads it as BYOK on OpenRouter. */
    val legacyKey: String? get() = http.customHeaders.entries.firstOrNull { it.key.equals("X-OpenRouter-Token", ignoreCase = true) }?.value?.trim()?.takeIf { it.isNotEmpty() }
  }

  val http = Http() ; inner class Http {
    val callTimeout = config.int("http.call_timeout", 300).toLong()
    val connectTimeout = config.int("http.connect_timeout", 10).toLong()
    val readTimeout = config.int("http.read_timeout", 300).toLong()
    val writeTimeout = config.int("http.write_timeout", 10).toLong()
    val maxIdleConnections = config.int("http.max_idle_connections", 5)
    val keepAliveDuration = config.int("http.keep_alive_duration", 300).toLong()
    val maxRequestsPerHost = config.int("http.max_requests_per_host", 5)
    val followRedirects = config.boolean("http.follow_redirects", true)
    val retryOnConnectionFailure = config.boolean("http.retry_on_connection_failure", true)
    val compressionEnabled = config.boolean("http.compression_enabled", true)
    val logging = config.boolean("http.logging", false)
    // Configs before 2.4 pinned an old version here; the plugin's own version wins now.
    val userAgent = userAgent(loader, pluginVersion)
    val toolTimeout = config.int("http.tool_timeout", 10).toLong()
    /** How long a question waits for a backend it lost before the player hears it's unreachable. */
    val reconnectSeconds = config.int("http.reconnect_seconds", 240).coerceIn(30, 600).toLong()
    /** Silence on an open stream for this long counts as a dropped connection; the backend pings every 15 s. */
    val streamIdleSeconds = config.int("http.stream_idle_seconds", 60).coerceIn(20, 600).toLong()
    val customHeaders = config.section("http.custom_headers")
      .let { section -> section?.keys?.associateWith { section.string(it) } }.orEmpty()
      .filterKeys { !it.equals("X-Plugin-Version", ignoreCase = true) }
  }

  /** Whether and where Allay looks for a newer release (since 6.39). */
  val releases = Releases() ; inner class Releases {
    val check = config.boolean("releases.check", true)
    val url = config.string("releases.url", Updates.LATEST).trim().ifEmpty { Updates.LATEST }
  }

  val ui = UI() ; inner class UI {
    val actionBarEnabled = config.boolean("ui.action_bar.enabled", true)
    val spinnerFrames = config.string("ui.action_bar.spinner", "·✢✳✶✻✽")
    val frameMillis = config.int("ui.action_bar.frame_millis", 120).toLong().coerceAtLeast(50)
    val verbSeconds = config.int("ui.action_bar.verb_seconds", 3).toLong()
    val toolLines = config.boolean("ui.tool_lines.enabled", true)

    val particlesEnabled = config.boolean("ui.particles.enabled", true)
    /** The particle's name as the config spells it; null means the default. */
    val particleType = config.string("ui.particles.type")
    val particleCount = config.int("ui.particles.count", 3)
    val particleHeightOffset = config.double("ui.particles.height_offset", 2.0)
    val particleAnimationInterval = config.int("ui.particles.animation_interval", 250).toLong()

    val chatStatusEnabled = config.boolean("ui.chat_status.enabled", false)
    val bookAuthor = config.string("ui.book_author", "Allay")
    /** “What's new” after an update for players with `allay.notify.updates`; the log's line stays. */
    val whatsNew = config.boolean("ui.whats_new", true)
    /** How often an admin may see the hint under answers that the limit is 80% used or more; 0 never shows it. */
    val quotaTipMinutes = config.int("ui.quota_tip_minutes", 60).coerceAtLeast(0)

    val soundsEnabled = config.boolean("ui.sounds.enabled", true)
    val successSound = sound("success", 1.0, 1.0)
    val errorSound = sound("error", 1.0, 0.9)
    val thinkingSound = sound("thinking", 1.0, 1.0)
    /** How far each sound's pitch may move up or down, so repeated answers don't sound mechanical. */
    val pitchVariation = config.double("ui.sounds.pitch_variation", 0.1).toFloat().coerceIn(0f, 1f)
    /** Everyone who reads a public answer hears a quiet success sound. */
    val publicAnswerSound = config.boolean("ui.sounds.public_answer", true)

    private fun sound(name: String, volume: Double, pitch: Double) = Sound(
      key = "ui.sounds.${name}_sound",
      name = config.string("ui.sounds.${name}_sound"),
      volume = config.double("ui.sounds.${name}_volume", volume).toFloat(),
      pitch = config.double("ui.sounds.${name}_pitch", pitch).toFloat(),
    )
  }

  /** A sound by the name the config gives under [key]; a null [name] means the platform's default. */
  class Sound(val key: String, val name: String?, val volume: Float, val pitch: Float)

  val tools = Tools() ; inner class Tools {
    private val switches = config.section("tools.enabled")
    private val operator = config.section("tools.operator")
    val structureRadius = config.int("tools.locate_structure_radius", 64).coerceIn(1, 128)
    val maxReminders = config.int("tools.reminders.max_pending", 10).coerceIn(1, 100)
    val maxGoals = config.int("tools.goals.max_per_player", 5).coerceIn(1, 20)
    /** The longest trail `point_to` may draw, and the longest its trail lasts when the model names no length. */
    val trailMaxSeconds = config.int("tools.point_to.max_seconds", 720).coerceIn(10, 3600)
    /** A trail to a spot nobody named a length for goes out once the player hasn't got closer for this long. */
    val trailIdleSeconds = config.int("tools.point_to.idle_seconds", 60).coerceIn(10, trailMaxSeconds)
    /** The clock of a trail to a spot: [seconds] when the model named them, else while the player gets closer. */
    fun trailClock(seconds: Int?): TrailClock = seconds?.let(TrailClock::fixed) ?: TrailClock.walking(trailIdleSeconds, trailMaxSeconds)
    /** The clock of a way button's trail: the player pressed it to walk there, so no cap, however far home is. */
    fun wayClock(): TrailClock = TrailClock.untimed(trailIdleSeconds)
    /** A trail to another player when nobody names a length, also for their way buttons: they move, so it lasts longer. */
    val followSeconds = config.int("tools.point_to.follow_seconds", 180).coerceIn(1, trailMaxSeconds)
    /**
     * Where a trail shows the way besides its particles ([chat.allay.core.tools.TrailBar]): `boss_bar`, `action_bar`,
     * `both`, or `off`. Before 6.23 only `action_bar: false` said anything, so that alone still turns the bars off.
     */
    private val trailBars = config.get("tools.point_to.bar")?.toString()?.trim()?.lowercase()
      ?: if (config.get("tools.point_to.action_bar") == false) "off" else "boss_bar"
    val trailBossBar = trailBars == "boss_bar" || trailBars == "both"
    val trailActionBar = trailBars == "action_bar" || trailBars == "both"
    /** The boss bar's color when the model names none. */
    val trailColor = config.string("tools.point_to.bar_color", "blue").trim().lowercase().takeIf { it in TrailBar.COLORS } ?: "blue"
    val biomeRadius = config.int("tools.locate_biome_radius", 2048).coerceIn(64, 6400)
    /** `show_marks`: how many at once, how far from the player, and how long they stay when nobody says, and at most. */
    val maxMarks = config.int("tools.show_marks.max_marks", 64).coerceIn(1, 64)
    val marksRadius = config.int("tools.show_marks.radius", 48).coerceIn(8, 128)
    val marksMaxSeconds = config.int("tools.show_marks.max_seconds", 600).coerceIn(10, 3600)
    val marksSeconds = config.int("tools.show_marks.default_seconds", 30).coerceIn(1, marksMaxSeconds)
    val villagerRadius = config.int("tools.villager_radius", 32).coerceIn(8, 64)
    /** Plugins `get_server` and `search_commands` leave out, by name, in any case. */
    val hiddenPlugins = config.strings("tools.server.hidden_plugins").map(String::lowercase).toSet()

    /**
     * Missing keys mean on: an old config gets every tool, except the experimental ones in [EXPERIMENTAL_TOOLS], which
     * stay off until a server turns them on. Operator tools also need `tools.operator.enabled`.
     */
    fun enabled(name: String) = if (name in BUILD_TOOLS && !config.boolean("building.enabled", false)) {
      // Builds are off until the owner turns them on: without them, their tools cost no tokens.
      false
    } else if (name in OPERATOR_TOOLS) {
      (operator?.boolean("enabled", true) ?: true) && (operator?.boolean(name, true) ?: true)
    } else {
      switches?.boolean(name, name !in EXPERIMENTAL_TOOLS) ?: (name !in EXPERIMENTAL_TOOLS)
    }
  }

  /** Which commands are private messages, for `chat_history`, and the one Allay sends them with (since 6.38). */
  val chatHistory = ChatHistorySettings() ; inner class ChatHistorySettings {
    // The bundled lists when the file has none; an empty list keeps such messages out.
    val privateCommands = config.strings("tools.chat_history.private_commands").map(String::lowercase).toSet()
    val replyCommands = config.strings("tools.chat_history.reply_commands").map(String::lowercase).toSet()
    val whisperCommand = config.string("tools.chat_history.whisper_command", "msg").trim().removePrefix("/").ifEmpty { "msg" }
  }

  /**
   * Automation agents: background agents that sort chests, smelt, brew, and craft for a player near their base.
   * Off as a whole with `automation.enabled`, or one kind at a time; permissions narrow it further.
   */
  val automation = Automation() ; inner class Automation {
    val enabled = config.boolean("automation.enabled", true)
    fun on(kind: Kind) = enabled && config.boolean("automation.${kind.wire}.enabled", true)
    /** Agents one player may run at once, sub-agents included. */
    val maxTasks = config.int("automation.max_tasks", 2).coerceIn(1, 8)
    val maxMinutes = config.int("automation.max_minutes", 30).coerceIn(1, 240)
    /** Wakes one agent may use: each is a request to the model, so this bounds what a task costs. */
    val maxWakes = config.int("automation.max_wakes", 40).coerceIn(2, 200)
    val maxWaitSeconds = config.int("automation.max_wait_seconds", 600).coerceIn(10, 3600)
    /** How often an agent waiting for items tells its player it still waits. */
    val remindMinutes = config.int("automation.remind_minutes", 10).coerceIn(1, 120)
    /** How long an agent waits for items, or for a lost backend, before it gives up. */
    val parkHours = config.int("automation.park_hours", 24).coerceIn(1, 168)
    /** How far from the player furnaces, brewing stands, crafting tables, and chests to take from may be. */
    val radius = config.int("automation.radius", 32).coerceIn(4, 52)
    /** An agent pauses while its player is farther than this from where it started, or in another dimension. */
    val pauseDistance = config.int("automation.pause_distance", 64).coerceIn(8, 256)
    /** A furnace, stand, or crafting table counts only when no opaque full block stands between it and the player's eyes; glass and leaves don't hide it. */
    val lineOfSight = config.boolean("automation.line_of_sight", true)
    /** “Sort all”: chests reached from the picked ones across gaps of up to this many blocks, at most [maxChests]. */
    val chestGap = config.int("automation.chests.gap", 6).coerceIn(1, 16)
    val maxChests = config.int("automation.chests.max", 64).coerceIn(1, 256)
    val undoMinutes = config.int("automation.chests.undo_minutes", 5).coerceIn(1, 60)
  }

  /** Builds from Allay's catalog: the preview and building from the player's blocks (since 6.37). */
  val building = Building() ; inner class Building {
    val enabled = config.boolean("building.enabled", false)
    val tiers = BuildTiers.parse(config)
    /** The longest a downloaded build stays in memory after its last use. */
    val keepMinutes = config.int("building.keep_minutes", 30).coerceIn(1, 240)
  }

  /** Other plugins' and mods' expansions (`chat.allay.expansion`): their tools, items, and prompt lines. */
  val expansions = Expansions() ; inner class Expansions {
    val enabled = config.boolean("expansions.enabled", true)
    /** Expansions left out by id, like `mana`. */
    val disabled = config.strings("expansions.disabled").map(String::lowercase).toSet()
  }

  /** What `search_items` and the recipe tools find things by. */
  val catalog = Catalog() ; inner class Catalog {
    /** The game's languages whose names Allay downloads once per game version from Mojang, beside English. */
    val languages = config.strings("catalog.languages").map(GameNames::code).ifEmpty { DEFAULT_LANGUAGES }
    /** false: no downloads; names in other languages come only from mods, plugins, and expansions. */
    val download = config.boolean("catalog.download", true)
  }

  /** Spending limits for the server and its players, whoever pays; see [QuotaSettings]. */
  val quota = QuotaSettings.parse(config)

  /** A model per tier of players; see [ModelTiers]. */
  val models = ModelTiers.parse(config)

  val privacy = Privacy() ; inner class Privacy {
    /** Ask each player to agree before their first question; the backend keeps the answer (since 6.1). */
    val consent = config.boolean("privacy.consent", true)
    /**
     * Whether the age question and the notice come before a first question. Always on a hosted backend (no
     * `server.token`): allay.chat answers only players who agreed, so [consent] counts only for a backend of your own.
     */
    val asks get() = consent || server.token.isEmpty()
    /** The page the question links to; empty means allay.chat's policy, or none with a backend of your own. */
    val policyUrl = config.string("privacy.policy_url", "").trim().ifEmpty { if (server.token.isEmpty()) POLICY_URL else "" }
  }

  val askall = AskAll() ; inner class AskAll {
    val cooldownSeconds = config.int("askall.cooldown_seconds", 30).toLong().coerceAtLeast(0)
  }

  val time = Time() ; inner class Time {
    /** `auto` (the default) is the server machine's own zone: players who never named theirs most likely live near it. */
    val zone = config.string("time.zone", "auto").trim().let { zone ->
      if (zone.isEmpty() || zone.equals("auto", ignoreCase = true)) ZoneId.systemDefault().id else zone.takeIf { TimeZones.parse(it) != null } ?: "UTC"
    }
  }

  /** bStats on Paper and Spigot, read when the plugin starts; the mods have none. */
  val metrics = config.boolean("metrics", true)

  val blockedCommands: Set<String> = config.strings("blocked_commands").map(String::lowercase).toSet()

  class Locales(val default: String, val sources: List<String>, val countries: Map<String, List<String>>)

  val locales = Locales(
    default = config.string("locales.default", "en"),
    sources = config.strings("locales.sources").map(String::lowercase).ifEmpty { listOf("ip", "client") },
    countries = config.section("locales.countries")?.let { section -> section.keys.associateWith(section::strings) }
      ?: DEFAULT_COUNTRIES,
  )

  /** [enabled] as written; [lookups] says whether countries are looked up, always on a hosted backend, for the age question. */
  inner class GeoIp(val enabled: Boolean, val url: String, val refreshDays: Int) {
    val lookups get() = enabled || server.token.isEmpty()
  }

  val geoIp = GeoIp(
    enabled = config.boolean("geoip.enabled", true),
    url = config.string("geoip.url", "https://download.db-ip.com/free/dbip-country-lite-{year}-{month}.mmdb.gz"),
    refreshDays = config.int("geoip.refresh_days", 30),
  )

  companion object {
    /** The User-Agent of backend calls: the loader by name, the plugin on Bukkit and a mod on Fabric and NeoForge. */
    fun userAgent(loader: String, version: String): String = when (loader) {
      "fabric" -> "Allay-Fabric/$version (Minecraft Mod)"
      "neoforge" -> "Allay-NeoForge/$version (Minecraft Mod)"
      else -> "Allay-Spigot/$version (Minecraft Plugin)"
    }

    const val HOSTED = "hosted"
    const val BYOK = "byok"
    const val POLICY_URL = "https://allay.chat/privacy/"
    /** The game's languages of the players Allay speaks to in its own: Russian, German, Spanish, Portuguese. */
    val DEFAULT_LANGUAGES = listOf("ru_ru", "de_de", "es_es", "es_mx", "pt_br", "pt_pt")

    private val DEFAULT_COUNTRIES = mapOf(
      "ru" to listOf("RU", "BY", "KZ", "KG", "TJ", "UZ", "AM", "AZ", "MD", "GE", "TM"),
      "es" to listOf("ES", "MX", "AR", "CO", "CL", "PE", "VE", "EC", "GT", "CU", "BO", "DO", "HN", "PY", "SV", "NI", "CR", "PA", "UY", "PR", "GQ"),
      "pt" to listOf("BR", "PT", "AO", "MZ", "CV", "GW", "ST", "TL"),
      "de" to listOf("DE", "AT", "CH", "LI", "LU"),
    )
  }
}
