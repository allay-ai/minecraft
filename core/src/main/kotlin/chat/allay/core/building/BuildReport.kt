package chat.allay.core.building

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** What the `build` tool tells the model about a preview: where it stands, why a move can't go, and what it costs. */
object BuildReport {
  /** A preview of [blueprint] called [title], standing at [placement] and made of other blocks by [swaps]. */
  fun describe(title: String, blueprint: Blueprint, placement: Placement, swaps: List<Pair<String, String>>) = buildJsonObject {
    put("title", title)
    put("size", "${blueprint.width}×${blueprint.height}×${blueprint.length}")
    put("blocks", blueprint.blocks)
    val (low, high) = placement.bounds(blueprint)
    put("from", buildJsonObject { put("x", low.first); put("y", low.second); put("z", low.third) })
    put("to", buildJsonObject { put("x", high.first); put("y", high.second); put("z", high.third) })
    put("facing", placement.facing.name.lowercase())
    if (placement.mirrored) put("mirrored", true)
    if (swaps.isNotEmpty()) put("swaps", buildJsonArray { swaps.forEach { (from, to) -> add("$from → $to") } })
  }

  /**
   * Why a move can't go there: it would take [blueprint] past the world's height, from where it stands at [placement].
   * The world's blocks run from [minY] to [maxY], both inclusive.
   */
  fun height(blueprint: Blueprint, placement: Placement, minY: Int, maxY: Int): String {
    val (low, high) = placement.bounds(blueprint)
    return "the build would reach past this world's height (y $minY to $maxY); it stands from y ${low.second} to ${high.second}, so it moves up ${maxY - high.second} and down ${low.second - minY} at most"
  }

  /**
   * An estimate as the model reads it ([json], with how many blocks are [missing] in all) and as the player's window
   * shows it ([rows], [unobtainable]).
   */
  class Sheet(val json: JsonObject, val missing: Int, val unobtainable: Map<String, Int>, val rows: List<EstimateSheet.Row>)

  /**
   * What [estimate] needs against what the player [has] and holds in the [ender] chest, by item. Items the game doesn't
   * know ([unknown]) count as unobtainable; in [creative] the builder takes nothing.
   */
  fun estimate(estimate: Materials.Estimate, has: Map<String, Int>, ender: Map<String, Int>, unknown: Set<String>, creative: Boolean): Sheet {
    var inEnder = 0
    var short = 0
    val unobtainable = estimate.unobtainable + unknown.associateWith { estimate.items.getValue(it) }
    val json = buildJsonObject {
      put("needs", buildJsonArray {
        estimate.items.entries.sortedByDescending { it.value }.forEach { (item, need) ->
          if (item in unknown) return@forEach
          val got = has[item] ?: 0
          if (got < need) short += need - got
          val there = minOf(ender[item] ?: 0, (need - got).coerceAtLeast(0))
          inEnder += there
          add(buildJsonObject { put("item", item); put("need", need); put("have", minOf(got, need)); if (there > 0) put("in_ender_chest", there) })
        }
      })
      put("missing_in_all", short)
      if (inEnder > 0) put("ender_chest_note", "$inEnder of what's short lie in the ender chest: the builder takes them only if the player allows it, said in the builder's brief")
      if (estimate.tools.isNotEmpty()) put("tool_uses", buildJsonObject { estimate.tools.forEach { (tool, n) -> put(tool, n) } })
      if (estimate.water) put("water_bucket", "one, kept: water sources and waterlogged blocks")
      if (unobtainable.isNotEmpty()) {
        put("unobtainable", buildJsonObject { unobtainable.forEach { (block, n) -> put(block, n) } })
        put("unobtainable_note", "no survival player gets these: ask the player what to build them with (swap), or skip them")
      }
      if (estimate.free.isNotEmpty()) put("free", buildJsonObject { estimate.free.forEach { (block, n) -> put(block, n) } })
      if (creative) put("creative", "the player is in creative: the builder takes nothing, so nothing is short; build it when they say")
    }
    val rows = estimate.items.filterKeys { it !in unknown }.map { (item, need) -> EstimateSheet.Row(item, need, minOf(has[item] ?: 0, need), ender[item] ?: 0) }
    return Sheet(json, short, unobtainable, rows)
  }
}
