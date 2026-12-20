package chat.allay.core

import chat.allay.core.building.BuildReport
import chat.allay.core.building.EstimateSheet
import chat.allay.core.building.Materials
import chat.allay.core.building.Placement
import chat.allay.core.building.Schem
import chat.allay.core.tools.DraftSide
import kotlin.test.Test
import kotlin.test.assertEquals

/** [BuildReport]: what `build` tells the model about a preview, the same on every platform. */
class BuildReportTest {
  private val hut = Schem.read(BuildReportTest::class.java.getResourceAsStream("/schematics/starter-hut.schem")!!.readBytes())
  private val placement = Placement.before(hut, Triple(0, 64, 0), DraftSide.NORTH)

  @Test fun `a preview reads as its size, box, and facing`() {
    val json = BuildReport.describe("Starter hut", hut, placement, emptyList())
    assertEquals(
      """{"title":"Starter hut","size":"5×5×5","blocks":${hut.blocks},"from":{"x":-2,"y":64,"z":-6},"to":{"x":2,"y":68,"z":-2},"facing":"north"}""",
      json.toString(),
    )
    val swapped = BuildReport.describe("Starter hut", hut, placement.copy(mirrored = true), listOf("oak_planks" to "spruce_planks"))
    assertEquals("true", swapped["mirrored"].toString())
    assertEquals("""["oak_planks → spruce_planks"]""", swapped["swaps"].toString())
  }

  @Test fun `a move past the world's height says how far it may go`() {
    assertEquals(
      "the build would reach past this world's height (y -64 to 319); it stands from y 64 to 68, so it moves up 251 and down 128 at most",
      BuildReport.height(hut, placement, -64, 319),
    )
  }

  @Test fun `an estimate counts what's short, the ender chest apart`() {
    val estimate = Materials.Estimate(
      items = mapOf("oak_planks" to 40, "glass" to 4, "mystery_block" to 2),
      tools = mapOf("shears" to 1),
      water = true,
      unobtainable = mapOf("bedrock" to 1),
      free = emptyMap(),
    )
    val sheet = BuildReport.estimate(estimate, has = mapOf("oak_planks" to 30, "glass" to 9), ender = mapOf("oak_planks" to 6), unknown = setOf("mystery_block"), creative = false)
    assertEquals(10, sheet.missing)
    assertEquals(mapOf("bedrock" to 1, "mystery_block" to 2), sheet.unobtainable)
    assertEquals(listOf(EstimateSheet.Row("oak_planks", 40, 30, 6), EstimateSheet.Row("glass", 4, 4, 0)), sheet.rows)
    assertEquals(
      """{"needs":[{"item":"oak_planks","need":40,"have":30,"in_ender_chest":6},{"item":"glass","need":4,"have":4}],"missing_in_all":10,""" +
        """"ender_chest_note":"6 of what's short lie in the ender chest: the builder takes them only if the player allows it, said in the builder's brief",""" +
        """"tool_uses":{"shears":1},"water_bucket":"one, kept: water sources and waterlogged blocks",""" +
        """"unobtainable":{"bedrock":1,"mystery_block":2},"unobtainable_note":"no survival player gets these: ask the player what to build them with (swap), or skip them"}""",
      sheet.json.toString(),
    )
    val creative = BuildReport.estimate(estimate.copy(unobtainable = emptyMap(), tools = emptyMap(), water = false), mapOf("oak_planks" to 40, "glass" to 4), emptyMap(), emptySet(), creative = true)
    assertEquals(2, creative.missing, "the count stays: the note tells the model the builder takes nothing")
    assertEquals("\"the player is in creative: the builder takes nothing, so nothing is short; build it when they say\"", creative.json["creative"].toString())
  }
}
