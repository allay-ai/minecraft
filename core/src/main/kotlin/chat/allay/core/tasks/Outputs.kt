package chat.allay.core.tasks

import chat.allay.core.tools.ToolError
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Where a job's output goes: `"inventory"`, `"auto"` (the chests around that hold the same, else the inventory), or
 * chests by coordinates. [B] is the platform's block.
 */
sealed interface Output<out B> {
  data object Inventory : Output<Nothing>
  data object Auto : Output<Nothing>
  data class Chests<out B>(val blocks: List<B>) : Output<B>
}

/**
 * An [Output] as the model writes it, as a report reads it, and as player settings and job snapshots keep it. The
 * platform finds the blocks and asks whether the player may use them; delivering stays with it too.
 */
object Outputs {
  /** A chest's place as an output names it: its world's name and its block. */
  data class Spot(val world: String, val x: Int, val y: Int, val z: Int)

  /** The tool argument `to`: [chests] turns a list of coordinates into the platform's chests, or throws. */
  fun <B> parse(value: JsonElement?, chests: (JsonArray) -> List<B>): Output<B>? = when {
    value == null -> null
    value is JsonPrimitive && value.contentOrNull?.trim()?.lowercase() == "inventory" -> Output.Inventory
    value is JsonPrimitive && value.contentOrNull?.trim()?.lowercase() == "auto" -> Output.Auto
    value is JsonArray -> Output.Chests(chests(value))
    else -> throw ToolError("to is \"inventory\", \"auto\", or a list of chests by x, y, z")
  }

  /** Where [to] puts things, for the model; [spot] places a chest. */
  fun <B> describe(to: Output<B>, spot: (B) -> Spot) = when (to) {
    Output.Inventory -> "the inventory"
    Output.Auto -> "the chests that hold the same, the rest to the inventory"
    is Output.Chests -> to.blocks.joinToString("; ") { block -> spot(block).let { "the chest at ${it.x} ${it.y} ${it.z}" } }
  }

  /** [output] as settings and snapshots keep it: `inventory`, `auto`, or `chests:world:x,y,z;…`. */
  fun <B> encode(output: Output<B>, spot: (B) -> Spot): String = when (output) {
    Output.Inventory -> "inventory"
    Output.Auto -> "auto"
    is Output.Chests -> "chests:" + output.blocks.joinToString(";") { block -> spot(block).let { "${it.world}:${it.x},${it.y},${it.z}" } }
  }

  /**
   * An output [encode] wrote, or null when it's none. [chest] reads one `world:x,y,z` into the platform's chest, or
   * null when it's gone or unfit; chests with none left read as null.
   */
  fun <B> decode(text: String, chest: (String) -> B?): Output<B>? = when {
    text == "inventory" -> Output.Inventory
    text == "auto" -> Output.Auto
    text.startsWith("chests:") -> text.removePrefix("chests:").split(';').mapNotNull(chest).ifEmpty { null }?.let { Output.Chests(it) }
    else -> null
  }

  /** One chest of an encoded output, `world:x,y,z`, or null when it doesn't read. */
  fun spot(text: String): Spot? {
    // A modded dimension's name holds a colon itself (`mymod:mining`): the block's place follows the last one.
    val world = text.substringBeforeLast(':', "").ifEmpty { return null }
    val place = text.substringAfterLast(':')
    val (x, y, z) = place.split(',').mapNotNull { it.toIntOrNull() }.takeIf { it.size == 3 } ?: return null
    return Spot(world, x, y, z)
  }
}
