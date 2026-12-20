package chat.allay.core

import chat.allay.core.building.Pace
import kotlin.test.Test
import kotlin.test.assertEquals

class PaceTest {
  @Test fun `a tick adds a twentieth of the speed`() {
    assertEquals(5.0, Pace.refill(0.0, 100))
    // What a tick left over carries on, up to the cap.
    assertEquals(1.0, Pace.refill(0.5, 10))
  }

  @Test fun `a builder never holds more than a tick's worth`() {
    // After a pause the budget stays at one tick's blocks, not a second's.
    var budget = 0.0
    repeat(40) { budget = Pace.refill(budget, 100) }
    assertEquals(5.0, budget)
  }

  @Test fun `a slow builder saves up to one block`() {
    assertEquals(0.25, Pace.refill(0.0, 5))
    var budget = 0.0
    repeat(10) { budget = Pace.refill(budget, 5) }
    assertEquals(1.0, budget)
  }

  @Test fun `speed 0 is fifty blocks a tick`() {
    assertEquals(50.0, Pace.refill(0.0, 0))
    assertEquals(50.0, Pace.refill(50.0, 0))
  }
}
