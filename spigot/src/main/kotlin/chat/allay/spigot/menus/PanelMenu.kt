package chat.allay.spigot.menus

import chat.allay.core.menus.Chest
import org.bukkit.entity.Player

/** `/allay panel`'s chest as core lays it out ([Chest]): the items by the game's ids, each click to its tile. */
class PanelMenu(player: Player, chest: Chest) : ChestMenu(player, chest.rows, chest.title, { chest })
