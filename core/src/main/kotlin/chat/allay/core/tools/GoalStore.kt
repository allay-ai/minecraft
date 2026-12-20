package chat.allay.core.tools

import chat.allay.core.Lang
import chat.allay.core.PlayerData
import chat.allay.core.PlayerState
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max

/**
 * The goals of the players online, one [GoalBook] each. The goals are part of each player's state on the backend
 * ([PlayerData]); while the player plays, the book here is the live copy. Each platform keeps the boss bars, the polling,
 * and the game's events, and comes here for the books.
 */
class GoalStore(private val data: PlayerData, private val max: () -> Int) {
  private val books = ConcurrentHashMap<UUID, GoalBook>()

  /** The player's live book, made from their state in memory the first time. */
  fun of(uuid: UUID): GoalBook = books.computeIfAbsent(uuid) { GoalBook(data.of(it).goals.orEmpty(), max) }

  /** The player's live book, or null while they have none. */
  fun live(uuid: UUID): GoalBook? = books[uuid]

  /** How many goals an online player has; safe from any thread. */
  fun count(uuid: UUID): Int = books[uuid]?.all()?.size ?: 0

  /** A player's goals, from the live book or the state in memory; safe from any thread. */
  fun snapshot(uuid: UUID): List<Goal> = books[uuid]?.all() ?: data.of(uuid).goals.orEmpty()

  /**
   * The backend sent the player's state after they joined: their goals replace the empty book they started with. Call it
   * on the server thread, together with the bars' reset.
   */
  fun replace(uuid: UUID, state: PlayerState) {
    books[uuid] = GoalBook(state.goals.orEmpty(), max)
  }

  /** Starts tracking [spec] for the player, counted from [start] (a statistic's value or the distance to a place), and saves. */
  fun add(uuid: UUID, spec: Goal, start: Long): Goal {
    // A place's bar fills with the distance covered, so its target is the distance at the start.
    val target = if (spec.kind == "reach") max(1, start) else spec.target
    val goal = of(uuid).add { id -> spec.copy(id = id, baseline = start, target = target, createdAt = System.currentTimeMillis()) }
    save(uuid)
    return goal
  }

  /** [goal] as the book has it now; met when the book no longer has it, since a met goal leaves the book. */
  fun now(uuid: UUID, goal: Goal): Goal = of(uuid).all().firstOrNull { it.id == goal.id } ?: goal.copy(progress = goal.target)

  /** Removes one goal by [id], or every goal when it's null, and saves; returns the ids removed. */
  fun remove(uuid: UUID, id: String?): List<String> {
    val book = of(uuid)
    val removed = if (id == null) book.all().map { it.id }.also { book.clear() } else listOfNotNull(book.remove(id)?.id)
    if (removed.isNotEmpty()) save(uuid)
    return removed
  }

  /** A met goal leaves the book, and the state saves. */
  fun finish(uuid: UUID, id: String) {
    of(uuid).remove(id)
    save(uuid)
  }

  /** The player left or was erased: the book goes. */
  fun drop(uuid: UUID) {
    books.remove(uuid)
  }

  /** Puts the live book into the player's state, which goes to the backend a few seconds later. */
  fun save(uuid: UUID) {
    val book = books[uuid] ?: return
    data.update(uuid) { it.copy(goals = book.all().takeIf(List<Goal>::isNotEmpty)) }
  }

  companion object {
    /** What the bar says, in the player's language: the title, then where the player stands. */
    fun label(goal: Goal, lang: Lang): String = when (goal.kind) {
      "reach" -> if (goal.baseline == Goal.UNSET) goal.title else lang.text("goals.bar_distance", "title" to goal.title, "blocks" to max(0, goal.target - goal.progress))
      "advancement", "biome", "dimension" -> goal.title
      else -> lang.text("goals.bar_count", "title" to goal.title, "progress" to goal.progress / goal.scale, "target" to goal.target / goal.scale)
    }
  }
}
