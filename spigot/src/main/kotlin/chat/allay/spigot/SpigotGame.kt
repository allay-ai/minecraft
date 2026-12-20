package chat.allay.spigot

import chat.allay.core.*
import chat.allay.spigot.automation.Automation
import chat.allay.spigot.automation.Building
import chat.allay.spigot.automation.Jobs
import chat.allay.spigot.menus.LanguageMenu
import chat.allay.spigot.menus.MenuListener
import chat.allay.spigot.menus.PanelMenu
import chat.allay.spigot.menus.SettingsMenu
import chat.allay.spigot.menus.ZoneMenu
import chat.allay.spigot.paper.PaperCatalog
import chat.allay.spigot.paper.PaperChat
import chat.allay.spigot.paper.PaperChunks
import chat.allay.spigot.tools.BrewingRecipes
import chat.allay.spigot.tools.Catalogs
import chat.allay.spigot.tools.Deaths
import chat.allay.spigot.tools.Drafts
import chat.allay.spigot.tools.Previews
import chat.allay.core.building.Blueprints
import chat.allay.spigot.tools.Features
import chat.allay.spigot.tools.Goals
import chat.allay.spigot.tools.Marks
import chat.allay.spigot.tools.ToolContext
import chat.allay.spigot.tools.Tools
import chat.allay.spigot.tools.Trails
import chat.allay.spigot.tools.WorldTools

import org.bukkit.plugin.java.JavaPlugin
import java.util.UUID

/** Allay's game side on Bukkit: the tools, goals, reminders, deaths, automation, marks, drafts, and the chest windows. */
class SpigotGame(private val plugin: JavaPlugin, private val allay: Allay<ToolContext>) : Allay.Game<ToolContext> {
  private val server get() = plugin.server
  private val locales = allay.locales
  private val goals = Goals(plugin, locales, allay.data) { allay.config.tools.maxGoals }
  private val deaths = Deaths(allay.data) { allay.consented.has(it) }
  private val automation = Automation(plugin, allay.platform, locales, { allay.config }, { allay.service }, { allay.clicks }, { allay.quota }, allay.scope)
  private val menus = MenuListener(plugin)
  private var placeholders: AutoCloseable? = null
  private var plan: AutoCloseable? = null
  private var stats: AutoCloseable? = null
  private val worldApi = WorldApiLink(plugin, allay.usage.book)

  private val features = Features(
    plugin = plugin,
    locales = locales,
    reminders = allay.reminders,
    goals = goals,
    books = allay.books,
    deaths = deaths,
    data = allay.data,
    consented = { allay.consented.has(it) },
    zones = allay.zones,
    settings = allay.settings,
    chat = allay.chat,
    serverId = allay.serverId,
    config = { allay.config },
    structureRadius = { allay.config.tools.structureRadius },
    biomeRadius = { allay.config.tools.biomeRadius },
    villagerRadius = { allay.config.tools.villagerRadius },
    automation = automation,
    platform = allay.platform,
    expansions = allay.expansions,
    names = { allay.namesOrNull },
    clicks = { allay.clicks },
  )

  init {
    automation.catalog = { Catalogs.build(features.expansions, features.names()) }
  }

  override fun tools() = Tools.all()

  override fun names(locale: String) = Catalogs.names(locale)
  override fun itemName(id: String, locale: String?) = Catalogs.build(features.expansions, features.names()).label(id, locale)
  override fun context(run: Run) = ToolContext(run.sender, features, run.buttons, run.task, run.others)
  override val buttons = GameClicks(plugin, features)
  override fun effects(config: Config): Effects = BukkitEffects(plugin, config)
  override val software: String get() = server.name
  override val gameVersion: String get() = WorldTools.version(server.bukkitVersion)
  @Suppress("DEPRECATION")
  override val dataVersion: Int? get() = runCatching { server.unsafe.dataVersion }.getOrNull()
  override val loader = "spigot"
  // server-ip is usually empty: the game listens everywhere, and only the owner knows the name players type.
  override val address: String? get() = server.ip.trim().takeIf { it.isNotEmpty() && it != "0.0.0.0" }
  override val port: Int get() = server.port
  override val tasks get() = automation.book
  override val agents get() = automation.agents

  /** Several may be out at once; one `/allay cancel` hides them all. */
  override val shown = Handler.Shown { audience ->
    val player = audience.player
    val trail = Trails.stop(player)
    val marks = Marks.clear(player)
    val draft = Drafts.clear(player) or Previews.clear(player)
    when {
      // Agents say themselves that they stopped.
      automation.cancel(player) -> Handler.Hidden.AGENTS
      draft -> Handler.Hidden.DRAFT
      marks -> Handler.Hidden.MARKS
      trail -> Handler.Hidden.TRAIL
      else -> Handler.Hidden.NOTHING
    }
  }

  override fun loaded(player: UUID, state: PlayerState) = goals.loaded(player, state)

  /** On the server thread, where boss bars live. */
  override fun forget(player: UUID) {
    deaths.forget(player)
    goals.forget(player)
  }

  override fun stopAgents(player: PlayerAudience) = automation.cancel(player.player)

  override fun settings(player: PlayerAudience) {
    val bukkit = player.player
    SettingsMenu(bukkit, locales.of(bukkit), features, allay.memory, allay.privacy, allay.platform.version, allay.languages, SettingsMenu.Admin(
      reload = { allay.reload(player) },
      status = { allay.panel.open(player) },
      // Nothing to pay with a key of your own, a backend without billing, or a subscription that runs.
      pay = { !allay.config.provider.byok && allay.watch?.status?.let { it.billing && it.active } != true },
      link = { allay.panel.open(player) },
    ), { languages(player) }, { zones(player) }).open()
  }

  override fun chest(player: PlayerAudience, chest: Chest?) {
    val bukkit = player.player
    if (chest == null) {
      if (bukkit.openInventory.topInventory.holder is PanelMenu) bukkit.closeInventory()
    } else {
      PanelMenu(bukkit, chest).open()
    }
  }

  /** The time zones to pick from, back to the settings after. */
  private fun zones(player: PlayerAudience): Unit = ZoneMenu(player.player, ZoneLayout.of(player, locales, features.zones) { settings(player) }).open()

  override fun languages(player: PlayerAudience): Unit = LanguageMenu(player.player, LanguageLayout.of(player, locales, allay.languages) { settings(player) }).open()

  override fun start() {
    BrewingRecipes.bind(features)
    val expansions = Expansions(plugin, plugin.logger)
    listOf(goals, deaths, menus, Marks, Drafts, Previews, automation, automation.picking, Jobs, Events(allay), expansions, Catalogs.Changes).forEach { server.pluginManager.registerEvents(it, plugin) }
    if (Catalogs.paper) server.pluginManager.registerEvents(PaperCatalog.reloads(Catalogs::reloaded), plugin)
    if (Events.paperChat) server.pluginManager.registerEvents(PaperChat.lines { player, text, readers -> allay.history.chat(player.audience, text, readers) }, plugin)
    if (Events.paperChat) server.pluginManager.registerEvents(PaperChunks.sent(Previews::chunkSent), plugin)
    Drafts.start(plugin, locales)
    Previews.start(plugin, locales, Blueprints({ allay.config.building.keepMinutes * 60_000L }))
    Building.plugin = plugin
    Jobs.automation = automation
    automation.start()
    goals.start()
    // Allay loads at STARTUP, before PlaceholderAPI and Plan; by the first tick every plugin is on.
    server.scheduler.runTask(plugin, Runnable {
      if (Placeholders.available) placeholders = Placeholders.register(plugin, allay.settings, goals, locales) { allay.handler }
      if (Plan.available) plan = Plan.register(plugin, Plan.Sources(allay.settings, goals, allay.reminders, locales, allay.license, { allay.config }, { allay.watch?.status }, allay.usage.book))
      worldApi.connect()
      // config.yml is read only after start(), so bStats waits for the first tick too.
      stats = Stats.start(plugin, { allay.config }, allay.usage.tally)
      expansions.scanAll()
    })
  }

  override fun stop() {
    BrewingRecipes.bind(null)
    Catalogs.reloaded()
    placeholders?.close()
    plan?.close()
    stats?.close()
    worldApi.disconnect()
    automation.stop()
    server.onlinePlayers.forEach { goals.save(it.uniqueId) }
    goals.stop()
    menus.stop()
    Marks.clearAll()
    Drafts.stop()
    Previews.stop()
  }
}