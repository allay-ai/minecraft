package chat.allay.core.tools

/**
 * Laying chests out, without touching Bukkit so tests reach it. Everything is planned in memory and checked:
 * each item's total stays what it was, and a plan that doesn't fit is no plan. The platform writes it in one tick.
 */
object Storage {
  /** What a chest holds; frequent ones get the chests nearest the player. */
  enum class Category(val wire: String) {
    BUILDING("building"), WOOD("wood"), STONE("stone"), ORES("ores"), REDSTONE("redstone"), FOOD("food"), FARMING("farming"),
    MOB_DROPS("mob_drops"), TOOLS("tools"), POTIONS("potions"), OTHER("other");

    companion object {
      fun parse(name: String?): Category? = name?.trim()?.lowercase()?.let { wanted -> entries.firstOrNull { it.wire == wanted } }
    }
  }

  /** How a platform's items behave, so the planner can pool, split, and order them. */
  interface Stacks<T> {
    fun id(item: T): String
    fun amount(item: T): Int
    fun max(item: T): Int
    fun similar(a: T, b: T): Boolean
    fun withAmount(item: T, amount: Int): T
    /** Food the player can eat; the platform knows. */
    fun edible(item: T): Boolean = false
    /** The item as [Layout] matches it: enchantments, names, potions. */
    fun data(item: T): ItemData = ItemData(id(item), amount(item))
  }

  /** A chest (a double chest is one) with its slots; [assign] is what belongs in it, if anything. */
  class Chest<T>(val key: String, val slots: List<T?>, val assign: Assign? = null)

  /** What the player, a sign, or an item frame says belongs in a chest: these items first, then the category. */
  data class Assign(val category: Category? = null, val items: Set<String> = emptySet())

  /** The new slots of each chest, by key, and what each now holds. */
  class Plan<T>(val chests: Map<String, List<T?>>, val labels: Map<String, Category?>, val left: Map<String, Int> = emptyMap())

  private val woods = listOf("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "pale_oak", "bamboo", "crimson", "warped")
  private val ores = setOf("coal", "charcoal", "raw_iron", "raw_gold", "raw_copper", "iron_ingot", "gold_ingot", "copper_ingot", "netherite_ingot", "netherite_scrap",
    "diamond", "emerald", "lapis_lazuli", "quartz", "amethyst_shard", "iron_nugget", "gold_nugget", "copper_nugget", "ancient_debris", "resin_clump", "resin_brick")
  private val redstone = setOf("redstone", "redstone_torch", "repeater", "comparator", "observer", "piston", "sticky_piston", "hopper", "dropper", "dispenser",
    "lever", "daylight_detector", "target", "tripwire_hook", "note_block", "redstone_lamp", "rail", "powered_rail", "detector_rail", "activator_rail", "tnt",
    "slime_block", "honey_block", "crafter", "sculk_sensor", "calibrated_sculk_sensor", "lightning_rod", "redstone_block")
  private val farming = setOf("wheat", "wheat_seeds", "beetroot_seeds", "melon_seeds", "pumpkin_seeds", "torchflower_seeds", "pitcher_pod", "sugar_cane", "cactus",
    "bamboo", "kelp", "bone_meal", "pumpkin", "melon", "hay_block", "cocoa_beans", "nether_wart", "sweet_berries", "glow_berries", "egg", "blue_egg", "brown_egg",
    "leather", "feather", "ink_sac", "glow_ink_sac", "wool", "string", "honeycomb", "turtle_scute", "armadillo_scute", "sapling", "moss_block", "dirt", "farmland")
  private val drops = setOf("rotten_flesh", "bone", "spider_eye", "gunpowder", "ender_pearl", "blaze_rod", "slime_ball", "phantom_membrane", "ghast_tear",
    "magma_cream", "shulker_shell", "prismarine_shard", "prismarine_crystals", "breeze_rod", "nautilus_shell", "echo_shard", "arrow", "nether_star", "rabbit_hide",
    "rabbit_foot", "fermented_spider_eye", "heavy_core", "dragon_breath", "blaze_powder", "ender_eye", "ice_ball")
  private val potions = setOf("potion", "splash_potion", "lingering_potion", "glass_bottle", "experience_bottle", "enchanted_book", "brewing_stand", "cauldron",
    "glistering_melon_slice", "golden_carrot", "rabbit_foot", "lapis_block", "book", "writable_book", "written_book", "bookshelf", "chiseled_bookshelf")
  private val toolSuffixes = listOf("_sword", "_pickaxe", "_axe", "_shovel", "_hoe", "_helmet", "_chestplate", "_leggings", "_boots", "_spear")
  private val tools = setOf("bow", "crossbow", "trident", "mace", "shield", "fishing_rod", "flint_and_steel", "shears", "elytra", "brush", "spyglass", "compass",
    "recovery_compass", "clock", "lead", "name_tag", "saddle", "totem_of_undying", "turtle_helmet", "wolf_armor", "carrot_on_a_stick", "warped_fungus_on_a_stick",
    "bucket", "water_bucket", "lava_bucket", "milk_bucket", "powder_snow_bucket", "map", "filled_map", "firework_rocket", "wind_charge")
  private val stones = listOf("stone", "cobblestone", "deepslate", "andesite", "diorite", "granite", "tuff", "calcite", "blackstone", "basalt", "netherrack",
    "end_stone", "sandstone", "gravel", "sand", "flint", "clay", "brick", "terracotta", "obsidian", "dripstone", "mud", "prismarine", "purpur", "quartz_block")

  /** The category of an item id, by the game's naming. [edible] is the platform's word on food. */
  fun category(id: String, edible: Boolean = false): Category = when {
    edible && id !in setOf("spider_eye", "rotten_flesh", "golden_carrot", "glistering_melon_slice") -> Category.FOOD
    id in potions || id.endsWith("_potion") -> Category.POTIONS
    id in tools || toolSuffixes.any(id::endsWith) || id.endsWith("_horse_armor") || id.endsWith("_harness") -> Category.TOOLS
    id in redstone || id.endsWith("_pressure_plate") || id.endsWith("_button") || id.endsWith("_trapdoor") || id.endsWith("_door") -> Category.REDSTONE
    id in ores || id.endsWith("_ore") || (id.endsWith("_block") && ores.any { id == "${it}_block" || id == "${it.removeSuffix("_ingot")}_block" }) -> Category.ORES
    id in drops -> Category.MOB_DROPS
    id in farming || id.endsWith("_seeds") || id.endsWith("_sapling") || id.endsWith("_wool") || id.endsWith("_leaves") -> Category.FARMING
    woods.any { id.startsWith("${it}_") } || id.endsWith("_log") || id.endsWith("_planks") || id.endsWith("_wood") || id.endsWith("_stem") || id.endsWith("_hyphae") || id == "stick" -> Category.WOOD
    stones.any { id == it || id.startsWith("${it}_") || id.endsWith("_$it") || id.contains("_${it}_") } || id.startsWith("cobbled_") || id.startsWith("polished_") -> Category.STONE
    id.endsWith("_glass") || id == "glass" || id.endsWith("_glass_pane") || id.endsWith("_concrete") || id.endsWith("_concrete_powder") || id.endsWith("_slab") ||
      id.endsWith("_stairs") || id.endsWith("_wall") || id.endsWith("_carpet") || id.endsWith("_bricks") || id.endsWith("_tiles") || id.endsWith("_block") -> Category.BUILDING
    else -> Category.OTHER
  }

  private class Pool<T>(val item: T, var total: Int)

  private fun <T> pool(items: Iterable<T?>, stacks: Stacks<T>): MutableList<Pool<T>> {
    val pools = mutableListOf<Pool<T>>()
    items.filterNotNull().forEach { item ->
      val same = pools.firstOrNull { stacks.similar(it.item, item) }
      if (same == null) pools += Pool(item, stacks.amount(item)) else same.total += stacks.amount(item)
    }
    return pools
  }

  private fun <T> split(pool: Pool<T>, stacks: Stacks<T>): List<T> {
    val max = stacks.max(pool.item).coerceAtLeast(1)
    return (0 until (pool.total + max - 1) / max).map { stacks.withAmount(pool.item, minOf(max, pool.total - it * max)) }
  }

  fun <T> totals(chests: Iterable<List<T?>>, stacks: Stacks<T>): Map<String, Int> =
    chests.flatten().filterNotNull().groupBy { stacks.id(it) }.mapValues { (_, list) -> list.sumOf(stacks::amount) }

  /**
   * Whether writing [after] over [before] keeps every total: the same containers with the same number of slots, no
   * empty or negative stack, and of each kind of item (like stacks, so an enchanted sword isn't a plain one) exactly as
   * many as before. A plan that fails this would make or lose items, so nothing of it may be written.
   */
  fun <T> balanced(before: Map<String, List<T?>>, after: Map<String, List<T?>>, stacks: Stacks<T>): Boolean {
    if (before.keys != after.keys) return false
    if (before.any { (key, slots) -> after[key]!!.size != slots.size }) return false
    if (after.values.flatten().filterNotNull().any { stacks.amount(it) <= 0 }) return false
    val was = pool(before.values.flatten(), stacks)
    val now = pool(after.values.flatten(), stacks)
    return was.size == now.size && was.all { pool -> now.singleOrNull { stacks.similar(it.item, pool.item) }?.total == pool.total }
  }

  /**
   * Groups everything in [chests], given nearest first: each item goes to a chest assigned to it, then to one of its
   * category, and the categories nobody assigned take the free chests in order, the most stacks first. A category
   * that doesn't fit flows into the next chest. Null when everything together doesn't fit.
   */
  fun <T> group(chests: List<Chest<T>>, stacks: Stacks<T>, spec: Layout.Spec = Layout.Spec(by = Layout.By.CATEGORY), block: (ItemData) -> Boolean = { false }): Plan<T>? {
    val pools = pool(chests.flatMap { it.slots }, stacks)
    val category = { pool: Pool<T> -> category(stacks.id(pool.item), stacks.edible(pool.item)) }
    val free = chests.map { it.slots.size }.toMutableList()
    val placed = chests.map { mutableListOf<T>() }
    val labels = chests.map { it.assign?.category ?: it.assign?.items?.firstOrNull()?.let { id -> category(id) } }.toMutableList()

    fun put(index: Int, stack: T): Boolean {
      if (free[index] <= 0) return false
      placed[index] += stack
      free[index]--
      return true
    }

    // Each pool's stacks, placed in order of preference; what's left goes on to the next choice.
    val waiting = pools.associateWith { split(it, stacks).toMutableList() }.toMutableMap()
    fun fill(pool: Pool<T>, targets: List<Int>) {
      val queue = waiting[pool] ?: return
      for (index in targets) while (queue.isNotEmpty() && put(index, queue.first())) queue.removeAt(0)
    }

    // Items a chest names come first, then its category.
    pools.forEach { pool -> fill(pool, chests.indices.filter { stacks.id(pool.item) in (chests[it].assign?.items ?: emptySet()) }) }
    pools.forEach { pool -> fill(pool, chests.indices.filter { chests[it].assign?.category == category(pool) }) }

    // The rest by category, the biggest first, into chests nobody assigned, continuing into the next one.
    val unassigned = chests.indices.filter { chests[it].assign == null }.toMutableList()
    // What the layout's order names first takes the nearest chests; the rest the biggest first.
    val rank = { pool: Pool<T> -> spec.order.indexOfFirst { Layout.matches(it, stacks.data(pool.item), block) }.let { if (it < 0) spec.order.size else it } }
    val byCategory = pools.filter { waiting[it]!!.isNotEmpty() }.groupBy(category)
      .entries.sortedWith(compareBy<Map.Entry<Category, List<Pool<T>>>> { (_, list) -> list.minOf(rank) }.thenByDescending { (_, list) -> list.sumOf { waiting[it]!!.size } })
    for ((kind, list) in byCategory) {
      val start = unassigned.firstOrNull { free[it] > 0 && (labels[it] == null || labels[it] == kind) } ?: break
      val order = unassigned.dropWhile { it != start }
      list.sortedBy { stacks.id(it.item) }.forEach { pool -> fill(pool, order) }
      order.filter { placed[it].isNotEmpty() && labels[it] == null }.forEach { labels[it] = kind }
    }

    // Whatever still waits squeezes into any chest with room, nearest first.
    pools.forEach { pool -> fill(pool, chests.indices.toList()) }
    if (waiting.values.any { it.isNotEmpty() }) return null

    // Inside each chest the layout decides; keep has nothing to keep, since everything moved.
    val inside = spec.copy(keep = emptyList(), mergeOnly = false)
    val result = chests.indices.associate { index ->
      val laid = Layout.lay(placed[index] + List(chests[index].slots.size - placed[index].size) { null }, emptyList(), emptySet(), inside, stacks, block) ?: return null
      if (laid.extra.isNotEmpty()) return null
      chests[index].key to laid.cells
    }
    if (totals(result.values, stacks) != totals(chests.map { it.slots }, stacks)) return null
    return Plan(result, chests.indices.associate { chests[it].key to labels[it] })
  }

  /** Lays each chest out on its own by [spec], as the inventory is. Null when one doesn't fit back. */
  fun <T> sortEach(chests: List<Chest<T>>, stacks: Stacks<T>, spec: Layout.Spec = Layout.Spec(by = Layout.By.CATEGORY), block: (ItemData) -> Boolean = { false }): Plan<T>? {
    val result = chests.associate { chest ->
      val laid = Layout.lay(chest.slots, emptyList(), emptySet(), spec, stacks, block) ?: return null
      if (laid.extra.isNotEmpty()) return null
      chest.key to laid.cells
    }
    return Plan(result, chests.associate { it.key to it.assign?.category })
  }

  /**
   * Pours up to [amount] of [item] into [into]: the like stacks with room first, wherever they are, then the empty
   * slots in [order] (every slot by default). Returns how much didn't fit.
   */
  private fun <T> pour(item: T, amount: Int, into: MutableList<T?>, stacks: Stacks<T>, order: List<Int>? = null, accepts: (T) -> Boolean = { true }): Int {
    var left = amount
    if (left > 0 && !accepts(item)) return left
    for (slot in into.indices) {
      if (left == 0) break
      val there = into[slot] ?: continue
      if (!stacks.similar(there, item) || stacks.amount(there) >= stacks.max(there)) continue
      val put = minOf(left, stacks.max(there) - stacks.amount(there))
      into[slot] = stacks.withAmount(there, stacks.amount(there) + put)
      left -= put
    }
    for (slot in order ?: into.indices.toList()) {
      if (left == 0) break
      if (into[slot] != null) continue
      val put = minOf(left, stacks.max(item))
      into[slot] = stacks.withAmount(item, put)
      left -= put
    }
    return left
  }

  /**
   * Moves what [wanted] matches out of every chest but [targets] into the targets, merging into their stacks first.
   * At most [limit] items move in all, when given. [fixed] slots of a chest give nothing (the hotbar, the hand), and
   * [order] says which empty slots of a target fill first (the main inventory before the hotbar). [accepts] tells what
   * a target may hold: a shulker box takes no shulker box. [share] puts an item under a per-item limit of [shares]
   * (“6 lapis and 8 coal”), counted on top of [limit]. What doesn't fit stays where it was and comes back in
   * [Plan.left]; the rest of each chest stays put.
   */
  fun <T> move(
    chests: List<Chest<T>>,
    targets: Set<String>,
    wanted: (T) -> Boolean,
    stacks: Stacks<T>,
    limit: Int? = null,
    fixed: Map<String, Set<Int>> = emptyMap(),
    order: Map<String, List<Int>> = emptyMap(),
    accepts: (String, T) -> Boolean = { _, _ -> true },
    share: (T) -> Int? = { null },
    shares: Map<Int, Int> = emptyMap(),
  ): Plan<T> {
    val slots = chests.associate { it.key to it.slots.toMutableList() }
    val left = mutableMapOf<String, Int>()
    var budget = limit ?: Int.MAX_VALUE
    val own = shares.toMutableMap()
    for (source in chests.filter { it.key !in targets }) {
      val from = slots[source.key]!!
      for (index in from.indices) {
        if (budget <= 0) break
        if (index in fixed[source.key].orEmpty()) continue
        val item = from[index] ?: continue
        if (!wanted(item)) continue
        val part = share(item)
        val moving = minOf(stacks.amount(item), budget, part?.let { own[it] } ?: Int.MAX_VALUE)
        if (moving <= 0) continue
        var amount = moving
        for (target in chests.filter { it.key in targets }) {
          amount = pour(item, amount, slots[target.key]!!, stacks, order[target.key]) { accepts(target.key, it) }
        }
        budget -= moving - amount
        part?.let { own.computeIfPresent(it) { _, n -> n - (moving - amount) } }
        val stays = stacks.amount(item) - (moving - amount)
        from[index] = if (stays > 0) stacks.withAmount(item, stays) else null
        if (amount > 0) left.merge(stacks.id(item), amount, Int::plus)
      }
    }
    return Plan(slots, chests.associate { it.key to it.assign?.category }, left)
  }

  /**
   * Stashes what [source] holds (the player's inventory) into [chests], given nearest first, the way a player would:
   * each item into the chests that already hold it, then into those a sign or frame gives it ([Chest.assign] items,
   * then category), merging first. Nothing else moves. [fixed] slots of the source stay, and so does what [wanted]
   * leaves out and what no chest is for; [Plan.left] lists what had a chest but no room in it.
   */
  fun <T> stash(
    source: Chest<T>,
    chests: List<Chest<T>>,
    stacks: Stacks<T>,
    fixed: Set<Int> = emptySet(),
    wanted: (T) -> Boolean = { true },
    accepts: (String, T) -> Boolean = { _, _ -> true },
  ): Plan<T> {
    val slots = (chests + source).associate { it.key to it.slots.toMutableList() }
    val from = slots[source.key]!!
    val left = mutableMapOf<String, Int>()
    for (index in from.indices) {
      if (index in fixed) continue
      val item = from[index] ?: continue
      if (!wanted(item)) continue
      val id = stacks.id(item)
      // What the chests held before the stash, so an item never follows another that only just arrived.
      val holding = chests.filter { chest -> chest.slots.any { it != null && stacks.similar(it, item) } }
      val named = chests.filter { id in it.assign?.items.orEmpty() } +
        chests.filter { it.assign?.category != null && it.assign.category == category(id, stacks.edible(item)) }
      val homes = (holding + named).distinct()
      if (homes.isEmpty()) continue
      var amount = stacks.amount(item)
      for (home in homes) amount = pour(item, amount, slots[home.key]!!, stacks) { accepts(home.key, it) }
      from[index] = if (amount > 0) stacks.withAmount(item, amount) else null
      if (amount > 0) left.merge(id, amount, Int::plus)
    }
    return Plan(slots, chests.associate { it.key to it.assign?.category }, left)
  }

  /** The main contents of a chest, biggest first: “iron_ingot” to 192. */
  fun <T> top(slots: List<T?>, stacks: Stacks<T>, limit: Int = 4): List<Pair<String, Int>> =
    totals(listOf(slots), stacks).entries.sortedByDescending { it.value }.take(limit).map { it.key to it.value }
}
