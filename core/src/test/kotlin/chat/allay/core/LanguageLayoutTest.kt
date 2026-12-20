package chat.allay.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import chat.allay.core.menus.LanguageLayout

class LanguageLayoutTest {
  private val calls = mutableListOf<String>()
  private val window = RecordedWindow(calls)
  private var chosen: String? = "ru"

  private val layout = LanguageLayout(listOf("en", "ru", "es", "pt", "de"), object : LanguageLayout.Actions {
    override fun lang() = bundledTexts.lang("en")
    override fun name(code: String) = if (code == "ru") "Русский" else code
    override fun chosen() = chosen
    override fun choose(code: String?) { calls += "choose $code"; chosen = code }
    override fun back() { calls += "back" }
  })

  @Test fun `the languages sit right of Automatic, the chosen one shines`() {
    val chest = layout.chest(window)
    assertEquals(3, chest.rows)
    assertEquals(bundledTexts.lang("en").text("menus.language.title"), chest.title)
    assertEquals("compass", chest.at(LanguageLayout.AUTO)!!.item)
    assertFalse(chest.at(LanguageLayout.AUTO)!!.glint, "Automatic isn't the choice")
    assertEquals(listOf("en", "ru", "es", "pt", "de"), (12..16).map { chest.at(it)!!.lore.first().removePrefix("&8") })
    assertEquals("&eРусский", chest.at(13)!!.name)
    assertTrue(chest.at(13)!!.glint, "the chosen language shines")
    assertEquals("arrow", chest.at(LanguageLayout.BACK)!!.item)
  }

  @Test fun `a pick sets the language, then sounds, then goes back`() {
    layout.chest(window).click(14, window)
    assertEquals(listOf("choose es", "press", "back"), calls)
    calls.clear()
    layout.chest(window).click(LanguageLayout.AUTO, window)
    assertEquals(listOf("choose null", "press", "back"), calls)
    calls.clear()
    layout.chest(window).click(LanguageLayout.BACK, window)
    assertEquals(listOf("press", "back"), calls)
  }

  @Test fun `eleven languages at most`() {
    val many = LanguageLayout((1..20).map { "l$it" }, object : LanguageLayout.Actions {
      override fun lang() = bundledTexts.lang("en")
      override fun name(code: String) = code
      override fun chosen(): String? = null
      override fun choose(code: String?) {}
      override fun back() {}
    })
    assertEquals(13, many.chest(window).tiles.size)
  }
}
