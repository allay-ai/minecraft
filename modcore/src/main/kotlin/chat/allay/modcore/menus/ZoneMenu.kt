package chat.allay.modcore.menus

import chat.allay.core.menus.ZoneLayout

import net.minecraft.server.level.ServerPlayer

/** The time zones to pick from, as core lays them out ([ZoneLayout]). */
class ZoneMenu(player: ServerPlayer, layout: ZoneLayout) : ChestMenu(player, ZoneLayout.ROWS, layout.title, layout::chest)
