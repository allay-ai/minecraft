package chat.allay.core.building

/** How fast a builder goes, on every platform: Bukkit's pace is the one (the owner settled it for 7.0.0). */
object Pace {
  /** Blocks a second at speed 0: as fast as a tick allows, 50 blocks, which a server takes without a stutter. */
  const val FASTEST = 1000

  /**
   * The builder's budget for this tick, from what [budget] it kept: a tick's worth of [blocksPerSecond] more, but never
   * more than one tick's worth, or one block for a slow builder. A paused builder catches up on nothing.
   */
  fun refill(budget: Double, blocksPerSecond: Int): Double {
    val perSecond = if (blocksPerSecond == 0) FASTEST else blocksPerSecond
    return minOf(budget + perSecond / 20.0, maxOf(1.0, perSecond / 20.0))
  }
}
