package chat.allay.core

import chat.allay.core.tools.Death
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** [Death.scrub]: the history never names a player the victim may not learn about. */
class DeathTest {
  @Test fun `a hidden killer becomes a player`() {
    assertEquals("Steve was slain by a player", Death.scrub("Steve was slain by Alex", listOf("Alex")))
  }

  @Test fun `only whole names go, so a name inside another stays`() {
    assertEquals("Steve was shot by Alex_2", Death.scrub("Steve was shot by Alex_2", listOf("Alex")))
    assertEquals("Steve fell while fighting a player using [Bow]", Death.scrub("Steve fell while fighting Alex_2 using [Bow]", listOf("Alex", "Alex_2")))
  }

  @Test fun `named players and an empty message stay as they are`() {
    assertEquals("Steve drowned", Death.scrub("Steve drowned", listOf("Alex")))
    assertNull(Death.scrub(null, listOf("Alex")))
  }

  @Test fun `drops pile by kind, the biggest piles first, and the rest only count`() {
    val (drops, more) = Death.piles(listOf("dirt" to 64, "torch" to 3, "dirt" to 10, "stone" to 20))
    assertEquals(listOf("dirt" to 74, "stone" to 20, "torch" to 3), drops!!.toList())
    assertNull(more)
    val many = (1..25).map { "item_$it" to it }
    val (kept, rest) = Death.piles(many)
    assertEquals(Death.MAX_DROPS, kept!!.size)
    assertEquals(25, kept.values.first())
    assertEquals(5, rest)
    assertEquals(null to null, Death.piles(emptyList()))
  }
}
