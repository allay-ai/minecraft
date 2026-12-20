package chat.allay.core.menus

/**
 * A chest window as data: core lays it out, and each platform draws it with its own chest menu, where every item is a
 * picture and a click calls [Tile.click] on the server thread. Items are the game's ids, like `emerald`; one the
 * platform doesn't know shows as paper.
 */
data class Chest(val title: String, val rows: Int, val tiles: List<Tile>) {
  init {
    require(rows in 1..6) { "a chest has 1 to 6 rows" }
    require(tiles.all { it.slot in 0 until rows * 9 }) { "a tile outside the chest" }
  }

  /**
   * What one slot shows: [name] and [lore] may carry `&` codes; [glint] makes it shine; [click] null does nothing.
   * The platform plays a button's click before [click], unless [sound] is false and the click plays its own; with
   * [shift], only a shift-click runs it, for what can't be undone.
   */
  data class Tile(
    val slot: Int,
    val item: String,
    val name: String,
    val lore: List<String> = emptyList(),
    val glint: Boolean = false,
    val click: (() -> Unit)? = null,
    val sound: Boolean = true,
    val shift: Boolean = false,
  )

  /** What a click may ask of the window that shows the chest: the button's sound, closing it, drawing it anew. */
  interface Controls {
    fun press()
    fun close()
    fun draw()
  }

  fun at(slot: Int): Tile? = tiles.firstOrNull { it.slot == slot }
}
