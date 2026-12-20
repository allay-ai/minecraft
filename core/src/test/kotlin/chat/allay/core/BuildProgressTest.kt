package chat.allay.core

import chat.allay.core.building.Blueprint
import chat.allay.core.building.Blueprints
import chat.allay.core.building.BuildProgress
import chat.allay.core.building.Construction
import chat.allay.core.building.Placement
import chat.allay.core.tasks.Kind
import chat.allay.core.tasks.Task
import chat.allay.core.tools.DraftSide
import java.util.UUID
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** A builder's progress as every platform keeps it: what's left, swaps and skips, its card, status, and snapshot. */
class BuildProgressTest {
  /** A build with no world: every cell goes up in the core's order. */
  private class Job(swaps: MutableList<Pair<String, String>> = mutableListOf(), skips: MutableSet<String> = mutableSetOf()) : BuildProgress(
    Task("k3f9ab", UUID(1, 2), "hut", Kind.BUILDING, 1, null, "build the hut", 0L),
    Blueprints.Source("samples/hut", "https://example.com/hut.schem", "ab".repeat(32), 120), "Hut",
    Placement(Triple(10, 64, 20), DraftSide.NORTH), swaps, skips, { it.removePrefix("minecraft:").substringBefore('[') != "made_up" },
  ) {
    var reshaped = 0

    fun ready(blueprint: Blueprint) {
      take(blueprint)
      order = Construction.order(blueprint, IntArray(states.size) { Construction.SOLID })
    }

    override fun reshape() {
      reshaped++
    }

    fun refuse(cell: Int) = block(cell)
  }

  // Two cobblestone, a glass pane, and a block no game has, on one row.
  private val palette = listOf("minecraft:air", "minecraft:cobblestone", "minecraft:glass_pane", "minecraft:made_up")
  private val hut = Blueprint.Builder(4, 1, 1).apply { set(0, 0, 0, 1); set(1, 0, 0, 1); set(2, 0, 0, 2); set(3, 0, 0, 3) }
    .build(palette, 0, emptyList(), "", "")

  @Test fun `what's left counts by kind, skips left out`() {
    val job = Job().apply { ready(hut) }
    assertEquals(mapOf("cobblestone" to 2, "glass_pane" to 1, "made_up" to 1), job.remaining())
    assertEquals(mapOf("made_up" to 1), job.unobtainable())
    job.skip("made_up")
    assertEquals(emptyMap(), job.unobtainable())
    job.next = 2
    assertEquals(mapOf("glass_pane" to 1), job.remaining())
  }

  @Test fun `a swap changes what's left and the world's blocks`() {
    val job = Job().apply { ready(hut) }
    job.swap("cobblestone", "stone_bricks")
    assertEquals(listOf("cobblestone" to "stone_bricks"), job.swaps)
    assertEquals(2, job.remaining()["stone_bricks"])
    assertEquals(1, job.reshaped)
    // A job that takes the build again after a restart applies its swaps first.
    val again = Job(job.swaps.toMutableList()).apply { ready(hut) }
    assertEquals(job.states, again.states)
  }

  @Test fun `the state card says where it stands`() {
    val job = Job()
    assertEquals("building «Hut»: 0 of 0 cells done (0 placed), downloading the build again", job.describe())
    job.ready(hut)
    assertEquals("building «Hut»: 0 of 4 cells done (0 placed), ready, waiting for construct start", job.describe())
    job.started = true
    job.cleared = 4
    job.starved = "Cobblestone ×2"
    job.skip("glass_pane")
    assertEquals("building «Hut»: 0 of 4 cells done (0 placed), waiting for Cobblestone ×2; skipping glass_pane", job.describe())
  }

  @Test fun `status counts what's short against the sources`() {
    val job = Job().apply { ready(hut) }
    job.started = true
    job.refuse(job.cellAt(0))
    val status = job.status({ if (it == "cobblestone") 1 else 0 }) { _, _, _, _, _ -> false }
    assertEquals(listOf("title", "done", "total", "placed", "state", "unobtainable", "short", "in_the_way", "first_in_the_way"), status.keys.toList())
    assertEquals("building", status["state"]!!.jsonPrimitive.content)
    val short = (status["short"] as JsonArray).map { it.jsonObject["item"]!!.jsonPrimitive.content to it.jsonObject["have"]!!.jsonPrimitive.content }
    assertEquals(listOf("cobblestone" to "1", "made_up" to "0", "glass_pane" to "0"), short)
    assertEquals("nothing is taken", job.status(null) { _, _, _, _, _ -> false }["creative"]!!.jsonPrimitive.content)
  }

  @Test fun `a retry goes over the spots in the way again`() {
    val job = Job().apply { ready(hut) }
    job.refuse(job.cellAt(1))
    job.blockedMore = 2
    assertEquals(1, job.blockedSpots(5).size)
    job.retry()
    assertEquals(listOf(job.cellAt(1)), job.again.toList())
    assertTrue(job.blocked.isEmpty())
    assertEquals(0, job.blockedMore)
  }

  @Test fun `a snapshot comes back as it went`() {
    val job = Job(skips = mutableSetOf("glass_pane")).apply { ready(hut) }
    job.swap("cobblestone", "stone_bricks")
    job.next = 3
    job.placed = 2
    job.cleared = 4
    job.refuse(job.cellAt(2))
    job.again += 7
    job.started = true
    job.starved = "Glass ×1"
    job.starvedSince = 1_700_000_000_000L
    val saved = job.save("world", 40)
    val sha = "ab".repeat(32)
    assertEquals(
      """{"type":"build","id":"samples/hut","url":"https://example.com/hut.schem","sha256":"$sha","bytes":120,"title":"Hut","world":"world",""" +
        """"x":10,"y":64,"z":20,"facing":"north","mirrored":false,"swaps":[["cobblestone","stone_bricks"]],"skips":["glass_pane"],"next":3,"placed":2,""" +
        """"entity_next":0,"blocked":[${job.cellAt(2)}],"blocked_more":0,"again":[7],"cleared":4,"started":true,"paused":false,"blocks_per_second":40,""" +
        """"starved_since":1700000000000,"waiting":"Glass ×1"}""",
      saved.toString(),
    )
    val save = assertNotNull(BuildProgress.read(saved))
    val back = Job(save.swaps.map { it[0] to it[1] }.toMutableList(), save.skips.toMutableSet()).apply { resume(save) }
    back.ready(hut)
    assertEquals(saved, back.save("world", save.blocks_per_second))
  }
}
