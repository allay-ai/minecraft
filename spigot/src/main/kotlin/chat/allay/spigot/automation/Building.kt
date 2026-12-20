package chat.allay.spigot.automation

import chat.allay.core.Permissions
import chat.allay.core.backend.Protocol
import chat.allay.core.building.Blueprint
import chat.allay.core.building.Blueprints
import chat.allay.core.building.BuildProgress
import chat.allay.core.building.ConstructTool
import chat.allay.core.building.Construction
import chat.allay.core.building.Materials
import chat.allay.core.building.Pace
import chat.allay.core.building.Placement
import chat.allay.core.building.Shapes
import chat.allay.core.building.Shell
import chat.allay.core.tasks.Agents
import chat.allay.core.tasks.Kind
import chat.allay.core.tasks.Task
import chat.allay.core.tasks.TaskLimits
import chat.allay.core.tools.Dimensions
import chat.allay.core.tools.DraftSide
import chat.allay.core.tools.ToolError
import chat.allay.spigot.of
import chat.allay.spigot.tools.Previews
import chat.allay.spigot.tools.id
import chat.allay.spigot.tools.Tool
import chat.allay.spigot.tools.ToolContext

import kotlin.math.abs
import kotlin.math.sqrt
import kotlinx.serialization.json.JsonObject
import org.bukkit.Bukkit
import org.bukkit.GameMode
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.Tag
import org.bukkit.World
import org.bukkit.block.Block
import org.bukkit.block.BlockFace
import org.bukkit.block.Chest
import org.bukkit.block.Container
import org.bukkit.block.Sign
import org.bukkit.block.data.BlockData
import org.bukkit.block.data.type.Leaves
import org.bukkit.block.sign.Side
import org.bukkit.boss.BarColor
import org.bukkit.boss.BarStyle
import org.bukkit.boss.BossBar
import org.bukkit.enchantments.Enchantment
import org.bukkit.entity.Player
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.block.BlockPlaceEvent
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.Damageable
import org.bukkit.plugin.Plugin
import org.bukkit.scheduler.BukkitTask
import java.util.UUID

/**
 * The builder (since 6.37): an agent of kind building that builds its player's preview from their own blocks, at its
 * tier's speed, as a player would: each block taken from the inventory, the ender chest when allowed, or the chests
 * around, and placed through a [BlockPlaceEvent], so claims refuse it and CoreProtect logs it. Short of something, it
 * waits and says what, and goes on by itself once it's there; the model wakes only when the player must decide. What
 * it placed stays when it stops. Its shape never changes: only where it stands, how it faces, and what it's made of.
 */
object Building {
  lateinit var plugin: Plugin

  /** How often it reads its sources again while it builds, in ticks: chests are found once in a while, not per block. */
  private const val SOURCES_TICKS = 40

  /** How many cells of its box it looks at a tick while it clears them: looking is cheap, breaking costs the budget. */
  private const val CHECKS = 4096

  /** How many cells it looks past while it waits, for the next one that needs something: past that it just goes on. */
  private const val UPCOMING = 4096

  /** The tools a block may need for its drops, besides a hand. */
  private val TOOLS = listOf("pickaxe", "shovel", "axe", "hoe")

  /** The most blocks of one tree it fells, and how far from the log it started at. */
  private const val TREE = 512
  private const val TREE_REACH = 12

  class Job(
    task: Task,
    private val owner: UUID,
    source: Blueprints.Source,
    title: String,
    val world: World,
    placement: Placement,
    swaps: MutableList<Pair<String, String>>,
    skips: MutableSet<String>,
    private val blocksPerSecond: Int,
  ) : BuildProgress(task, source, title, placement, swaps, skips, Previews::known), Jobs.Lasting {
    private var datas: Array<BlockData?> = emptyArray()
    /** Cells whose block the game would settle otherwise (fences joined, stairs turned, doors whole), as placed. */
    private var shaped: Map<Int, BlockData> = emptyMap()
    /** What it broke this tick, for the player. */
    private val loot = mutableListOf<ItemStack>()
    /** What found no room, dropped at the player's feet in a few stacks once in a while instead of one by one. */
    private val spill = mutableListOf<ItemStack>()
    private var spillAge = 0
    private var reminded = 0L
    private var budget = 0.0
    private var sources: Sources? = null
    private var sourcesAge = 0
    private var ticker: BukkitTask? = null
    private var bar: BossBar? = null
    private var ended = false

    override val blocks: Collection<Block> get() = emptyList()

    /** Every block it could place is up: what's left are spots in the way, for a retry once the player cleared them. */
    override val finished get() = done

    /** Takes [blueprint] on: the palette as swapped, the order, and the signs' text. Server thread. */
    fun ready(blueprint: Blueprint) {
      take(blueprint)
      resolve()
      run()
    }

    /** Ticks it, unless it already does or it ended. */
    private fun run() {
      if (ticker == null && !ended && blueprint != null) ticker = plugin.server.scheduler.runTaskTimer(plugin, Runnable { tick() }, 1L, 1L)
    }

    private fun resolve() {
      val blueprint = blueprint ?: return
      datas = Previews.datas(blueprint, states, placement)
      shape()
      val stage = IntArray(states.size) { index ->
        val data = datas[index]
        when {
          data == null -> Construction.SOLID
          data.material == Material.WATER || data.material == Material.LAVA -> Construction.LIQUID
          data.material.isSolid -> Construction.SOLID
          else -> Construction.ATTACHED
        }
      }
      order = Construction.order(blueprint, stage)
    }

    override fun reshape() {
      datas = Previews.datas(blueprint ?: return, states, placement)
      shape()
    }

    private fun shape() {
      shaped = Previews.shaped(blueprint ?: return, states, placement)
    }

    /** What goes at [cell] of palette entry [index], as placed. */
    private fun data(cell: Int, index: Int) = shaped[cell] ?: datas[index]

    private fun player(): Player? = Bukkit.getPlayer(owner)?.takeIf { it.isOnline }

    private fun tick() {
      if (ended || blueprint == null) return
      val player = player() ?: return
      Previews.blueprints.touch(source.sha256)
      val automation = Jobs.automation
      val limits = task.limits
      val (low, high) = placement.bounds(blueprint!!)
      val far = player.world != world || distance(player, low, high) > (limits?.pause_distance ?: automation.settings().pauseDistance)
      bar(player, far)
      if (!started || paused || far) return
      if (starved != null) return starve(player)
      budget = Pace.refill(budget, blocksPerSecond)
      val creative = player.gameMode == GameMode.CREATIVE
      if (!creative && (sources == null || ++sourcesAge >= SOURCES_TICKS)) {
        sources = Sources.around(player, automation.settings().radius, task.scope)
        sourcesAge = 0
      }
      try {
        if (!clear(player, creative)) return
        build(player, creative)
      } finally {
        hand(player)
      }
    }

    /**
     * Clears the box of what the world grew there where the build has air, top down, so nothing falls into a hole:
     * ground above the lot, trees, plants, and a basement's or a pit's ground below it. What a player built stays.
     * True once it's through.
     */
    private fun clear(player: Player, creative: Boolean): Boolean {
      val bp = blueprint ?: return false
      val layer = bp.width * bp.length
      var checks = 0
      while (cleared < volume && budget >= 1.0 && checks++ < CHECKS) {
        val i = cleared
        val y = bp.height - 1 - i / layer
        val z = (i % layer) / bp.width
        val x = i % bp.width
        // Under the lot's surface the world's ground stays, but for the air the build closes in: a basement, a pit.
        if (!bp.filled(x, y, z) && (y > surface || Shell.pack(x, y, z) in interior)) {
          val (wx, wy, wz) = placement.world(bp, x, y, z)
          if (!world.isChunkLoaded(wx shr 4, wz shr 4)) return false
          val block = world.getBlockAt(wx, wy, wz)
          if (!block.isEmpty && !block.isLiquid) budget -= dig(player, block, creative)
        }
        cleared++
      }
      return cleared >= volume
    }

    /**
     * Puts what it broke this tick into the inventory, then its chests, in full stacks; what finds no room falls at the
     * player's feet every couple of seconds, in as few stacks as it makes.
     */
    private fun hand(player: Player) {
      if (loot.isNotEmpty()) {
        val chests = sources?.list.orEmpty().filter { !it.place.contains('#') }
        spill += stacks(loot).mapNotNull { item ->
          var left: ItemStack? = player.inventory.addItem(item).values.firstOrNull()
          for (chest in chests) left = left?.let(chest::add) ?: break
          left
        }
        loot.clear()
      }
      if (spill.isNotEmpty() && ++spillAge >= SOURCES_TICKS) drop(player)
    }

    /** Drops what found no room, merged, where the player stands, or at the build when they're gone. */
    private fun drop(player: Player?) {
      spillAge = 0
      if (spill.isEmpty()) return
      val at = player?.takeIf { it.isOnline && it.world == world }?.location
        ?: blueprint?.let { bp -> placement.world(bp, 0, 0, 0).let { (x, y, z) -> Location(world, x + 0.5, y + 1.0, z + 0.5) } } ?: return
      stacks(spill).forEach { world.dropItemNaturally(at, it) }
      spill.clear()
    }

    /** [items] merged into as few full stacks as they make. */
    private fun stacks(items: List<ItemStack>): List<ItemStack> {
      val merged = mutableListOf<ItemStack>()
      for (item in items) {
        var left = item.amount
        for (stack in merged) {
          if (left == 0) break
          if (!stack.isSimilar(item) || stack.amount >= stack.maxStackSize) continue
          val moved = minOf(left, stack.maxStackSize - stack.amount)
          stack.amount += moved
          left -= moved
        }
        while (left > 0) {
          val moved = minOf(left, item.maxStackSize.coerceAtLeast(1))
          merged += item.clone().apply { amount = moved }
          left -= moved
        }
      }
      return merged
    }

    /**
     * Breaks [block] for the build if the world grew it: ground, stone, plants, and whole trees, as [player] would, through the break event claims and loggers listen to; what drops
     * goes to the player. How many blocks it broke, 0 when it stays: each one costs the budget, as placing does.
     */
    private fun dig(player: Player, block: Block, creative: Boolean): Int {
      val key = block.type.key.key
      return when {
        Construction.log(key) -> fell(player, block, creative)
        Tag.LEAVES.isTagged(block.type) -> if ((block.blockData as? Leaves)?.isPersistent == false && crack(player, block, creative)) 1 else 0
        Construction.natural(key) -> if (crack(player, block, creative)) 1 else 0
        else -> 0
      }
    }

    /**
     * Breaks [block] as [player] would. It drops what a hand gets, or, for a block that needs a tool, what the worst
     * fitting tool of the sources gets, which wears for it; without one, nothing, as by hand. A container's contents
     * go to the player whatever the mode; in creative nothing else drops, as in the game.
     */
    private fun crack(player: Player, block: Block, creative: Boolean): Boolean {
      val event = BlockBreakEvent(block, player)
      Bukkit.getPluginManager().callEvent(event)
      if (event.isCancelled) return false
      when (val state = block.state) {
        is Chest -> state.blockInventory.let { loot += it.contents.filterNotNull().filter { item -> !item.type.isAir }; it.clear() }
        is Container -> state.inventory.let { loot += it.contents.filterNotNull().filter { item -> !item.type.isAir }; it.clear() }
      }
      if (!creative && event.isDropItems) loot += drops(block)
      block.setType(Material.AIR, false)
      return true
    }

    /** What [block] drops as the builder breaks it: see [crack]. */
    private fun drops(block: Block): Collection<ItemStack> {
      val hand = ItemStack(Material.AIR)
      if (block.isPreferredTool(hand)) return block.getDrops(hand, player())
      val (source, stack) = tool(TOOLS) { block.isPreferredTool(ItemStack(it.type)) } ?: return emptyList()
      // A plain tool of its kind: its enchantments stay the player's, so silk touch takes no grass and fortune doubles nothing.
      val drops = block.getDrops(ItemStack(stack.type), player())
      wear(source, stack)
      return drops
    }

    /**
     * Fells the tree [log] belongs to: its logs, and the leaves around them that the game lets decay. A log without
     * such leaves is a player's and stays; so does anything of the build already standing.
     */
    private fun fell(player: Player, log: Block, creative: Boolean): Int {
      val logs = linkedSetOf(log)
      val leaves = linkedSetOf<Block>()
      val queue = ArrayDeque(listOf(log))
      while (queue.isNotEmpty() && logs.size + leaves.size < TREE) {
        val at = queue.removeFirst()
        for (dx in -1..1) for (dy in -1..1) for (dz in -1..1) {
          val next = at.getRelative(dx, dy, dz)
          if (next in logs || next in leaves || abs(next.x - log.x) > TREE_REACH || abs(next.z - log.z) > TREE_REACH) continue
          if (built(next)) continue
          val fromLog = Construction.log(at.type.key.key)
          when {
            Construction.log(next.type.key.key) && fromLog -> { logs += next; queue += next }
            // Leaves only as far as the logs reach, so a neighbour's crown stays.
            Tag.LEAVES.isTagged(next.type) && (next.blockData as? Leaves)?.let { !it.isPersistent && it.distance <= 4 } == true -> { leaves += next; queue += next }
          }
        }
      }
      if (leaves.isEmpty()) return 0
      if (!crack(player, log, creative)) return 0
      // Top down, so nothing of it is left hanging.
      return 1 + (logs - log + leaves).sortedByDescending { it.y }.count { crack(player, it, creative) }
    }

    /** Whether [block] is part of the build already standing: the builder never fells its own. */
    private fun built(block: Block): Boolean {
      val bp = blueprint ?: return false
      if (block.world != world) return false
      val (x, y, z) = placement.local(bp, block.x, block.y, block.z) ?: return false
      val index = bp.at(x, y, z)
      if (bp.empty[index]) return false
      return data(Shell.pack(x, y, z), index)?.let(block.blockData::matches) == true
    }

    /**
     * Whether [cell]'s block stands there already: as the build has it, a mob head as Steve's, or the lot's ground on
     * the world's own ground, which stays as the world has it (dirt for stone), but only at the lot's surface and below.
     */
    private fun there(cell: Int, state: String, data: BlockData, block: Block): Boolean {
      if (block.blockData.matches(data)) return true
      if (Shell.y(cell) <= surface && Construction.ground(Construction.kind(state)) && Previews.land(block)) return true
      return Materials.steve(state)?.let { Previews.turned(it, placement) }?.let(block.blockData::matches) == true
    }

    /** Places the build's blocks, then its entities, as far as this tick's budget goes. */
    private fun build(player: Player, creative: Boolean) {
      while (budget >= 1.0 && (again.isNotEmpty() || next < order.size)) {
        val retrying = again.isNotEmpty()
        val cell = if (retrying) again.first() else order[next]
        // Moves past this cell, whichever queue it came from.
        val step = { if (retrying) again.removeFirst() else next++ }
        val bp = blueprint!!
        val index = bp.at(Shell.x(cell), Shell.y(cell), Shell.z(cell))
        val state = states[index]
        val data = data(cell, index)
        if (data == null || Construction.kind(state) in skips) {
          step()
          continue
        }
        val (x, y, z) = placement.world(bp, Shell.x(cell), Shell.y(cell), Shell.z(cell))
        // Past the world's height nothing stands: the game would take the block and place nothing.
        if (y < world.minHeight || y >= world.maxHeight) {
          block(cell)
          step()
          continue
        }
        // An unloaded chunk waits for someone to come near, as the game does.
        if (!world.isChunkLoaded(x shr 4, z shr 4)) break
        val block = world.getBlockAt(x, y, z)
        val steve = Materials.steve(state)?.let { Previews.turned(it, placement) }
        // The lot's tufts and flowers never contend with what stands there: that spot is passed by.
        if (Construction.decor(Construction.kind(state)) && !Previews.open(block)) {
          step()
          continue
        }
        if (there(cell, state, data, block)) {
          step()
          placed++
          continue
        }
        // The world's own ground, plants, and trees make way; what a player built stays in the way.
        if (!Previews.open(block)) {
          val broken = dig(player, block, creative)
          if (broken == 0) {
            block(cell)
            step()
            continue
          }
          budget -= broken
        }
        var cost = Materials.of(state)
        if (cost.unobtainable) {
          step()
          continue
        }
        var placing = data
        // No such mob head at hand: Steve's goes up for free instead.
        if (!creative && steve != null && lacking(player, cost) != null) {
          placing = steve
          cost = Materials.Cost(free = true)
        }
        if (!creative) {
          val lacking = lacking(player, cost)
          if (lacking != null) return starve(player, lacking)
        }
        val item = cost.items.keys.firstOrNull()?.let { Material.matchMaterial(it) } ?: placing.material
        if (place(player, block, placing, item, cell)) {
          if (!creative) pay(player, cost)
          placed++
        } else {
          block(cell)
        }
        step()
        budget -= 1.0
      }
      if (next < order.size || again.isNotEmpty()) return
      if (!entities(player, creative)) return
      finish(player)
    }

    /**
     * The build's frames, paintings, and armor stands, once every block is up: empty, each for its item, through the
     * events claims listen to. True when they're all there.
     */
    private fun entities(player: Player, creative: Boolean): Boolean {
      val bp = blueprint ?: return false
      while (entityNext < bp.entities.size) {
        if (budget < 1.0) return false
        val entity = bp.entities[entityNext]
        val item = Materials.item(entity)
        if (item == null || item in skips) {
          entityNext++
          continue
        }
        val (x, y, z) = Construction.hangs(entity, bp, placement)
        if (y < world.minHeight || y >= world.maxHeight) {
          blockedMore++
          entityNext++
          continue
        }
        if (!world.isChunkLoaded(x shr 4, z shr 4)) return false
        val cost = Materials.Cost(mapOf(item to 1))
        if (!creative) {
          val lacking = lacking(player, cost)
          if (lacking != null) {
            starve(player, lacking)
            return false
          }
        }
        when (Decorations.place(player, world.getBlockAt(x, y, z), entity, bp, placement)) {
          Decorations.Result.PLACED -> {
            if (!creative) pay(player, cost)
            placed++
          }
          Decorations.Result.THERE -> placed++
          Decorations.Result.REFUSED -> blockedMore++
        }
        entityNext++
        budget -= 1.0
      }
      return true
    }

    /** Starts waiting for [lacking], as the player reads it. */
    private fun starve(player: Player, lacking: String) {
      val automation = Jobs.automation
      starved = lacking
      starvedSince = System.currentTimeMillis()
      reminded = starvedSince
      automation.say(player, task, automation.text(task, "building.waiting", "items" to lacking))
      automation.changed(task)
    }

    /**
     * What the next thing to build costs: the next cell's block the builder would place, or once they're up, the next
     * entity's item. Skipped kinds, what nobody gets, and what stands there already are passed by, as the builder
     * passes them; null when nothing near needs anything, and it goes on.
     */
    private fun upcoming(): Materials.Cost? {
      val bp = blueprint ?: return null
      var looked = 0
      for (cell in again.asSequence() + (next until order.size).asSequence().map { order[it] }) {
        if (++looked > UPCOMING) return null
        val index = bp.at(Shell.x(cell), Shell.y(cell), Shell.z(cell))
        val state = states[index]
        val data = data(cell, index) ?: continue
        if (Construction.kind(state) in skips) continue
        val cost = Materials.of(state)
        if (cost.unobtainable) continue
        val (x, y, z) = placement.world(bp, Shell.x(cell), Shell.y(cell), Shell.z(cell))
        if (y >= world.minHeight && y < world.maxHeight && world.isChunkLoaded(x shr 4, z shr 4)) {
          val block = world.getBlockAt(x, y, z)
          if (there(cell, state, data, block) || Construction.decor(Construction.kind(state)) && !Previews.open(block)) continue
        }
        // A mob head waits for nothing: Steve's stands in.
        return if (Materials.steve(state) != null) Materials.Cost.NOTHING else cost
      }
      for (i in entityNext until bp.entities.size) {
        val item = Materials.item(bp.entities[i]) ?: continue
        if (item !in skips) return Materials.Cost(mapOf(item to 1))
      }
      return null
    }

    /** Waits for what it lacks: it looks again every two seconds, reminds now and then, and gives up after its hours. */
    private fun starve(player: Player) {
      if (!looks()) return
      val automation = Jobs.automation
      val now = System.currentTimeMillis()
      if (now - starvedSince > automation.agents.parkHours(task) * 3_600_000L) {
        return automation.end(task, automation.text(task, "automation.park_expired", "hours" to automation.agents.parkHours(task)))
      }
      if (now - reminded >= automation.settings().remindMinutes * 60_000L) {
        reminded = now
        automation.say(player, task, automation.text(task, "building.still_waiting", "items" to starved))
      }
      sources = Sources.around(player, automation.settings().radius, task.scope)
      sourcesAge = 0
      val cost = upcoming()
      if (cost != null && player.gameMode != GameMode.CREATIVE && lacking(player, cost) != null) return
      starved = null
      starvedSince = 0L
      automation.say(player, task, automation.text(task, "building.going_on"))
      automation.changed(task)
    }

    /** What the player lacks for [cost], as they read it; null when it's all there. */
    private fun lacking(player: Player, cost: Materials.Cost): String? {
      val sources = sources ?: return null
      val automation = Jobs.automation
      for ((item, count) in cost.items) {
        if (sources.count { Crafting.key(it) == item } < count) return automation.itemName(player, item) + " ×${rest(item)}"
      }
      if (cost.water && sources.count { it.type == Material.WATER_BUCKET } < 1) return automation.itemName(player, "water_bucket")
      cost.tool?.let { kind -> if (tool(listOf(kind)) == null) return automation.text(task, "building.tool_$kind") }
      return null
    }

    /** Takes what [cost] says from the sources: items, a tool's wear; a lava bucket's bucket comes back. */
    private fun pay(player: Player, cost: Materials.Cost) {
      val sources = sources ?: return
      for ((item, count) in cost.items) {
        var left = count
        for (source in sources.list) {
          if (left == 0) break
          left -= source.take({ Crafting.key(it) == item }, left).sumOf { it.amount }
        }
        if (item == "lava_bucket") give(player, listOf(ItemStack(Material.BUCKET)))
      }
      cost.tool?.let { kind -> tool(listOf(kind))?.let { (source, stack) -> wear(source, stack) } }
    }

    /** The tool of [kinds] that [fits] to wear next: the worst tier first, then the most worn. */
    private fun tool(kinds: List<String>, fits: (ItemStack) -> Boolean = { true }): Pair<Sources.Source, ItemStack>? {
      val sources = sources ?: return null
      return sources.list.flatMap { source -> source.slots().filterNotNull().map { source to it } }
        .mapNotNull { (source, stack) -> kinds.firstNotNullOfOrNull { Construction.wearOrder(stack.type.key.key, it) }?.let { Triple(source, stack, it) } }
        .filter { fits(it.second) }
        .sortedWith(compareBy<Triple<Sources.Source, ItemStack, Int>> { it.third }.thenByDescending { (it.second.itemMeta as? Damageable)?.damage ?: 0 })
        .firstOrNull()?.let { it.first to it.second }
    }

    /** One use of [stack] from [source], as the game wears a tool: Unbreaking spares some, an unbreakable one never wears, a worn-out one breaks. */
    private fun wear(source: Sources.Source, stack: ItemStack) {
      val meta = stack.itemMeta as? Damageable ?: return
      if (meta.isUnbreakable || !Construction.wears(stack.getEnchantmentLevel(Enchantment.UNBREAKING))) return
      val taken = source.take({ it.isSimilar(stack) }, 1).firstOrNull() ?: return
      val worn = taken.itemMeta as Damageable
      worn.damage = worn.damage + 1
      taken.itemMeta = worn
      if (worn.damage >= taken.type.maxDurability) return
      source.add(taken)?.let { give(player() ?: return, listOf(it)) }
    }

    /** Places [data] at [block] as [player] would, through the event claims and loggers listen to; false when refused. */
    private fun place(player: Player, block: Block, data: BlockData, item: Material, cell: Int): Boolean {
      val placing = data.clone()
      // Leaves of a build stay: the player placed them, as the game marks leaves a player places.
      if (placing is Leaves) placing.isPersistent = true
      val replaced = block.state
      block.setBlockData(placing, false)
      val event = BlockPlaceEvent(block, replaced, block.getRelative(BlockFace.DOWN), ItemStack(if (item.isItem) item else Material.STONE), player, true, EquipmentSlot.HAND)
      Bukkit.getPluginManager().callEvent(event)
      if (event.isCancelled || !event.canBuild()) {
        replaced.update(true, false)
        return false
      }
      skins[cell]?.let { skin -> Decorations.skin(block, skin) }
      signs[cell]?.let { text ->
        val sign = block.state as? Sign ?: return@let
        val front = sign.getSide(Side.FRONT)
        text.take(4).forEachIndexed { i, line -> front.setLine(i, line.take(90)) }
        sign.update(false, false)
      }
      return true
    }

    override fun retry() {
      super.retry()
      run()
    }

    private fun finish(player: Player) {
      ticker?.cancel()
      ticker = null
      val automation = Jobs.automation
      val skipped = skips.joinToString().ifEmpty { "nothing" }
      val blockedNote = if (blocked.isEmpty()) "" else "; ${blocked.size + blockedMore} spots were in the way or a claim refused them, first at " +
        blockedSpots(5).joinToString("; ") { "${it.first} ${it.second} ${it.third}" } + " (construct retry builds them once the player cleared them)"
      automation.post(task, "[job] the build is done: $placed blocks placed, skipped kinds: $skipped$blockedNote")
      drop(player)
      bar?.removeAll()
      bar = null
    }

    private fun bar(player: Player, far: Boolean) {
      val automation = Jobs.automation
      val bar = bar ?: Bukkit.createBossBar("", BarColor.GREEN, BarStyle.SEGMENTED_10).also { bar = it }
      if (player !in bar.players) bar.addPlayer(player)
      val total = this.total.coerceAtLeast(1)
      bar.progress = (progress.toDouble() / total).coerceIn(0.0, 1.0)
      val key = when {
        !started -> "building.bar_ready"
        paused -> "building.bar_paused"
        far -> "building.bar_far"
        starved != null -> "building.bar_waiting"
        clearing -> "building.bar_clearing"
        else -> "building.bar"
      }
      bar.color = if (starved != null || far || paused) BarColor.YELLOW else BarColor.GREEN
      bar.setTitle(automation.text(task, key, "title" to title, "done" to progress, "total" to total, "percent" to (progress * 100L / total).toInt(), "items" to (starved ?: "")))
    }

    override fun cancel() {
      ended = true
      ticker?.cancel()
      ticker = null
      drop(player())
      bar?.removeAll()
      bar = null
      Jobs.remove(this)
    }

    override fun snapshot(): JsonObject = save(world.name, blocksPerSecond)
  }

  private fun distance(player: Player, low: Triple<Int, Int, Int>, high: Triple<Int, Int, Int>): Double {
    val at = player.location
    val dx = maxOf(low.first - at.x, 0.0, at.x - high.first - 1)
    val dy = maxOf(low.second - at.y, 0.0, at.y - high.second - 1)
    val dz = maxOf(low.third - at.z, 0.0, at.z - high.third - 1)
    return sqrt(dx * dx + dy * dy + dz * dz)
  }

  /** The builder's site for a new building agent: the player's preview becomes its job, waiting for the agent's go. */
  fun site(task: Task, player: Player): Agents.Site {
    val preview = Previews.of(player) ?: throw ToolError("the player has no build in preview: preview one with build first, then start the builder")
    val config = Jobs.automation.building()
    val limits = config.tiers.of(player.isOp) { player.hasPermission(Permissions.build(it)) }
    val job = Job(task, player.uniqueId, preview.source, preview.title, preview.world, preview.placement, preview.swaps.toMutableList(), mutableSetOf(), limits.blocksPerSecond)
    job.ready(preview.blueprint)
    Jobs.add(job)
    // The preview goes once the job holds the build: a failure above leaves it for the next try.
    Previews.clear(player)
    val (low, high) = preview.placement.bounds(preview.blueprint)
    val anchor = Protocol.Position((low.first + high.first) / 2, low.second, (low.third + high.third) / 2, Dimensions.id(preview.world), preview.world.name)
    return Agents.Site(anchor, job, TaskLimits(limits.pauseDistance, limits.parkHours))
  }

  /** A build job from its snapshot: it downloads the build again off the server thread, then goes on where it stood. */
  fun restore(task: Task, player: Player, saved: JsonObject): Jobs.Lasting? {
    val save = BuildProgress.read(saved) ?: return null
    val world = Bukkit.getWorld(save.world) ?: return null
    val facing = DraftSide.entries.firstOrNull { it.name.equals(save.facing, ignoreCase = true) } ?: return null
    val source = Blueprints.Source(save.id, save.url, save.sha256, save.bytes)
    val job = Job(task, player.uniqueId, source, save.title, world, Placement(Triple(save.x, save.y, save.z), facing, save.mirrored),
      save.swaps.mapNotNull { if (it.size == 2) it[0] to it[1] else null }.toMutableList(), save.skips.toMutableSet(), save.blocks_per_second)
    job.resume(save)
    Jobs.add(job)
    plugin.server.scheduler.runTaskAsynchronously(plugin, Runnable {
      val blueprint = runCatching { Previews.blueprints.load(source) }
      plugin.server.scheduler.runTask(plugin, Runnable {
        blueprint.onSuccess(job::ready).onFailure { Jobs.automation.post(task, "[job] the build couldn't be downloaded again (${it.message}); tell the player and finish") }
      })
    })
    return job
  }

  /** The builder's own tool: what's left, go, pause, swap or skip a kind of block, and the spots in the way again. */
  val tool: Tool = ConstructTool<ToolContext, Job>(
    builder = { context ->
      val player = context.requirePlayer()
      val task = context.requireTask()
      val automation = context.features.automation
      automation.require(player, task, Kind.BUILDING)
      automation.agent(task).job as? Job ?: throw ToolError("this builder has no build; finish and tell the player")
    },
    status = { context, job -> status(job, context.requirePlayer()) },
    refusal = Previews::refusal,
  )

  /** What construct status says, with what the sources hold and what stands in the world. */
  private fun status(job: Job, player: Player): JsonObject {
    val sources = if (player.gameMode == GameMode.CREATIVE) null else Sources.around(player, Jobs.automation.settings().radius, job.task.scope)
    return job.status(sources?.let { sources -> { item: String -> sources.count { Crafting.key(it) == item } } }) { x, y, z, decor, ground ->
      val there = job.world.getBlockAt(x, y, z)
      decor && !Previews.open(there) || ground && Previews.land(there)
    }
  }
}
