package chat.allay.modcore.menus

import chat.allay.core.menus.Chest

import net.minecraft.server.level.ServerPlayer

/** `/allay panel`'s chest as core lays it out ([Chest]): the items by the game's ids, each click to its tile. */
class PanelMenu(player: ServerPlayer, chest: Chest) : ChestMenu(player, chest.rows, chest.title, { chest })
