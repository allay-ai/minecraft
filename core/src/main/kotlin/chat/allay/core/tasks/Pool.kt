package chat.allay.core.tasks

/**
 * What a task may take from the places automation looked at, under [Reservations], the same on every platform: [list]
 * the places a look found, [dropped] those a later look left out (a chest that turned unfit, the ender chest out of
 * reach), [size] how many items a stack of [I] holds.
 */
class Pool<I, S : Pool.Place<I>>(private val list: List<S>, private val dropped: List<S>, private val size: (I) -> Int) {
  /** One place items come from, as the pool reads it: its name in [Reservations], what it holds, and taking from it. */
  interface Place<I> {
    val place: String

    fun count(match: (I) -> Boolean): Int

    /** Takes up to [amount] of what [match] finds; returns what it took. */
    fun take(match: (I) -> Boolean, amount: Int): List<I>
  }

  /** How many [match] finds that nobody holds yet, [task] included: a task never books the same items twice. */
  fun free(match: (I) -> Boolean, key: String, holds: Reservations, task: String): Int =
    list.sumOf { (it.count(match) - holds.held(it.place, key)).coerceAtLeast(0) }

  /** Reserves [amount] of [key] for [task], from the places that have them; false when there aren't enough. */
  fun reserve(match: (I) -> Boolean, key: String, amount: Int, holds: Reservations, task: String): Boolean {
    var left = amount
    for (source in list) {
      if (left <= 0) break
      val free = (source.count(match) - holds.held(source.place, key)).coerceAtLeast(0)
      val take = minOf(left, free)
      if (take > 0) holds.reserve(task, source.place, key, take)
      left -= take
    }
    return left <= 0
  }

  /**
   * Takes [amount] the task reserved, place by place. Returns what it took and the place it fell short at, if any:
   * someone took what was reserved there.
   */
  fun takeReserved(match: (I) -> Boolean, key: String, amount: Int, holds: Reservations, task: String): Pair<List<I>, S?> =
    takeReservedFrom(match, key, amount, holds, task).let { (parts, short) -> parts.flatMap { it.second } to short }

  /**
   * [takeReserved], keeping each stack with the place it came from, so a refusal can put it back there. A place the
   * look left out ([dropped]) where the task holds [key] counts as the place it fell short at.
   */
  fun takeReservedFrom(match: (I) -> Boolean, key: String, amount: Int, holds: Reservations, task: String): Pair<List<Pair<S, List<I>>>, S?> {
    val taken = mutableListOf<Pair<S, List<I>>>()
    var left = amount
    val held = holds.of(task)
    for (source in list) {
      if (left <= 0) break
      val mine = held[source.place]?.get(key) ?: continue
      val want = minOf(left, mine)
      val got = source.take(match, want)
      val n = got.sumOf(size)
      if (got.isNotEmpty()) taken += source to got
      holds.take(task, source.place, key, n)
      left -= n
      if (n < want) return taken to source
    }
    if (left > 0) dropped.firstOrNull { held[it.place]?.get(key) != null }?.let { return taken to it }
    return taken to null
  }
}
