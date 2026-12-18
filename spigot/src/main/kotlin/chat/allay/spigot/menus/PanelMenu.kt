package chat.allay.spigot.menus

import chat.allay.core.Chest
import org.bukkit.Material
import org.bukkit.entity.Player

/** `/allay panel`'s chest as core lays it out ([Chest]): the items by the game's ids, each click to its tile. */
class PanelMenu(player: Player, private val chest: Chest) : Menu(player, chest.rows * 9, chest.title) {
  override fun draw() {
    clear()
    chest.tiles.forEach { tile ->
      val material = Material.matchMaterial(tile.item)?.takeIf { it.isItem } ?: Material.PAPER
      set(tile.slot, icon(material, tile.name, tile.lore).apply { itemMeta = itemMeta?.apply { if (tile.glint) setEnchantmentGlintOverride(true) } })
    }
  }

  override fun click(slot: Int) {
    val action = chest.at(slot)?.click ?: return
    press()
    action()
  }
}
