package chat.allay.spigot.menus

import chat.allay.core.menus.Chest
import org.bukkit.Material
import org.bukkit.entity.Player

/**
 * A chest core lays out ([Chest]): [layout] gives it anew for every draw, the items by the game's ids, and each click
 * goes to its tile. The settings, the languages, the time zones, and `/allay panel` all show this way.
 */
open class ChestMenu(player: Player, rows: Int, title: String, private val layout: (Chest.Controls) -> Chest) : Menu(player, rows * 9, title) {
  private var chest: Chest? = null

  private val controls = object : Chest.Controls {
    override fun press() = this@ChestMenu.press()
    override fun close() = player.closeInventory()
    override fun draw() = this@ChestMenu.draw()
  }

  override fun draw() {
    clear()
    val chest = layout(controls).also { this.chest = it }
    chest.tiles.forEach { tile ->
      val material = Material.matchMaterial(tile.item)?.takeIf { it.isItem } ?: Material.PAPER
      set(tile.slot, icon(material, tile.name, tile.lore).apply { itemMeta = itemMeta?.apply { if (tile.glint) setEnchantmentGlintOverride(true) } })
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
