package chat.allay.core

import chat.allay.core.tasks.Output
import chat.allay.core.tasks.Outputs
import chat.allay.core.tools.ToolError
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.add
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import chat.allay.core.menus.Chest

/** [Outputs]: where a job's output goes, as the model writes it and as settings and snapshots keep it. */
class OutputsTest {
  /** A chest as a platform would have it: its place is all these need. */
  private data class Chest(val world: String, val x: Int, val y: Int, val z: Int)

  private fun spot(chest: Chest) = Outputs.Spot(chest.world, chest.x, chest.y, chest.z)

  @Test fun `the model writes inventory, auto, or chests`() {
    assertNull(Outputs.parse<Chest>(null) { error("no chests") })
    assertEquals(Output.Inventory, Outputs.parse<Chest>(JsonPrimitive(" Inventory ")) { error("no chests") })
    assertEquals(Output.Auto, Outputs.parse<Chest>(JsonPrimitive("AUTO")) { error("no chests") })
    val list = buildJsonArray { add(1); add(64); add(2) }
    assertEquals(Output.Chests(listOf(Chest("world", 1, 64, 2))), Outputs.parse(list) { it: JsonArray -> listOf(Chest("world", 1, 64, 2)) })
    val error = assertFailsWith<ToolError> { Outputs.parse<Chest>(JsonPrimitive("chest")) { error("no chests") } }
    assertEquals("to is \"inventory\", \"auto\", or a list of chests by x, y, z", error.message)
  }

  @Test fun `a report and the settings name the output`() {
    val chests = Output.Chests(listOf(Chest("world", 1, 64, 2), Chest("world_nether", -3, 70, 4)))
    assertEquals("the chest at 1 64 2; the chest at -3 70 4", Outputs.describe(chests, ::spot))
    assertEquals("the chests that hold the same, the rest to the inventory", Outputs.describe(Output.Auto, ::spot))
    assertEquals("the inventory", Outputs.describe(Output.Inventory, ::spot))
    assertEquals("chests:world:1,64,2;world_nether:-3,70,4", Outputs.encode(chests, ::spot))
    assertEquals("inventory", Outputs.encode(Output.Inventory, ::spot))
    assertEquals("auto", Outputs.encode(Output.Auto, ::spot))
  }

  @Test fun `a saved output reads back, without the chests that are gone`() {
    val read = { text: String -> Outputs.spot(text)?.let { Chest(it.world, it.x, it.y, it.z) }?.takeIf { it.world == "world" } }
    assertEquals(Output.Chests(listOf(Chest("world", 1, 64, 2))), Outputs.decode("chests:world:1,64,2;world_nether:-3,70,4", read))
    assertNull(Outputs.decode("chests:world_nether:-3,70,4", read), "no chest left: no output")
    assertEquals(Output.Inventory, Outputs.decode("inventory", read))
    assertEquals(Output.Auto, Outputs.decode("auto", read))
    assertNull(Outputs.decode("somewhere", read))
  }

  @Test fun `a chest's place reads only as world, x, y, z`() {
    assertEquals(Outputs.Spot("world", 1, -2, 3), Outputs.spot("world:1,-2,3"))
    assertNull(Outputs.spot("world:1,2"))
    assertNull(Outputs.spot("1,2,3"))
    assertEquals(Outputs.Spot("mymod:mining", 1, 2, 3), Outputs.spot("mymod:mining:1,2,3"))
  }
}
