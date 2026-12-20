package chat.allay.modcore

import chat.allay.core.*
import chat.allay.core.building.Blueprints
import chat.allay.modcore.automation.Automation
import chat.allay.modcore.menus.Menu
import chat.allay.modcore.menus.Menus
import chat.allay.modcore.menus.PanelMenu
import chat.allay.modcore.tools.BrewingRecipes
import chat.allay.modcore.tools.Catalogs
import chat.allay.modcore.tools.Deaths
import chat.allay.modcore.tools.Drafts
import chat.allay.modcore.tools.Features
import chat.allay.modcore.tools.Goals
import chat.allay.modcore.tools.Marks
import chat.allay.modcore.tools.Previews
import chat.allay.modcore.tools.ToolContext
import chat.allay.modcore.tools.Tools
import chat.allay.modcore.tools.Trails

import net.minecraft.SharedConstants
import java.util.UUID
import chat.allay.core.menus.Chest
import chat.allay.modcore.integrations.Placeholders

/** Allay's game side in the mods, on any loader: the tools, goals, reminders, deaths, automation, marks, and the windows. */
class ModGame(val platform: ModPlatform, val allay: Allay<ToolContext>) : Allay.Game<ToolContext> {
  private val server get() = platform.server
  private val locales = allay.locales
  val goals = Goals(platform.scheduler, locales, allay.data) { allay.config.tools.maxGoals }
  private val deaths = Deaths(allay.data) { allay.consented.has(it) }
  private val automation = Automation(platform, locales, { allay.config }, { allay.service }, { allay.clicks }, { allay.quota }, allay.scope)
  private var placeholders: AutoCloseable? = null
  private var integrations: List<AutoCloseable> = emptyList()

  val features = Features(
    mod = platform,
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
    expansions = allay.expansions,
    names = { allay.namesOrNull },
    clicks = { allay.clicks },
  )

  init {
    automation.catalog = { Catalogs.build(server, features.expansions, features.names()) }
  }

  override fun tools() = Tools.all()
  override fun context(run: Run) = ToolContext(run.audience, features, run.buttons, run.task, run.others)
  override val buttons = GameClicks(features)
  override fun effects(config: Config): Effects = ModEffects(platform.log, config)
  override val software: String get() = Mod.loader.software
  override val gameVersion: String get() = SharedConstants.getCurrentVersion().name()
  override val dataVersion: Int? get() = SharedConstants.getCurrentVersion().dataVersion().version()
  override val loader: String get() = Mod.loader.id
  // A singleplayer world, opened to LAN or not, runs on the player's own game.
  override val side: String get() = if (server.isDedicatedServer) "server" else "integrated"
  override val address: String? get() = server.localIp?.trim()?.takeIf { server.isDedicatedServer && it.isNotEmpty() && it != "0.0.0.0" }
  override val port: Int? get() = server.port.takeIf { server.isDedicatedServer && it > 0 }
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

  override fun names(locale: String) = Catalogs.names(locale)
  override fun itemName(id: String, locale: String?) = Catalogs.build(server, features.expansions, features.names()).label(id, locale)

  /** On the server thread, where boss bars live. */
  override fun forget(player: UUID) {
    deaths.forget(player)
    goals.forget(player)
  }

  override fun stopAgents(player: PlayerAudience) = automation.cancel(player.player)

  override fun chest(player: PlayerAudience, chest: Chest?) {
    val game = player.player
    if (chest == null) {
      if ((game.containerMenu as? Menu.View)?.menu is PanelMenu) game.closeContainer()
    } else {
      PanelMenu(game, chest).open()
    }
  }

  override fun settings(player: PlayerAudience): Unit =
    Menus.settings(player, allay, features, { languages(player) }) { Menus.zones(player, allay, features) { settings(player) } }

  override fun languages(player: PlayerAudience): Unit = Menus.languages(player, allay) { settings(player) }

  override fun start() {
    BrewingRecipes.bind(features)
    Expansions.discover(platform.log)
    Menu.start()
    Marks.start()
    Drafts.start(platform.scheduler, locales)
    Previews.start(platform.scheduler, locales, Blueprints({ allay.config.building.keepMinutes * 60_000L }))
    deaths.start()
    automation.start()
    goals.start(server)
    Hooks.left += { Trails.stop(it) }
    if (Placeholders.available) placeholders = Placeholders.register(allay.settings, goals, locales) { allay.handler }
    integrations = Mod.loader.integrations(this)
  }

  override fun stop() {
    BrewingRecipes.bind(null)
    // The catalog holds this server's recipes; a singleplayer game starts the next world's server with its own.
    Catalogs.clear()
    placeholders?.close()
    integrations.forEach { it.close() }
    automation.stop()
    server.playerList.players.forEach { goals.store.save(it.uuid) }
    goals.stop()
    Marks.clearAll()
    Drafts.stop()
    Previews.stop()
    Trails.clearAll()
  }
}
