package chat.allay.spigot

import chat.allay.core.*
import chat.allay.core.tools.*

import org.bukkit.World
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import chat.allay.core.Asker
import chat.allay.core.Lang
import chat.allay.core.Run
import chat.allay.spigot.tools.id
import java.util.UUID
import chat.allay.core.backend.Protocol

/** A Bukkit sender as the core sees whoever asked; [language] is the one Allay speaks to them in, which beats the game's. */
class SenderAsker(val sender: CommandSender, private val language: String? = null) : Asker {
  override val name: String get() = sender.name
  override val uuid: UUID? get() = (sender as? Player)?.uniqueId
  override val operator: Boolean get() = sender.isOp
  override val locale: String? get() = language ?: (sender as? Player)?.locale
  // Read once here, on the server thread: the request is built off it.
  override val dimension: String? = (sender as? Player)?.world?.let(Dimensions::id)
  override val gameMode: String? = (sender as? Player)?.gameMode?.name?.lowercase()
  private val sky = (sender as? Player)?.world?.takeIf { it.environment == World.Environment.NORMAL }
  override val time: Int? = sky?.time?.let { (it % 24000).toInt() }
  override val day: Long? = sky?.fullTime?.let { it / 24000 + 1 }
  override val weather: String? = sky?.let { if (it.isThundering) "thunder" else if (it.hasStorm()) "rain" else "clear" }
  override val position: Protocol.Position? = (sender as? Player)?.location?.let { at ->
    at.world?.let { Protocol.Position(at.blockX, at.blockY, at.blockZ, Dimensions.id(it), it.name) }
  }
  override fun can(permission: String) = sender.hasPermission(permission)
}

/** Who asked this run, as Bukkit knows them. */
val Run.sender: CommandSender get() = (asker as SenderAsker).sender

/** Sends the message unless the server turned it off with an empty text. */
fun Lang.send(to: CommandSender, key: String, vararg values: Pair<String, Any?>) {
  val text = text(key, *values)
  if (text.isNotEmpty()) to.sendMessage(Legacy.color(text))
}
