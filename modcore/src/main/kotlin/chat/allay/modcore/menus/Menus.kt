package chat.allay.modcore.menus

import chat.allay.core.Allay
import chat.allay.core.menus.LanguageLayout
import chat.allay.core.PlayerAudience
import chat.allay.core.menus.SettingsLayout
import chat.allay.core.menus.ZoneLayout
import chat.allay.modcore.Perms
import chat.allay.modcore.player
import chat.allay.modcore.tools.Features
import chat.allay.modcore.tools.ToolContext

/** `/allay` and `/allay language`: the settings window, with the admins' row, the languages, and the time zones to pick from. */
object Menus {
  fun settings(player: PlayerAudience, allay: Allay<ToolContext>, features: Features, languages: () -> Unit, zones: () -> Unit) {
    val game = player.player
    SettingsMenu(game, SettingsLayout.of(player, allay, features, { Perms.check(game, it) }, languages, zones)).open()
  }

  fun languages(player: PlayerAudience, allay: Allay<ToolContext>, back: () -> Unit): Unit =
    LanguageMenu(player.player, LanguageLayout.of(player, allay.locales, allay.languages, back)).open()

  fun zones(player: PlayerAudience, allay: Allay<ToolContext>, features: Features, back: () -> Unit): Unit =
    ZoneMenu(player.player, ZoneLayout.of(player, allay.locales, features.zones, back)).open()
}
