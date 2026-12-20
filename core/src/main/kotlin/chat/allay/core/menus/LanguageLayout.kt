package chat.allay.core.menus

import chat.allay.core.Lang
import chat.allay.core.Languages
import chat.allay.core.Locales
import chat.allay.core.PlayerAudience
/**
 * The languages Allay speaks, for the player to pick one, or Automatic to have Allay pick by IP and game language: the
 * same chest on every platform, drawn by each with its own menu.
 */
class LanguageLayout(codes: List<String>, private val actions: Actions) {
  /** What the window reads of the player and does for them. */
  interface Actions {
    /** The player's language now, for the window's own texts. */
    fun lang(): Lang

    /** Each language by its own name. */
    fun name(code: String): String

    /** The player's own choice, or null when Allay picks. */
    fun chosen(): String?

    /** Sets the language, or with null hands the choice back to Allay. */
    fun choose(code: String?)

    /** Back to the settings. */
    fun back()
  }

  private val codes = codes.take(SLOTS.size)

  val title: String get() = actions.lang().text("menus.language.title")

  fun chest(window: Chest.Controls): Chest {
    val lang = actions.lang()
    val chosen = actions.chosen()
    val current = lang.text("menus.language.current")
    val pick = lang.text("menus.language.pick")
    val tiles = mutableListOf(
      Chest.Tile(AUTO, "compass", lang.text("menus.language.auto"), listOf(lang.text("menus.language.auto_what"), "", if (chosen == null) current else pick),
        glint = chosen == null, click = { picked(null, window) }, sound = false),
    )
    codes.forEachIndexed { index, code ->
      tiles += Chest.Tile(SLOTS[index], "paper", "&e" + actions.name(code), listOf("&8$code", "", if (code == chosen) current else pick),
        glint = code == chosen, click = { picked(code, window) }, sound = false)
    }
    tiles += Chest.Tile(BACK, "arrow", lang.text("menus.back"), click = actions::back)
    return Chest(title, ROWS, tiles)
  }

  /** Back to the settings, already in the new language. */
  private fun picked(code: String?, window: Chest.Controls) {
    actions.choose(code)
    window.press()
    actions.back()
  }

  companion object {
    const val ROWS = 3
    const val AUTO = 10
    const val BACK = 22
    val SLOTS = listOf(12, 13, 14, 15, 16, 19, 20, 21, 23, 24, 25)

    /** The window for [player], with [languages] and their choice in [locales]. */
    fun of(player: PlayerAudience, locales: Locales, languages: Languages, back: () -> Unit) = LanguageLayout(languages.codes(), object : Actions {
      override fun lang() = locales.of(player)
      override fun name(code: String) = languages.name(code)
      override fun chosen() = languages.chosen(player)
      override fun choose(code: String?) = languages.choose(player, code)
      override fun back() = back.invoke()
    })
  }
}
