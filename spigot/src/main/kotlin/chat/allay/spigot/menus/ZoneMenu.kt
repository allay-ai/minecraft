package chat.allay.spigot.menus

import chat.allay.core.menus.ZoneLayout
import org.bukkit.entity.Player

/** The time zones to pick from, as core lays them out ([ZoneLayout]). */
class ZoneMenu(player: Player, layout: ZoneLayout) : ChestMenu(player, ZoneLayout.ROWS, layout.title, layout::chest)
