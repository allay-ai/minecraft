package chat.allay.core

import chat.allay.core.tasks.Pool
import chat.allay.core.tasks.Reservations
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import chat.allay.core.menus.Chest

class PoolTest {
  private data class Stack(val id: String, val count: Int)

  /** A chest of stacks, taken from first slot first. */
  private class Chest(override val place: String, vararg stacks: Stack) : Pool.Place<Stack> {
    val slots = stacks.toMutableList()

    override fun count(match: (Stack) -> Boolean) = slots.filter(match).sumOf { it.count }

    override fun take(match: (Stack) -> Boolean, amount: Int): List<Stack> {
      val taken = mutableListOf<Stack>()
      var left = amount
      for (index in slots.indices) {
        if (left <= 0) break
        val stack = slots[index]
        if (!match(stack) || stack.count == 0) continue
        val n = minOf(left, stack.count)
        taken += Stack(stack.id, n)
        slots[index] = Stack(stack.id, stack.count - n)
        left -= n
      }
      return taken
    }
  }

  private val coal = { stack: Stack -> stack.id == "coal" }

  private fun pool(vararg chests: Chest, dropped: List<Chest> = emptyList()) = Pool(chests.toList(), dropped) { stack: Stack -> stack.count }

  @Test fun `free counts what nobody holds, the task's own holds too`() {
    val a = Chest("a", Stack("coal", 10), Stack("iron", 4))
    val b = Chest("b", Stack("coal", 3))
    val holds = Reservations()
    holds.reserve("other", "a", "coal", 4)
    holds.reserve("task", "b", "coal", 5)
    // b holds 3 but 5 are booked there: it gives nothing, never less.
    assertEquals(6, pool(a, b).free(coal, "coal", holds, "task"))
  }

  @Test fun `reserve books place by place and says when it falls short`() {
    val a = Chest("a", Stack("coal", 4))
    val b = Chest("b", Stack("coal", 10))
    val holds = Reservations()
    assertTrue(pool(a, b).reserve(coal, "coal", 6, holds, "task"))
    assertEquals(mapOf("a" to mapOf("coal" to 4), "b" to mapOf("coal" to 2)), holds.of("task"))
    // 8 are left free; asking for 9 books those 8 anyway and answers false.
    assertFalse(pool(a, b).reserve(coal, "coal", 9, holds, "other"))
    assertEquals(mapOf("b" to mapOf("coal" to 8)), holds.of("other"))
  }

  @Test fun `takeReserved takes only what the task holds, where it holds it`() {
    val a = Chest("a", Stack("coal", 4))
    val b = Chest("b", Stack("coal", 10))
    val holds = Reservations()
    holds.reserve("task", "b", "coal", 5)
    val (taken, short) = pool(a, b).takeReserved(coal, "coal", 3, holds, "task")
    assertEquals(listOf(Stack("coal", 3)), taken)
    assertNull(short)
    assertEquals(4, a.count(coal))
    assertEquals(7, b.count(coal))
    assertEquals(mapOf("b" to mapOf("coal" to 2)), holds.of("task"))
  }

  @Test fun `takeReservedFrom names the place someone emptied`() {
    val a = Chest("a", Stack("coal", 1))
    val b = Chest("b", Stack("coal", 10))
    val holds = Reservations()
    holds.reserve("task", "a", "coal", 3)
    holds.reserve("task", "b", "coal", 3)
    val (parts, short) = pool(a, b).takeReservedFrom(coal, "coal", 6, holds, "task")
    assertEquals(listOf("a" to listOf(Stack("coal", 1))), parts.map { it.first.place to it.second })
    assertSame(a, short)
    // What it took counts off the holds; the rest of a's stays held until the task lets it go.
    assertEquals(mapOf("a" to mapOf("coal" to 2), "b" to mapOf("coal" to 3)), holds.of("task"))
  }

  @Test fun `a place the look left out is where it fell short`() {
    val a = Chest("a", Stack("coal", 2))
    val gone = Chest("gone", Stack("coal", 8))
    val holds = Reservations()
    holds.reserve("task", "a", "coal", 2)
    holds.reserve("task", "gone", "coal", 4)
    val (parts, short) = pool(a, dropped = listOf(gone)).takeReservedFrom(coal, "coal", 6, holds, "task")
    assertEquals(listOf(Stack("coal", 2)), parts.flatMap { it.second })
    assertSame(gone, short)
    assertEquals(8, gone.count(coal))
  }

  @Test fun `enough taken leaves the dropped places alone`() {
    val a = Chest("a", Stack("coal", 5))
    val gone = Chest("gone", Stack("coal", 8))
    val holds = Reservations()
    holds.reserve("task", "a", "coal", 5)
    holds.reserve("task", "gone", "coal", 4)
    val (_, short) = pool(a, dropped = listOf(gone)).takeReserved(coal, "coal", 5, holds, "task")
    assertNull(short)
  }
}
