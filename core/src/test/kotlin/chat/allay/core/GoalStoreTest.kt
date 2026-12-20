package chat.allay.core

import chat.allay.core.tools.Death
import chat.allay.core.tools.Goal
import chat.allay.core.tools.GoalStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.util.UUID
import java.util.logging.Logger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

/** The live goal books every platform shares; the bars stay with the platforms. */
class GoalStoreTest {
  private val player = UUID.fromString("00000000-0000-0000-0000-000000000001")
  private val data = PlayerData(object : PlayerData.Backend {
    override suspend fun state(userId: String): PlayerState? = null
    override suspend fun saveState(userId: String, state: PlayerState) {}
    override suspend fun death(userId: String, death: Death) {}
  }, CoroutineScope(Dispatchers.Unconfined + SupervisorJob()), null, Logger.getAnonymousLogger(), { false }, { false }, { true }, 60_000)
  private val store = GoalStore(data) { 3 }

  private fun spec(kind: String, target: Long = 10) = Goal("", kind, "Goal", target, x = 0, z = 0, createdAt = 0)

  @Test fun `a place's target is the distance at the start, at least one block`() {
    assertEquals(120, store.add(player, spec("reach"), 120).target)
    assertEquals(1, store.add(player, spec("reach"), 0).target)
    val pickup = store.add(player, spec("pickup", 64), 0)
    assertEquals(64, pickup.target)
    assertEquals(0, pickup.baseline)
    assertEquals(listOf(120L, 1L, 64L), data.of(player).goals!!.map { it.target })
  }

  @Test fun `goals come from the state until the player has a live book`() {
    data.update(player) { it.copy(goals = listOf(spec("level").copy(id = "a"))) }
    assertEquals(0, store.count(player))
    assertEquals(listOf("a"), store.snapshot(player).map { it.id })
    assertNull(store.live(player))
    assertSame(store.of(player), store.live(player))
    assertEquals(1, store.count(player))
  }

  @Test fun `the backend's state replaces the book`() {
    store.add(player, spec("level"), 0)
    store.replace(player, PlayerState(goals = listOf(spec("biome").copy(id = "b"))))
    assertEquals(listOf("b"), store.snapshot(player).map { it.id })
  }

  @Test fun `removing one or all saves, and a met goal reads as met`() {
    val first = store.add(player, spec("level"), 0)
    val second = store.add(player, spec("level"), 0)
    assertEquals(emptyList(), store.remove(player, "nope"))
    assertEquals(listOf(first.id), store.remove(player, first.id.uppercase()))
    assertEquals(listOf(second.id), data.of(player).goals!!.map { it.id })
    store.finish(player, second.id)
    assertNull(data.of(player).goals)
    assertEquals(second.target, store.now(player, second).progress)
    store.add(player, spec("level"), 0)
    store.add(player, spec("level"), 0)
    assertEquals(2, store.remove(player, null).size)
    store.drop(player)
    assertNull(store.live(player))
  }

  @Test fun `a bar names the goal and where the player stands`() {
    val lang = Texts(mapOf("en" to mapOf("goals.bar_count" to "{title} · {progress}/{target}", "goals.bar_distance" to "{title} · {blocks}")), "en").lang("en")
    assertEquals("Goal · 2/5", GoalStore.label(spec("stat", 500).copy(progress = 200, scale = 100), lang))
    assertEquals("Goal · 0", GoalStore.label(spec("reach", 5).copy(baseline = 5, progress = 9), lang))
    assertEquals("Goal", GoalStore.label(spec("reach").copy(baseline = Goal.UNSET), lang))
    assertEquals("Goal", GoalStore.label(spec("biome"), lang))
  }
}
