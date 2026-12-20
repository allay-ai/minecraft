package chat.allay.core.menus

import chat.allay.core.tools.ToolServices
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import chat.allay.core.Allay
import chat.allay.core.Lang
import chat.allay.core.Permissions
import chat.allay.core.PlayerAudience
import chat.allay.core.Settings

/**
 * `/allay`: the player's Allay settings in one window, and nothing else. Toggles switch chat mode, its tip, and full
 * privacy; memory and “My data” open their own windows (dialogs). Admins get a bottom row: reload, the subscription's
 * status, and the payment link while nothing runs. The recipe, enchanting, and villager windows open from buttons in
 * answers, where Allay knows what they're for. [can] asks the platform for a permission each time one matters, and
 * each platform draws the chest with its own menu.
 */
class SettingsLayout(private val lang: Lang, private val version: String, private val can: (String) -> Boolean, private val actions: Actions) {
  /** What the window reads of the player and does for them. */
  interface Actions {
    fun settings(): Settings

    /** The player's time zone, like `Europe/Berlin`. */
    fun zone(): String

    /** The language Allay speaks to the player, by its own name, and whether they picked it themselves. */
    fun language(): Pair<String, Boolean>

    fun chat(on: Boolean)
    fun hints(on: Boolean)
    fun fullPrivacy(on: Boolean)
    fun memory()
    fun newSession()
    fun data()
    fun languages()
    fun zones()
    fun reload()
    fun status()

    /** Whether there's anything to pay for. */
    fun pays(): Boolean
    fun link()
  }

  val title: String get() = lang.text("menus.settings.title")

  fun chest(window: Chest.Controls): Chest {
    val settings = actions.settings()
    val tiles = mutableListOf(Chest.Tile(HEADER, "book", lang.text("menus.settings.header", "version" to version), lines("header_ask", "header_askall", "header_more")))
    val chatAllowed = can(Permissions.CHAT)
    tiles += toggle(CHAT, STATE_CHAT, "writable_book", "chat", settings.chat_mode, chatAllowed, lines("chat_what", "chat_prefixes")) {
      if (can(Permissions.CHAT)) {
        actions.chat(!actions.settings().chat_mode)
        changed(window)
      }
    }
    tiles += toggle(TIP, STATE_TIP, "lantern", "tip", settings.hints, chatAllowed, lines("tip_what")) {
      if (can(Permissions.CHAT)) {
        actions.hints(!actions.settings().hints)
        changed(window)
      }
    }

    val zone = actions.zone()
    val time = runCatching { ZonedDateTime.now(ZoneId.of(zone)).format(DateTimeFormatter.ofPattern("HH:mm")) }.getOrDefault("?")
    val (language, chosen) = actions.language()
    val how = lang.text(if (chosen) "menus.settings.language_chosen" else "menus.settings.language_auto")
    tiles += Chest.Tile(LANGUAGE, "globe_banner_pattern", lang.text("menus.settings.language"),
      listOf(lang.text("menus.settings.language_now", "language" to language, "how" to how), lang.text("menus.settings.language_click")), click = actions::languages)
    tiles += Chest.Tile(ZONE, "clock", lang.text("menus.settings.zone"),
      listOf(lang.text("menus.settings.zone_now", "zone" to zone, "time" to time), lang.text("menus.settings.zone_change")), click = actions::zones)

    if (can(Permissions.ASK)) {
      tiles += Chest.Tile(MEMORY, "knowledge_book", lang.text("menus.settings.memory"), lines("memory_click"), click = { asked(window, actions::memory) }, sound = false)
      // A fresh start can't be undone, so a plain click only explains how.
      tiles += Chest.Tile(NEW, "feather", lang.text("menus.settings.new"), lines("new_what", "new_confirm"), click = { asked(window, actions::newSession) }, sound = false, shift = true)
      tiles += toggle(PRIVATE, STATE_PRIVATE, "ender_eye", "private", settings.full_privacy, true, lines("private_what", "private_keeps")) {
        if (can(Permissions.ASK)) {
          actions.fullPrivacy(!actions.settings().full_privacy)
          changed(window)
        }
      }
      tiles += Chest.Tile(DATA, "shield", lang.text("menus.settings.data"), lines("data_what", "data_click"), click = { asked(window, actions::data) }, sound = false)
    }
    tiles += Chest.Tile(CLOSE, "barrier", lang.text("menus.close"), click = window::close)

    if (can(Permissions.RELOAD)) {
      tiles += Chest.Tile(RELOAD, "repeating_command_block", lang.text("menus.settings.reload"), lines("reload_what"), click = {
        if (can(Permissions.RELOAD)) {
          actions.reload()
          changed(window)
        }
      }, sound = false)
    }
    if (can(Permissions.ADMIN)) {
      tiles += Chest.Tile(STATUS, "gold_ingot", lang.text("menus.settings.status"), lines("status_what"), click = { admin(window, actions::status) }, sound = false)
      // Closed first: the link comes to chat, which an open window hides.
      if (actions.pays()) {
        tiles += Chest.Tile(LINK, "emerald", lang.text("menus.settings.link"), lines("link_what"), click = { if (actions.pays()) admin(window, actions::link) }, sound = false)
      }
    }
    return Chest(title, ROWS, tiles)
  }

  /** A setting and, under it, a pane that's green when it's on: the way the game's own toggles read at a glance. */
  private fun toggle(slot: Int, state: Int, item: String, key: String, on: Boolean, allowed: Boolean, about: List<String>, click: () -> Unit): List<Chest.Tile> {
    val status = lang.text(if (on) "menus.settings.state_on" else "menus.settings.state_off")
    val action = lang.text(if (allowed) "menus.settings.toggle" else "menus.settings.unavailable")
    return listOf(
      Chest.Tile(slot, item, lang.text("menus.settings.$key"), about + "" + status + action, glint = on, click = click, sound = false),
      Chest.Tile(state, if (on) "lime_stained_glass_pane" else "red_stained_glass_pane", status, click = click, sound = false),
    )
  }

  private fun lines(vararg keys: String) = keys.map { lang.text("menus.settings.$it") }

  /** What opens elsewhere for someone who may ask: the window closes first. */
  private fun asked(window: Chest.Controls, then: () -> Unit) {
    if (!can(Permissions.ASK)) return
    window.press()
    window.close()
    then()
  }

  private fun admin(window: Chest.Controls, then: () -> Unit) {
    if (!can(Permissions.ADMIN)) return
    window.press()
    window.close()
    then()
  }

  private fun changed(window: Chest.Controls) {
    window.press()
    window.draw()
  }

  companion object {
    /** Five rows: switches on the left, where and in which language in the middle, privacy on the right. */
    const val ROWS = 5
    const val HEADER = 4
    const val CHAT = 10
    const val TIP = 11
    const val STATE_CHAT = 19
    const val STATE_TIP = 20
    const val ZONE = 13
    const val LANGUAGE = 22
    const val PRIVATE = 16
    const val STATE_PRIVATE = 25
    const val MEMORY = 28
    const val NEW = 29
    const val DATA = 34
    const val CLOSE = 40
    // Admins' row around Close: reload on the left, the subscription and paying for it on the right.
    const val RELOAD = 38
    const val STATUS = 42
    const val LINK = 43

    /**
     * The window for [player], with what [allay] and [services] keep; [can] is the platform's permission check, and
     * [languages] and [zones] open the windows to pick from.
     */
    fun of(player: PlayerAudience, allay: Allay<*>, services: ToolServices, can: (String) -> Boolean, languages: () -> Unit, zones: () -> Unit): SettingsLayout =
      SettingsLayout(allay.locales.of(player), allay.platform.version, can, object : Actions {
        override fun settings() = services.settings.of(player.uuid)
        override fun zone() = services.zones.of(player.uuid)
        override fun language() = services.locales.explain(player).let { allay.languages.name(it.code) to (it.source == "chosen") }
        override fun chat(on: Boolean) { services.chat.set(player, on) }
        override fun hints(on: Boolean) { services.chat.hints(player, on) }
        override fun fullPrivacy(on: Boolean) { allay.privacy.setFull(player, on) }
        override fun memory() { allay.memory.open(player) }
        override fun newSession() { allay.memory.newSession(player) }
        override fun data() { allay.privacy.info(player) }
        override fun languages() { languages.invoke() }
        override fun zones() { zones.invoke() }
        override fun reload() { allay.reload(player) }
        override fun status() { allay.panel.open(player) }
        // Nothing to pay with a key of your own, a backend without billing, or a subscription that runs.
        override fun pays() = !allay.config.provider.byok && allay.watch?.status?.let { it.billing && it.active } != true
        override fun link() { allay.panel.open(player) }
      })
  }
}
