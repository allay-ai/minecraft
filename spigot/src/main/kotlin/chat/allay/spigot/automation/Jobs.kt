package chat.allay.spigot.automation

import chat.allay.core.PlayerSettings
import chat.allay.core.building.BuildSave
import chat.allay.core.tasks.Agents
import chat.allay.core.tasks.Kind
import chat.allay.core.tasks.Output
import chat.allay.core.tasks.Outputs
import chat.allay.core.tasks.Task
import chat.allay.core.tools.ToolError
import chat.allay.core.tools.string
import chat.allay.spigot.tools.Tool

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.bukkit.Tag
import org.bukkit.block.Block
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.inventory.BrewEvent
import org.bukkit.event.inventory.FurnaceSmeltEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.plugin.Plugin

/**
 * The jobs agents leave running in furnaces and brewing stands, and the tools that start them. The game drives the
 * work; these listen for it, refill what was reserved, and stop the agent when someone gets in the way.
 */
object Jobs : Listener {
  lateinit var automation: Automation

  /** A job that works through blocks: the listener asks it about each of its blocks' events. */
  interface BlockJob : Automation.Job {
    val task: Task
    val blocks: Collection<Block>
    fun smelted(block: Block) {}
    fun brewed(block: Block) {}
    /** Every second: does the world still look the way the job left it? */
    fun check() {}
  }

  /** A job that comes back after its player left or the server stopped (since 6.35): it goes into the agent's snapshot. */
  interface Lasting : BlockJob {
    fun snapshot(): JsonObject

    /** What it does now, for the agent's state card. */
    fun describe(): String
  }

  /** A job from its snapshot, by the type it saved. */
  fun restore(task: Task, player: Player, saved: JsonObject): Lasting? = when (saved.string("type")) {
    Furnaces.TYPE -> Furnaces.restore(task, player, saved)
    Stands.TYPE -> Stands.restore(task, player, saved)
    BuildSave.TYPE -> Building.restore(task, player, saved)
    else -> null
  }

  /** Lets [job] go without undoing anything: the furnaces and stands keep what's in them, and the game carries on. */
  fun detach(job: Agents.Job) {
    // A build stops ticking; what it placed stays, and its snapshot carries on from there.
    if (job is Building.Job) job.cancel() else if (job is BlockJob) remove(job)
  }

  private val running = mutableListOf<BlockJob>()

  fun add(job: BlockJob) {
    running += job
  }

  fun remove(job: BlockJob) {
    running -= job
  }

  private fun of(block: Block) = running.firstOrNull { job -> block in job.blocks }

  fun busy(block: Block) = of(block) != null

  /** Whether a job of another task than [task] works [block]. */
  fun busy(block: Block, task: Task) = of(block)?.let { it.task.id != task.id } == true

  /**
   * Whether [block]'s chunk is loaded. A job's furnaces and stands stand still in an unloaded chunk, as in the game, so
   * its checks skip them there instead of loading the chunk, and the job goes on once someone comes back.
   */
  fun loaded(block: Block) = block.world.isChunkLoaded(block.x shr 4, block.z shr 4)

  /** Whether [job] still works; a finished one stays on its agent for collect. */
  fun active(job: Agents.Job) = job is BlockJob && job in running

  fun start(plugin: Plugin) {
    plugin.server.scheduler.runTaskTimer(plugin, Runnable { running.toList().forEach(BlockJob::check) }, 20L, 20L)
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  fun onSmelt(event: FurnaceSmeltEvent) {
    val job = of(event.block) ?: return
    // The furnace takes the item after the event; the job looks a tick later.
    automation.later { job.smelted(event.block) }
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  fun onBrew(event: BrewEvent) {
    val job = of(event.block) ?: return
    automation.later { job.brewed(event.block) }
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  fun onBreak(event: BlockBreakEvent) {
    val job = of(event.block) ?: return
    automation.interfered(job.task, automation.text(job.task, "automation.reason.broken", "block" to event.block.type.key.key, "x" to event.block.x, "y" to event.block.y, "z" to event.block.z))
  }

  fun output(player: Player, value: JsonElement?): Output<Block>? = Outputs.parse(value) { list ->
    Blocks.list(player, list, automation.settings().pauseDistance).map(Blocks::root).onEach { block ->
      // Output only goes in, so a sorter's input chest is fine.
      Blocks.unsuitable(player, block, adding = true)?.let { throw ToolError("the chest at ${block.x} ${block.y} ${block.z} can't be used: ${it.model}") }
    }
  }

  /**
   * Where [kind]'s output goes for this call: [value] when given, else what the player chose before. With [remember]
   * the choice is kept in their settings for later tasks of the kind.
   */
  fun target(player: Player, value: JsonElement?, kind: Kind, settings: PlayerSettings, remember: Boolean): Output<Block>? {
    val given = output(player, value)
    if (given != null && remember) settings.update(player.uniqueId) { it.copy(outputs = it.outputs + (kind.wire to encode(given))) }
    return given ?: settings.of(player.uniqueId).outputs[kind.wire]?.let { runCatching { decode(player, it) }.getOrNull() }
  }

  private fun spot(block: Block) = Outputs.Spot(block.world.name, block.x, block.y, block.z)

  /** Where [to] puts things, for the model. */
  fun describe(to: Output<Block>) = Outputs.describe(to, ::spot)

  /** Items as the model reads them in a report: “12 × glass, 1 × bucket”. */
  fun counts(items: List<ItemStack>) = items.groupBy { it.type.key.key }.entries.joinToString(", ") { (id, stacks) -> "${stacks.sumOf { it.amount }} × $id" }

  /** The output the player chose for [kind], as a tool result shows it, or null. */
  fun saved(player: Player, kind: Kind, settings: PlayerSettings): String? = settings.of(player.uniqueId).outputs[kind.wire]

  fun encode(output: Output<Block>): String = Outputs.encode(output, ::spot)

  /** An output a job saved; its chests are asked again as it delivers, so nothing here checks how far they are. */
  fun decodeSaved(text: String): Output<Block>? = Outputs.decode(text, Blocks::at)

  /** A saved output, or null when its chests are in another world now, gone, or out of reach. */
  private fun decode(player: Player, text: String): Output<Block>? = Outputs.decode(text) chest@{ saved ->
    val spot = Outputs.spot(saved)?.takeIf { it.world == player.world.name } ?: return@chest null
    player.world.getBlockAt(spot.x, spot.y, spot.z).takeIf { block ->
      block.location.add(0.5, 0.5, 0.5).distance(player.location) <= automation.settings().pauseDistance && Blocks.unsuitable(player, block, adding = true) == null
    }
  }

  /**
   * Puts [items] where [to] says; what doesn't fit goes to the inventory, then at the player's feet. Chests named at the
   * start are asked again, since a job delivers long after it: one that turned unfit (someone's claim, open, gone,
   * another world, farther than `automation.pause_distance`) is skipped. While the player is dead or gone, what's left
   * drops at [at] instead of into an inventory that loses it.
   */
  fun deliver(player: Player, items: List<ItemStack>, to: Output<Block>, at: Block? = null) {
    var left = items
    val settings = automation.settings()
    val chests = when (to) {
      // The player's ender chest only while they're here: a gone player's would lose it.
      is Output.Chests -> to.blocks.filter { Sources.fits(player, it, settings.pauseDistance, adding = true) && (!Blocks.ender(it) || present(player)) }
      // The chests around that already hold each item, nearest first, as a player would put it away.
      Output.Auto -> if (!present(player)) emptyList() else Blocks.near(player.location, settings.radius) { Blocks.storage(it.type) }.map(Blocks::root).distinct()
        .filter { Blocks.unsuitable(player, it, adding = true) == null }
      Output.Inventory -> emptyList()
    }
    for (block in chests) {
      val inventory = Blocks.inventory(player, block) ?: continue
      val box = Blocks.box(block)
      left = left.flatMap { item ->
        val holds = to !is Output.Auto || inventory.contents.any { it != null && it.isSimilar(item) }
        if (!holds || (box && Tag.SHULKER_BOXES.isTagged(item.type))) listOf(item) else inventory.addItem(item).values.toList()
      }
    }
    give(player, left, at = at)
  }

  val all: List<Tool> = listOf(Furnaces.tool, Stands.tool, Crafting.tool, AnvilWork.tool, GrindstoneWork.tool, Building.tool)
}
