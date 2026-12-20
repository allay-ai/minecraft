package chat.allay.core

import chat.allay.core.tools.TimeZones
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import chat.allay.core.menus.ZoneLayout

class ZoneLayoutTest {
  private val calls = mutableListOf<String>()
  private val window = RecordedWindow(calls)
  private var chosen: String? = null

  private fun layout(country: String?) = ZoneLayout(object : ZoneLayout.Actions {
    override fun lang() = bundledTexts.lang("en")
    override fun locale(): Locale = Locale.ENGLISH
    override fun chosen() = chosen
    override fun country() = country
    override fun pick(zone: String) { calls += "pick $zone"; chosen = zone }
    override fun automatic() { calls += "automatic"; chosen = null }
    override fun back() { calls += "back" }
  })

  @Test fun `the player's country shows its zones, the main one first, and Automatic shines`() {
    val layout = layout("us")
    val chest = layout.chest(window)
    assertEquals(6, chest.rows)
    assertEquals(TimeZones.zonesOf("US").size, chest.tiles.count { it.item == "clock" })
    assertEquals("&8" + TimeZones.zoneOf("US"), chest.at(0)!!.lore[2])
    assertTrue(chest.at(ZoneLayout.AUTO)!!.glint, "Automatic is the choice")
    assertEquals("filled_map", chest.at(ZoneLayout.OTHER)!!.item)
    assertNull(chest.at(ZoneLayout.PREV))
    chest.click(1, window)
    assertEquals(listOf("press", "pick $chosen", "back"), calls)
  }

  @Test fun `other countries page through, and a country opens its zones`() {
    val layout = layout(null)
    var chest = layout.chest(window)
    assertEquals("map", chest.at(0)!!.item)
    assertNull(chest.at(ZoneLayout.OTHER), "no country to leave")
    assertNull(chest.at(ZoneLayout.PREV))
    chest.click(ZoneLayout.NEXT, window)
    assertEquals(listOf("press", "draw"), calls)
    chest = layout.chest(window)
    assertEquals("arrow", chest.at(ZoneLayout.PREV)!!.item)
    val country = chest.at(0)!!.lore.last().removePrefix("&8")
    assertEquals(TimeZones.countries(Locale.ENGLISH)[ZoneLayout.SLOTS], country)
    calls.clear()
    chest.click(0, window)
    assertEquals(listOf("press", "draw"), calls)
    chest = layout.chest(window)
    assertEquals(TimeZones.zonesOf(country).size, chest.tiles.count { it.item == "clock" })
    calls.clear()
    chest.click(ZoneLayout.OTHER, window)
    assertEquals("map", layout.chest(window).at(0)!!.item)
  }

  @Test fun `Automatic forgets the zone and goes back`() {
    chosen = "Europe/Berlin"
    val chest = layout("de").chest(window)
    assertTrue(chest.at(0)!!.glint, "the chosen zone shines")
    chest.click(ZoneLayout.AUTO, window)
    assertEquals(listOf("automatic", "press", "back"), calls)
  }
}
