package chat.allay.core.building

import chat.allay.core.tools.ClientTool
import chat.allay.core.tools.ToolError
import chat.allay.core.tools.ToolOutput
import chat.allay.core.tools.ToolScope
import chat.allay.core.tools.string

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * The builder's own tool on every platform: what's left, go, pause, swap or skip a kind of block, and the spots in the
 * way again. [builder] finds the asker's job as the platform checks them (a player, a building agent with a build);
 * [status] is construct status with the world's part; [refusal] says why a block can't be built with, if it can't.
 */
class ConstructTool<C : ToolScope, J : BuildProgress>(
  private val builder: (C) -> J,
  private val status: (C, J) -> JsonObject,
  private val refusal: (String) -> String?,
) : ClientTool<C> {
  override val name = "construct"

  override fun run(context: C, args: JsonObject): ToolOutput {
    val job = builder(context)
    val task = context.requireTask()
    val agents = context.requireAgents()
    if (job.blueprint == null) throw ToolError("the build is still downloading; wait a few seconds")
    val lang = context.lang
    return when (val action = args.string("action")?.lowercase()) {
      "status" -> ToolOutput(status(context, job), lang.text("summary.construct_status", "done" to job.progress, "total" to job.total))
      "start" -> {
        val unobtainable = job.unobtainable()
        if (unobtainable.isNotEmpty()) throw ToolError("no survival player gets ${unobtainable.entries.joinToString { "${it.key} (${it.value})" }}: ask the player what to build them with (swap) or to leave them out (skip), then start")
        job.started = true
        job.paused = false
        agents.changed(task)
        ToolOutput(buildJsonObject { put("started", true); put("note", "it builds by itself now and says itself what it waits for; you wake when it's done or the player writes. End this wake with wait, without seconds") }, lang.text("summary.construct_started"))
      }
      "pause" -> {
        job.paused = true
        agents.changed(task)
        ToolOutput(buildJsonObject { put("paused", true) }, lang.text("summary.construct_paused"))
      }
      "resume" -> {
        job.paused = false
        job.started = true
        agents.changed(task)
        ToolOutput(buildJsonObject { put("resumed", true) }, lang.text("summary.construct_resumed"))
      }
      "swap" -> {
        val from = args.string("from")?.lowercase()?.removePrefix("minecraft:") ?: throw ToolError("swap needs from: the block in the build, like cobblestone")
        val to = args.string("to")?.lowercase()?.removePrefix("minecraft:") ?: throw ToolError("swap needs to: the block to build with instead")
        refusal(to)?.let { throw ToolError(it) }
        if (!Families.has(job.states, from)) throw ToolError("the build has no $from; status names what's left")
        val missing = job.swap(from, to)
        agents.changed(task)
        ToolOutput(buildJsonObject {
          put("swapped", "$from → $to")
          if (missing.isNotEmpty()) put("missing", buildJsonArray { missing.forEach { add(it) } })
        }, lang.text("summary.build_swapped", "from" to from, "to" to to))
      }
      "skip" -> {
        val block = args.string("block")?.lowercase()?.removePrefix("minecraft:") ?: throw ToolError("skip needs block: the kind to leave out, like glass_pane")
        val entities = job.blueprint!!.entities.drop(job.entityNext).any { Materials.item(it) == block }
        if (block !in job.remaining() && !entities) throw ToolError("nothing of $block is left to build")
        job.skip(block)
        agents.changed(task)
        ToolOutput(buildJsonObject { put("skipped", block) }, lang.text("summary.construct_skipped", "block" to block))
      }
      "retry" -> {
        val count = job.blocked.size + job.blockedMore
        job.retry()
        agents.changed(task)
        ToolOutput(buildJsonObject { put("again", count) }, lang.text("summary.construct_retry", "count" to count))
      }
      else -> throw ToolError("action is status, start, pause, resume, swap, skip, or retry, not $action")
    }
  }
}
