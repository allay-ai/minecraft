package chat.allay.core.menus

import chat.allay.core.tools.TimeZones
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import chat.allay.core.Lang
import chat.allay.core.Locales
import chat.allay.core.PlayerAudience

/**
 * The player's time zone, picked as the language is: the zones of a country with the time there now, the country they
 * play from first, Automatic for their country's main zone, and every other country a page away. The JDK names the
 * countries and the zones in the player's language. Each platform draws the chest with its own menu.
 */
class ZoneLayout(private val actions: Actions) {
  /** What the window reads of the player and does for them. */
  interface Actions {
    /** The player's language now, for the window's own texts. */
    fun lang(): Lang

    /** The same language, for the JDK's names of countries and zones. */
    fun locale(): Locale

    /** The zone the player named, or null when Allay picks. */
    fun chosen(): String?

    /** The country the player plays from, like `DE`, when GeoIP knows it. */
    fun country(): String?

    fun pick(zone: String)

    /** Back to the zone of the player's country. */
    fun automatic()

    /** Back to the settings. */
    fun back()
  }

  /** The country whose zones show, or null while the countries do. */
  private var country: String? = actions.country()?.uppercase()?.takeIf { TimeZones.zonesOf(it).isNotEmpty() }
  private var page = 0

  val title: String get() = actions.lang().text("menus.zone.title")

  private fun entries(): List<String> = country?.let { code ->
    // The main zone first, then east to west as the clock goes.
    TimeZones.zonesOf(code).let { all -> listOf(all.first()) + all.drop(1).sortedBy { ZoneId.of(it).rules.getOffset(Instant.now()) }.reversed() }
  } ?: TimeZones.countries(actions.locale())

  private val pages get() = maxOf(1, (entries().size + SLOTS - 1) / SLOTS)

  fun chest(window: Chest.Controls): Chest {
    val lang = actions.lang()
    val locale = actions.locale()
    val chosen = actions.chosen()
    val tiles = mutableListOf<Chest.Tile>()
    entries().drop(page * SLOTS).take(SLOTS).forEachIndexed { slot, entry ->
      tiles += if (country != null) {
        val label = TimeZones.label(entry, locale)
        val lore = listOf("&f" + label.name, lang.text("menus.zone.zone_lore", "offset" to label.offset, "time" to label.time), "&8$entry", "",
          lang.text(if (entry == chosen) "menus.zone.current" else "menus.zone.pick"))
        Chest.Tile(slot, "clock", "&e" + label.city, lore, glint = entry == chosen, click = { picked(slot, window) }, sound = false)
      } else {
        val count = TimeZones.zonesOf(entry).size
        Chest.Tile(slot, "map", "&e" + TimeZones.countryName(entry, locale), listOf(lang.text("menus.zone.country_lore", "count" to count), "&8$entry"),
          click = { picked(slot, window) }, sound = false)
      }
    }
    val pages = pages
    val position = listOf(lang.text("menus.zone.page", "page" to page + 1, "pages" to pages))
    if (page > 0) tiles += Chest.Tile(PREV, "arrow", lang.text("menus.zone.prev"), position, click = { turn(-1, window) }, sound = false)
    if (page < pages - 1) tiles += Chest.Tile(NEXT, "arrow", lang.text("menus.zone.next"), position, click = { turn(1, window) }, sound = false)
    val automatic = actions.country()?.let(TimeZones::zoneOf)
    tiles += Chest.Tile(AUTO, "compass", lang.text("menus.zone.auto"), listOfNotNull(automatic?.let { lang.text("menus.zone.auto_what", "zone" to it) }, "",
      lang.text(if (chosen == null) "menus.zone.current" else "menus.zone.pick")), glint = chosen == null, click = { automatic(window) }, sound = false)
    country?.let { code ->
      tiles += Chest.Tile(OTHER, "filled_map", lang.text("menus.zone.other"), listOf(lang.text("menus.zone.other_what", "country" to TimeZones.countryName(code, locale))),
        click = { countries(window) }, sound = false)
    }
    tiles += Chest.Tile(BACK, "barrier", lang.text("menus.back"), click = actions::back)
    return Chest(title, ROWS, tiles)
  }

  private fun automatic(window: Chest.Controls) {
    actions.automatic()
    window.press()
    actions.back()
  }

  private fun countries(window: Chest.Controls) {
    if (country == null) return
    window.press()
    country = null
    page = 0
    window.draw()
  }

  private fun turn(by: Int, window: Chest.Controls) {
    if (page + by !in 0 until pages) return
    window.press()
    page += by
    window.draw()
  }

  private fun picked(slot: Int, window: Chest.Controls) {
    val entry = entries().getOrNull(page * SLOTS + slot) ?: return
    window.press()
    if (country == null) {
      // A country: its zones next, to pick one of.
      country = entry
      page = 0
      window.draw()
    } else {
      actions.pick(entry)
      actions.back()
    }
  }

  companion object {
    const val ROWS = 6

    /** Five rows of zones or countries, then the controls. */
    const val SLOTS = 45
    const val PREV = 45
    const val AUTO = 47
    const val BACK = 49
    const val OTHER = 51
    const val NEXT = 53

    /** The window for [player], who picks from [zones] in the language [locales] gives them. */
    fun of(player: PlayerAudience, locales: Locales, zones: TimeZones, back: () -> Unit) = ZoneLayout(object : Actions {
      override fun lang() = locales.of(player)
      override fun locale(): Locale = Locale.forLanguageTag(locales.code(player).replace('_', '-'))
      override fun chosen() = zones.chosen(player.uuid)
      override fun country() = zones.country(player.uuid)
      override fun pick(zone: String) { zones.set(player.uuid, zone) }
      override fun automatic() { zones.forget(player.uuid) }
      override fun back() = back.invoke()
    })
  }
}
