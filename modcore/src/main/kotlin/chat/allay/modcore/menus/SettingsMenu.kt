package chat.allay.modcore.menus

import chat.allay.core.menus.SettingsLayout

import net.minecraft.server.level.ServerPlayer

/** `/allay`'s settings, as core lays them out ([SettingsLayout]). */
class SettingsMenu(player: ServerPlayer, layout: SettingsLayout) : ChestMenu(player, SettingsLayout.ROWS, layout.title, layout::chest)
