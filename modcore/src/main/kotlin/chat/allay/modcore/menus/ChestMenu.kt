package chat.allay.modcore.menus

import chat.allay.core.menus.Chest

import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.Items

/**
 * A chest core lays out ([Chest]): [layout] gives it anew for every draw, the items by the game's ids, and each click
 * goes to its tile. The settings, the languages, the time zones, and `/allay panel` all show this way.
 */
open class ChestMenu(player: ServerPlayer, rows: Int, title: String, private val layout: (Chest.Controls) -> Chest) : Menu(player, rows * 9, title) {
  private var chest: Chest? = null

  private val controls = object : Chest.Controls {
    override fun press() = this@ChestMenu.press()
    override fun close() = this@ChestMenu.close()
    override fun draw() = this@ChestMenu.draw()
  }

  override fun draw() {
    clear()
    val chest = layout(controls).also { this.chest = it }
    chest.tiles.forEach { tile ->
      val item = Identifier.tryParse(tile.item)?.let { BuiltInRegistries.ITEM.getOptional(it).orElse(null) }?.takeIf { it != Items.AIR } ?: Items.PAPER
      set(tile.slot, icon(item, tile.name, tile.lore).apply { if (tile.glint) set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true) })
    }
  }

  override fun click(slot: Int) = click(slot, shift = false)

  override fun click(slot: Int, shift: Boolean) {
    val tile = chest?.at(slot) ?: return
    val action = tile.click ?: return
    if (tile.shift && !shift) return
    if (tile.sound) press()
    action()
  }
}
