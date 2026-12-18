package chat.allay.modcore.gametest

import chat.allay.core.SealedFile
import chat.allay.core.Updates
import chat.allay.core.WhatsNew
import chat.allay.core.tools.CLIENT_TOOLS
import chat.allay.core.tools.OPERATOR_TOOLS
import chat.allay.core.tools.ToolError
import chat.allay.modcore.Mod
import chat.allay.modcore.ModPlayer
import chat.allay.modcore.gametest.Players.run
import chat.allay.modcore.gametest.Players.survivor
import chat.allay.modcore.tools.Tools
import chat.allay.modcore.tools.Marks

import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import net.minecraft.core.BlockPos
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.permissions.LevelBasedPermissionSet
import net.minecraft.server.players.NameAndId
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.Vec3
import java.io.File
import java.nio.file.Files
import java.util.Optional

/** Allay on a real server with real players: the platform, the locator bar, marks, and books. */
class AllayGameTests {
  private fun equal(helper: GameTestHelper, actual: Any?, expected: Any?, what: String) =
    helper.assertTrue(actual == expected, "$what: expected $expected, got $actual")

  @GameTest
  fun allayRunsOnTheTestServer(helper: GameTestHelper) {
    val allay = Mod.allay
    helper.assertTrue(allay != null, "Allay is on")
    helper.assertTrue(Mod.loader.id in setOf("fabric", "neoforge"), "a loader the backend knows: ${Mod.loader.id}")
    equal(helper, allay!!.game.loader, Mod.loader.id, "the loader the backend hears")
    helper.succeed()
  }

  @GameTest
  fun theModOffersExactlyTheToolsOfTheProtocol(helper: GameTestHelper) {
    equal(helper, Tools.all().map { it.name }.toSet(), CLIENT_TOOLS, "the tools")
    equal(helper, Tools.all().filter { it.operator }.map { it.name }.toSet(), OPERATOR_TOOLS, "the operator tools")
    helper.succeed()
  }

  @GameTest
  fun theChatHistoryHearsWhispersAndWhatAllaySends(helper: GameTestHelper) {
    val history = Mod.allay!!.history
    val asker = survivor(helper)
    val other = survivor(helper, Vec3(2.5, 2.0, 1.5))
    fun lines(from: ServerPlayer) = history.waiting.filter { it.from.uuid == from.uuid.toString() }
    // The game's own /msg, as the player types it: modcore's mixin hears it.
    helper.level.server.commands.performPrefixedCommand(other.createCommandSourceStack(), "msg ${asker.gameProfile.name} got 12 diamonds?")
    // Allay sends a reply for the asker through the same command, and a line to the chat: each kept once.
    val reply = run(asker, "send_message", buildJsonObject { put("text", "sorry, none left"); put("to", other.gameProfile.name) })
    equal(helper, reply.result.jsonObject["channel"]?.jsonPrimitive?.content, "private", "where the reply went")
    run(asker, "send_message", buildJsonObject { put("text", "anyone selling diamonds?") })
    helper.assertTrue(runCatching { run(asker, "send_message", buildJsonObject { put("text", "hi"); put("to", "nobody-here") }) }.exceptionOrNull() is ToolError, "nobody to write to")
    // The backend is out of reach in the tests, so the lines wait; a round that failed puts them back.
    helper.succeedWhen {
      val theirs = lines(other).map { Triple(it.channel, it.to?.name, it.text) }
      helper.assertTrue(theirs == listOf(Triple("private", asker.gameProfile.name, "got 12 diamonds?")), "the other's whisper: $theirs")
      val mine = lines(asker).map { Triple(it.channel, it.to?.name, it.text) }
      helper.assertTrue(mine == listOf(Triple("private", other.gameProfile.name, "sorry, none left"), Triple("public", null, "anyone selling diamonds?")), "what Allay sent: $mine")
      asker.discard()
      other.discard()
    }
  }

  @GameTest
  fun nearbyPlayersAreTheLocatorBarsAndNoMore(helper: GameTestHelper) {
    val asker = survivor(helper)
    val other = survivor(helper, Vec3(1.5, 2.0, 3.5))
    val result = run(asker, "get_nearby_players").result.jsonObject
    // Players of other tests may stand on the bar too; the one two blocks away is ours.
    val players = result["players"]!!.jsonArray.map { it.jsonObject }
    val seen = players.firstOrNull { it["distance"]!!.jsonPrimitive.int == 2 }
    helper.assertTrue(seen != null, "the other player is on the bar: $players")
    // The other player never agreed here, so the model reads a label instead of their name.
    helper.assertTrue(players.none { it["name"]!!.jsonPrimitive.content == other.gameProfile.name }, "a stranger's name stays hidden: $players")
    equal(helper, seen!!.keys, setOf("name", "distance", "direction"), "what the bar tells")
    asker.discard()
    other.discard()
    helper.succeed()
  }

  @GameTest
  fun completionOffersPanelButNotTheWordsItReplaced(helper: GameTestHelper) {
    val allay = Mod.allay!!
    val operator = survivor(helper)
    val player = survivor(helper, Vec3(2.5, 2.0, 1.5))
    val players = helper.level.server.playerList
    players.op(NameAndId(operator.gameProfile), Optional.of(LevelBasedPermissionSet.GAMEMASTER), Optional.empty())
    try {
      val offered = allay.commands.complete(ModPlayer(operator), "allay", listOf(""))
      helper.assertTrue("panel" in offered && "locale" in offered && "chathistory" in offered, "an operator gets panel, locale, and chathistory: $offered")
      // Since 7.0 link, init, and status open the panel and stay hidden (decision-11).
      helper.assertTrue(offered.none { it in setOf("link", "init", "status") }, "no hidden synonym: $offered")
      equal(helper, allay.commands.complete(ModPlayer(operator), "allay", listOf("st")), emptyList<String>(), "status isn't completed")
      val theirs = allay.commands.complete(ModPlayer(player), "allay", listOf(""))
      helper.assertTrue(theirs.none { it in setOf("panel", "link", "init", "status", "locale") }, "a player gets no admin's word: $theirs")
    } finally {
      players.deop(NameAndId(operator.gameProfile))
      operator.discard()
      player.discard()
    }
    helper.succeed()
  }

  @GameTest(maxTicks = 120)
  fun whatsNewReachesOperatorsOnceAVersion(helper: GameTestHelper) {
    val allay = Mod.allay!!
    // A jar of its own: 6.39.0 after 6.38.0, on a server that last ran 6.37.0.
    val folder = Files.createTempDirectory("allay-whats-new").toFile()
    val releases = listOf(
      WhatsNew.Release("6.39.0", new = 2, improved = 0, fixed = 1, points = mapOf("en" to listOf("Newest point"))),
      WhatsNew.Release("6.38.0", new = 1, improved = 1, fixed = 0, points = mapOf("en" to listOf("Older point"))),
    )
    val sealed = SealedFile(File(folder, Updates.SEALED), { "game test" }, "allay whats-new test", allay.platform.log)
    // And GitHub's newest release is 6.40.0.
    val newest = """{"releases":[{"version":"6.40.0","new":1,"improved":0,"fixed":0,"points":{"en":["Out point"]}}]}"""
    val updates = Updates(allay.platform, allay.locales, { allay.config }, allay.buttons, sealed, releases, "6.39.0", folder) { newest }
    File(folder, Updates.FILE).writeText("""{"announced":"6.37.0","previous":"6.36.0"}""")
    updates.start(installed = true)
    equal(helper, updates.baseline, "6.37.0", "what a reader without a record saw")
    updates.check()
    equal(helper, updates.latest?.to, "6.40.0", "the newer release")
    val operator = survivor(helper)
    val players = helper.level.server.playerList
    // The test server's own level for operators is no level at all, so the test names a game master's.
    players.op(NameAndId(operator.gameProfile), Optional.of(LevelBasedPermissionSet.GAMEMASTER), Optional.empty())
    val player = survivor(helper, Vec3(2.5, 2.0, 1.5))
    // A quick rejoin brings it once.
    updates.joined(ModPlayer(operator))
    updates.joined(ModPlayer(operator))
    updates.joined(ModPlayer(player))
    helper.succeedWhen {
      val titles = operator.chat.filter { "Allay updated" in it }
      equal(helper, titles, listOf("※ Allay updated from 6.37.0 to 6.39.0: 3 new features, 1 improvement, 1 fix"), "the operator's title")
      helper.assertTrue(" • Newest point" in operator.chat && " • Older point" in operator.chat, "the points, newest first: ${operator.chat}")
      helper.assertTrue(operator.chat.any { "[Full list]" in it && "[Don’t show again]" in it }, "the buttons: ${operator.chat}")
      equal(helper, operator.chat.filter { "is out" in it }, listOf("※ Allay 6.40.0 is out, this server runs 6.39.0: 1 new feature"), "the newer release, once")
      helper.assertTrue(" • Out point" in operator.chat && operator.chat.any { "[Download]" in it }, "its point and the download: ${operator.chat}")
      helper.assertTrue(player.chat.none { "Allay updated" in it || "is out" in it }, "a player without allay.notify.updates sees nothing")
      players.deop(NameAndId(operator.gameProfile))
      operator.discard()
      player.discard()
      folder.deleteRecursively()
    }
  }

  @GameTest
  fun marksShowToTheAskerAlone(helper: GameTestHelper) {
    val asker = survivor(helper)
    val other = survivor(helper, Vec3(2.5, 2.0, 1.5))
    val chest = helper.absolutePos(BlockPos(1, 2, 3))
    helper.level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState())
    asker.packets()
    other.packets()
    val output = run(asker, "show_marks", buildJsonObject {
      putJsonArray("marks") {
        addJsonObject {
          put("x", chest.x)
          put("y", chest.y)
          put("z", chest.z)
          put("label", "Chest")
        }
      }
    })
    equal(helper, output.result.jsonObject["shown"]!!.jsonPrimitive.int, 1, "marks shown")
    equal(helper, asker.packets().count { it is ClientboundAddEntityPacket }, 2, "the asker's box and label")
    equal(helper, other.packets().count { it is ClientboundAddEntityPacket }, 0, "what anyone else sees")
    helper.assertTrue(Marks.clear(asker), "the marks go on cancel")
    asker.discard()
    other.discard()
    helper.succeed()
  }

  @GameTest
  fun marksNeverLightOres(helper: GameTestHelper) {
    val asker = survivor(helper)
    val ore = helper.absolutePos(BlockPos(1, 2, 3))
    helper.level.setBlockAndUpdate(ore, Blocks.DIAMOND_ORE.defaultBlockState())
    val refused = runCatching {
      run(asker, "show_marks", buildJsonObject {
        putJsonArray("marks") {
          addJsonObject {
            put("x", ore.x)
            put("y", ore.y)
            put("z", ore.z)
          }
        }
      })
    }.exceptionOrNull()
    helper.assertTrue(refused is ToolError && "never highlighted" in refused.message.orEmpty(), "an ore never glows: $refused")
    asker.discard()
    helper.succeed()
  }

  @GameTest
  fun aBookComesWithItsTwoButtons(helper: GameTestHelper) {
    val asker = survivor(helper)
    val context = Players.context(asker)
    val output = run(context, "write_book", buildJsonObject {
      put("title", "Redstone")
      put("text", "Dust carries power fifteen blocks. ".repeat(40))
    })
    helper.assertTrue(output.result.jsonObject["pages"]!!.jsonPrimitive.int >= 2, "a long text fills pages")
    equal(helper, context.buttons.size, 2, "the read and take buttons")
    asker.discard()
    helper.succeed()
  }
}
