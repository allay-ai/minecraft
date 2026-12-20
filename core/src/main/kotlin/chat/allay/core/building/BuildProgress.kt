package chat.allay.core.building

import chat.allay.core.tasks.Task

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

/**
 * How far a builder got, the same on every platform: the build as swapped, its order, where it stands in it, what it
 * skips, what stood in the way, and what it waits for. Each platform's job extends it with the world: clearing,
 * placing, taking from the sources. [known] says whether the game has a block by its id.
 */
abstract class BuildProgress(
  val task: Task,
  val source: Blueprints.Source,
  val title: String,
  var placement: Placement,
  val swaps: MutableList<Pair<String, String>>,
  val skips: MutableSet<String>,
  private val known: (String) -> Boolean,
) {
  /** Null while it downloads again after a restart. */
  var blueprint: Blueprint? = null
    private set
  var states: List<String> = emptyList()
    private set
  /** The lot's surface layer: there and below, air of the build leaves the world's ground alone, and its ground stands on the world's. */
  var surface = -1
    private set
  /** The air the build closes in under its lot's surface: a basement, a pit. It's dug out like the air above. */
  protected var interior: Set<Int> = emptySet()
    private set
  /** How far it cleared the box, top down, as cells of [clearing]. */
  var cleared = 0
  protected var order = IntArray(0)
  protected var signs: Map<Int, List<String>> = emptyMap()
    private set
  /** Player heads' skins by cell, as links to the game's skin server. */
  protected var skins: Map<Int, String> = emptyMap()
    private set
  /** The next of the build's entities, once the blocks are up. */
  var entityNext = 0

  var next = 0
  var placed = 0
  val blocked = mutableListOf<Int>()
  var blockedMore = 0
  var started = false
  var paused = false
  /** What it waits for now, as the player reads it, and since when. */
  var starved: String? = null
  var starvedSince = 0L
  private var looked = 0L

  /** Spots in the way to try again before it goes on from [next]: the player cleared them. */
  val again = ArrayDeque<Int>()

  val total get() = order.size + (blueprint?.entities?.size ?: 0)
  val done get() = blueprint != null && next >= order.size && again.isEmpty() && entityNext >= blueprint!!.entities.size

  /** Blocks in its order. */
  val cells get() = order.size

  /** How far it got, entities included. */
  val progress get() = next + entityNext

  /** The box's volume: every cell it walks while it clears. */
  protected val volume get() = blueprint?.let { it.width * it.height * it.length } ?: 0

  val clearing get() = cleared < volume

  /** Takes [blueprint] on: the palette as swapped, the lot, and the signs' text. The platform orders the cells next. */
  protected fun take(blueprint: Blueprint) {
    this.blueprint = blueprint
    var states = Materials.placed(blueprint.palette, blueprint.dataVersion, known)
    for ((from, to) in swaps) states = Families.apply(states, from, to, known).first
    this.states = states
    surface = Construction.surface(blueprint)
    interior = Construction.interior(blueprint, surface)
    signs = blueprint.blockEntities.filter { it.text.isNotEmpty() }.associate { Shell.pack(it.x, it.y, it.z) to it.text }
    skins = blueprint.blockEntities.mapNotNull { entity -> entity.texture?.let(Construction::skin)?.let { Shell.pack(entity.x, entity.y, entity.z) to it } }.toMap()
  }

  /** The blocks as the world has them again, after a swap: only called once the build is there. */
  protected abstract fun reshape()

  /** Swaps [from] for [to] in what's still to build; returns the shapes [to] lacks. */
  fun swap(from: String, to: String): Set<String> {
    val (swapped, missing) = Families.apply(states, from, to, known)
    states = swapped
    swaps += from to to
    recheck()
    if (blueprint != null) reshape()
    return missing
  }

  /** Leaves every block of [kind] out from here on. */
  fun skip(kind: String) {
    skips += kind
    recheck()
  }

  /** A waiting builder looks again on its next tick: what it waits for may be swapped or skipped now. */
  private fun recheck() {
    if (starved != null) looked = LOOK_TICKS - 1
  }

  /** Whether a waiting builder looks again for what it lacks this tick: every [LOOK_TICKS]. */
  protected fun looks() = ++looked % LOOK_TICKS == 0L

  /** Cells left to build of each kind of block, for the agent. */
  fun remaining(): Map<String, Int> {
    val blueprint = blueprint ?: return emptyMap()
    val counts = HashMap<String, Int>()
    for (i in next until order.size) {
      val cell = order[i]
      val kind = Construction.kind(states[blueprint.at(Shell.x(cell), Shell.y(cell), Shell.z(cell))])
      if (kind !in skips) counts.merge(kind, 1, Int::plus)
    }
    return counts
  }

  /** What's left and nobody can get, by kind, unless swapped or skipped. */
  fun unobtainable(): Map<String, Int> = remaining().filterKeys { kind ->
    Materials.of("minecraft:$kind").unobtainable || !known(kind)
  }

  /** How many of [item] the rest of the build takes, for the player's line. */
  protected fun rest(item: String): Int {
    val bp = blueprint ?: return 0
    var count = 0
    for (i in next until order.size) {
      val cell = order[i]
      val state = states[bp.at(Shell.x(cell), Shell.y(cell), Shell.z(cell))]
      if (Construction.kind(state) in skips) continue
      count += Materials.of(state).items[item] ?: 0
    }
    return count
  }

  protected fun block(cell: Int) {
    if (blocked.size < BLOCKED) blocked += cell else blockedMore++
  }

  /** Spots something stood in the way of, as the world has them. */
  fun blockedSpots(limit: Int): List<Triple<Int, Int, Int>> {
    val bp = blueprint ?: return emptyList()
    return blocked.take(limit).map { placement.world(bp, Shell.x(it), Shell.y(it), Shell.z(it)) }
  }

  /** Goes over the spots that were in the way again. */
  open fun retry() {
    again.addAll(blocked)
    blocked.clear()
    blockedMore = 0
  }

  /** The cell at [i] of the order. */
  fun cellAt(i: Int) = order[i]

  /** What it does now, for the agent's state card. */
  fun describe(): String {
    val state = when {
      blueprint == null -> "downloading the build again"
      done -> "done, every block it could place is up" + if (blocked.isEmpty()) "" else "; ${blocked.size + blockedMore} spots in the way wait for construct retry once the player cleared them, and a new build ends this one"
      !started -> "ready, waiting for construct start"
      paused -> "paused by construct pause"
      starved != null -> "waiting for $starved"
      clearing -> "clearing the site of ground, plants, and trees"
      else -> "building"
    }
    return "building «$title»: $next of ${order.size} cells done ($placed placed), $state" +
      (if (skips.isEmpty()) "" else "; skipping ${skips.joinToString()}") + (if (blocked.isEmpty()) "" else "; ${blocked.size + blockedMore} spots in the way")
  }

  /**
   * What construct status says. [have] counts an item in the sources, null in creative, where nothing is taken.
   * [passed] says whether a cell at the world's x, y, z costs nothing, as the builder sees it: [decor] where something
   * stands, [ground] (the lot's, at its surface or below) on the world's own.
   */
  fun status(have: ((String) -> Int)?, passed: (x: Int, y: Int, z: Int, decor: Boolean, ground: Boolean) -> Boolean): JsonObject = buildJsonObject {
    put("title", title)
    put("done", progress)
    put("total", total)
    put("placed", placed)
    put("state", when {
      !started -> "ready"
      paused -> "paused"
      starved != null -> "waiting"
      done -> "done"
      else -> "building"
    })
    starved?.let { put("waiting_for", it) }
    val unobtainable = unobtainable()
    if (unobtainable.isNotEmpty()) put("unobtainable", buildJsonObject { unobtainable.forEach { (k, v) -> put(k, v) } })
    // What's left against what the sources hold, the biggest first: the player brings what's short.
    val needs = HashMap<String, Int>()
    val bp = blueprint!!
    bp.entities.drop(entityNext).forEach { entity -> Materials.item(entity)?.takeIf { it !in skips }?.let { needs.merge(it, 1, Int::plus) } }
    for (i in next until cells) {
      // Counted per cell: a double slab takes two.
      val cell = cellAt(i)
      val state = states[bp.at(Shell.x(cell), Shell.y(cell), Shell.z(cell))]
      if (Construction.kind(state) in skips) continue
      val kind = Construction.kind(state)
      val ground = Shell.y(cell) <= surface && Construction.ground(kind)
      val decor = Construction.decor(kind)
      if (ground || decor) {
        val (x, y, z) = placement.world(bp, Shell.x(cell), Shell.y(cell), Shell.z(cell))
        // The lot's ground on the world's own costs nothing, as the builder sees it; nor does its decor where something stands.
        if (passed(x, y, z, decor, ground)) continue
      }
      Materials.of(state).items.forEach { (item, n) -> needs.merge(item, n, Int::plus) }
    }
    if (have == null) put("creative", "nothing is taken")
    else put("short", buildJsonArray {
      needs.entries.sortedByDescending { it.value }.forEach { (item, need) ->
        val there = have(item)
        if (there < need) add(buildJsonObject { put("item", item); put("need", need); put("have", there) })
      }
    })
    if (skips.isNotEmpty()) put("skipped", buildJsonArray { skips.forEach { add(it) } })
    if (blocked.isNotEmpty()) {
      put("in_the_way", blocked.size + blockedMore)
      put("first_in_the_way", buildJsonArray { blockedSpots(5).forEach { (x, y, z) -> add("$x $y $z") } })
    }
  }

  /** Its snapshot, in [world] at [blocksPerSecond]: [BuildSave], as every platform writes it. */
  fun save(world: String, blocksPerSecond: Int): JsonObject = SAVES.encodeToJsonElement(BuildSave.serializer(), BuildSave(
    id = source.id, url = source.url, sha256 = source.sha256, bytes = source.bytes, title = title, world = world,
    x = placement.corner.first, y = placement.corner.second, z = placement.corner.third, facing = placement.facing.name.lowercase(),
    mirrored = placement.mirrored, swaps = swaps.map { listOf(it.first, it.second) }, skips = skips.toList(), next = next, placed = placed, entity_next = entityNext, cleared = cleared,
    blocked = blocked.toList(), blocked_more = blockedMore, again = again.toList(), started = started, paused = paused, blocks_per_second = blocksPerSecond,
    starved_since = starvedSince, waiting = starved,
  )).jsonObject

  /** Goes on where [save] stood: the build itself comes once it's downloaded again. */
  fun resume(save: BuildSave) {
    next = save.next
    cleared = save.cleared
    placed = save.placed
    entityNext = save.entity_next
    blocked += save.blocked
    blockedMore = save.blocked_more
    again.addAll(save.again)
    started = save.started
    paused = save.paused
    starvedSince = save.starved_since
    if (save.starved_since > 0) starved = save.waiting ?: "…"
  }

  companion object {
    private val SAVES = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** How often a waiting builder looks again for what it lacks, in ticks. */
    const val LOOK_TICKS = 40L

    /** The most blocked cells a job remembers; past that it only counts them. */
    const val BLOCKED = 4096

    /** A build job's snapshot, or null when it isn't one. */
    fun read(saved: JsonObject): BuildSave? = runCatching { SAVES.decodeFromJsonElement(BuildSave.serializer(), saved) }.getOrNull()
  }
}
