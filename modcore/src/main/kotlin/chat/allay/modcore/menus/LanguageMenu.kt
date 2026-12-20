package chat.allay.modcore.menus

import chat.allay.core.menus.LanguageLayout

import net.minecraft.server.level.ServerPlayer

/** The languages to pick from, as core lays them out ([LanguageLayout]). */
class LanguageMenu(player: ServerPlayer, layout: LanguageLayout) : ChestMenu(player, LanguageLayout.ROWS, layout.title, layout::chest)
