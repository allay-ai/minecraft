package chat.allay.modcore.menus

import chat.allay.core.Chest

import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.Items

/** `/allay panel`'s chest as core lays it out ([Chest]): the items by the game's ids, each click to its tile. */
class PanelMenu(player: ServerPlayer, private val chest: Chest) : Menu(player, chest.rows * 9, chest.title) {
  override fun draw() {
    clear()
    chest.tiles.forEach { tile ->
      val item = Identifier.tryParse(tile.item)?.let { BuiltInRegistries.ITEM.getOptional(it).orElse(null) }?.takeIf { it != Items.AIR } ?: Items.PAPER
      set(tile.slot, icon(item, tile.name, tile.lore).apply { if (tile.glint) set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true) })
    }
  }

  override fun click(slot: Int) {
    val action = chest.at(slot)?.click ?: return
    press()
    action()
  }
}
