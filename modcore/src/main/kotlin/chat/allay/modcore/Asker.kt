package chat.allay.modcore

import chat.allay.core.Asker
import chat.allay.core.Audience
import chat.allay.core.backend.Protocol
import chat.allay.core.Run
import chat.allay.core.tools.Dimensions
import chat.allay.modcore.tools.WorldTools
import chat.allay.modcore.tools.Worlds
import chat.allay.modcore.tools.id

import java.util.UUID
import net.minecraft.world.level.Level

/** Whoever asked, as the core sees them; [language] is the one Allay speaks to them in, which beats the game's. */
class SourceAsker(val audience: Audience, private val language: String? = null) : Asker {
  override val name: String get() = audience.name
  override val uuid: UUID? get() = audience.uuid
  override val operator: Boolean get() = audience.operator
  override val locale: String? get() = language ?: (audience as? ModPlayer)?.locale
  // Read once here, on the server thread: the request is built off it.
  override val dimension: String? = (audience as? ModPlayer)?.player?.level()?.let(Dimensions::id)
  override val gameMode: String? = (audience as? ModPlayer)?.player?.gameMode()?.serializedName
  private val sky = (audience as? ModPlayer)?.player?.level()?.takeIf { it.dimension() == Level.OVERWORLD }
  override val time: Int? = sky?.let { Math.floorMod(WorldTools.fullTime(it), 24_000L).toInt() }
  override val day: Long? = sky?.let { Math.floorDiv(WorldTools.fullTime(it), 24_000L) + 1 }
  override val weather: String? = sky?.let { if (it.isThundering) "thunder" else if (it.isRaining) "rain" else "clear" }
  override val position: Protocol.Position? = (audience as? ModPlayer)?.player?.let { Protocol.Position(it.blockX, it.blockY, it.blockZ, Dimensions.id(it.level()), Worlds.name(it.level())) }
  override fun can(permission: String) = audience.can(permission)
}

/** Who asked this run. */
val Run.audience: Audience get() = (asker as SourceAsker).audience
