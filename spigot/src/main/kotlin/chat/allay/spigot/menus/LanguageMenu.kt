package chat.allay.spigot.menus

import chat.allay.core.menus.LanguageLayout
import org.bukkit.entity.Player

/** The languages to pick from, as core lays them out ([LanguageLayout]). */
class LanguageMenu(player: Player, layout: LanguageLayout) : ChestMenu(player, LanguageLayout.ROWS, layout.title, layout::chest)
