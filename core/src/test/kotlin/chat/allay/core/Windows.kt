package chat.allay.core

import java.io.InputStreamReader
import chat.allay.core.menus.Chest

/** The bundled texts, for tests of the windows core lays out. */
val bundledTexts: Texts by lazy {
  Texts(Texts.BUNDLED.associateWith { code -> InputStreamReader(Texts::class.java.getResourceAsStream("/lang/$code.yml")!!, Charsets.UTF_8).use(Texts::read) }, "en")
}

/** A window that only writes down what the clicks asked of it. */
class RecordedWindow(private val calls: MutableList<String>) : Chest.Controls {
  override fun press() { calls += "press" }
  override fun close() { calls += "close" }
  override fun draw() { calls += "draw" }
}

/** A click as the platform's chest menu runs it: nothing without an action, the sound first unless the tile plays its own. */
fun Chest.click(slot: Int, window: RecordedWindow, shift: Boolean = false) {
  val tile = at(slot) ?: return
  val action = tile.click ?: return
  if (tile.shift && !shift) return
  if (tile.sound) window.press()
  action()
}
