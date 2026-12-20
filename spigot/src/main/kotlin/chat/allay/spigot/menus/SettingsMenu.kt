package chat.allay.spigot.menus

import chat.allay.core.menus.SettingsLayout
import org.bukkit.entity.Player

/** `/allay`'s settings, as core lays them out ([SettingsLayout]). */
class SettingsMenu(player: Player, layout: SettingsLayout) : ChestMenu(player, SettingsLayout.ROWS, layout.title, layout::chest)
