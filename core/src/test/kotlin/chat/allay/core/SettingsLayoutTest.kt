package chat.allay.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import chat.allay.core.menus.SettingsLayout

class SettingsLayoutTest {
  private val calls = mutableListOf<String>()
  private val window = RecordedWindow(calls)
  private var settings = Settings()
  private var pays = true

  private fun layout(vararg granted: String) = SettingsLayout(bundledTexts.lang("en"), "7.0.0", { it in granted }, object : SettingsLayout.Actions {
    override fun settings() = settings
    override fun zone() = "Europe/Berlin"
    override fun language() = "English" to false
    override fun chat(on: Boolean) { calls += "chat $on"; settings = settings.copy(chat_mode = on) }
    override fun hints(on: Boolean) { calls += "hints $on"; settings = settings.copy(hints = on) }
    override fun fullPrivacy(on: Boolean) { calls += "private $on"; settings = settings.copy(full_privacy = on) }
    override fun memory() { calls += "memory" }
    override fun newSession() { calls += "new" }
    override fun data() { calls += "data" }
    override fun languages() { calls += "languages" }
    override fun zones() { calls += "zones" }
    override fun reload() { calls += "reload" }
    override fun status() { calls += "status" }
    override fun pays() = pays
    override fun link() { calls += "link" }
  })

  private val everything = arrayOf(Permissions.CHAT, Permissions.ASK, Permissions.RELOAD, Permissions.ADMIN)

  @Test fun `a player sees the switches, the language, and the zone, and an admin also sees their row`() {
    val player = layout(Permissions.CHAT, Permissions.ASK).chest(window)
    assertEquals(5, player.rows)
    assertEquals(bundledTexts.lang("en").text("menus.settings.title"), player.title)
    assertEquals(mapOf(4 to "book", 10 to "writable_book", 11 to "lantern", 19 to "red_stained_glass_pane", 20 to "lime_stained_glass_pane",
      22 to "globe_banner_pattern", 13 to "clock", 28 to "knowledge_book", 29 to "feather", 16 to "ender_eye", 25 to "red_stained_glass_pane",
      34 to "shield", 40 to "barrier"), player.tiles.associate { it.slot to it.item })
    assertTrue(player.at(11)!!.glint, "the tip is on")
    val admin = layout(*everything).chest(window)
    assertEquals("repeating_command_block", admin.at(SettingsLayout.RELOAD)!!.item)
    assertEquals("gold_ingot", admin.at(SettingsLayout.STATUS)!!.item)
    assertEquals("emerald", admin.at(SettingsLayout.LINK)!!.item)
    pays = false
    assertNull(layout(*everything).chest(window).at(SettingsLayout.LINK), "nothing to pay for")
  }

  @Test fun `a switch, or the pane under it, flips the setting and draws the window again`() {
    val chest = layout(Permissions.CHAT).chest(window)
    chest.click(SettingsLayout.CHAT, window)
    chest.click(SettingsLayout.STATE_TIP, window)
    assertEquals(listOf("chat true", "press", "draw", "hints false", "press", "draw"), calls)
    assertEquals("lime_stained_glass_pane", layout(Permissions.CHAT).chest(window).at(SettingsLayout.STATE_CHAT)!!.item)
  }

  @Test fun `without the permission a switch says so and does nothing`() {
    val chest = layout().chest(window)
    assertTrue(bundledTexts.lang("en").text("menus.settings.unavailable") in chest.at(SettingsLayout.CHAT)!!.lore)
    chest.click(SettingsLayout.CHAT, window)
    assertNull(chest.at(SettingsLayout.MEMORY), "memory needs allay.ask")
    assertEquals(emptyList(), calls)
  }

  @Test fun `a fresh start needs a shift-click, and the windows elsewhere close this one first`() {
    val chest = layout(*everything).chest(window)
    chest.click(SettingsLayout.NEW, window)
    assertEquals(emptyList(), calls, "a plain click only explains")
    chest.click(SettingsLayout.NEW, window, shift = true)
    chest.click(SettingsLayout.MEMORY, window)
    chest.click(SettingsLayout.LINK, window)
    assertEquals(listOf("press", "close", "new", "press", "close", "memory", "press", "close", "link"), calls)
    calls.clear()
    chest.click(SettingsLayout.RELOAD, window)
    chest.click(SettingsLayout.LANGUAGE, window)
    chest.click(SettingsLayout.CLOSE, window)
    assertEquals(listOf("reload", "press", "draw", "press", "languages", "press", "close"), calls)
  }
}
