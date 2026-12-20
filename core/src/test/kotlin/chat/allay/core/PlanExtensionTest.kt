package chat.allay.core

import chat.allay.core.tools.Death
import chat.allay.core.tools.Goal
import chat.allay.core.tools.Reminders
import com.djrapitops.plan.extension.NotReadyException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.util.UUID
import java.util.logging.Logger
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import chat.allay.core.billing.License

/** What Plan shows of Allay on Bukkit and Fabric alike. */
class PlanExtensionTest {
  private val log = Logger.getAnonymousLogger()
  private val folder = createTempDirectory("allay-plan").toFile()
  private val player = UUID.fromString("00000000-0000-0000-0000-000000000001")
  private val stranger = UUID.fromString("00000000-0000-0000-0000-000000000002")
  private val usage = UsageBook(folder, log)

  private val data = PlayerData(object : PlayerData.Backend {
    override suspend fun state(userId: String): PlayerState? = null
    override suspend fun saveState(userId: String, state: PlayerState) {}
    override suspend fun death(userId: String, death: Death) {}
  }, CoroutineScope(Dispatchers.Unconfined + SupervisorJob()), null, log, { false }, { false }, { true }, 60_000)

  private fun extension(goals: List<Goal> = emptyList(), yaml: String = "server:\n  url: x") = run {
    val platform = BarePlatform(folder, log, "test", null)
    val locales = Locales(platform)
    val config = Config(YamlConfig(YamlConfig.parse(yaml)), "test")
    PlanExtension.Extension(PlanExtension.Sources(PlayerSettings(data), { if (it == player) goals else emptyList() }, Reminders(platform, locales, { error("no effects") }) { 5 },
      locales, License(folder), { config }, { null }, usage))
  }

  @Test fun `a player's questions, tokens, spend, and answer times`() {
    usage.ran(player, "ask", 1_200, 300, 0.0123, 4_200)
    usage.ran(player, "askx", 800, 100, 0.0101, 9_900)
    usage.ran(stranger, "ask", 0, 0, 0.0, null)
    val plan = extension()
    assertEquals(2, plan.questions(player))
    assertEquals("/ask 1 · /askall 0 · /askx 1", plan.questionsByCommand(player))
    assertEquals(2_000, plan.inputTokens(player))
    assertEquals(400, plan.outputTokens(player))
    assertEquals(0.02, plan.spent(player))
    assertEquals(7_050, plan.averageAnswer(player))
    assertEquals(6_500, plan.medianAnswer(player))
    assertEquals(3, plan.allQuestions())
    assertEquals("/ask 2 · /askall 0 · /askx 1", plan.allQuestionsByCommand())
  }

  @Test fun `a player who never asked has zeros and no answer times yet`() {
    val plan = extension()
    assertEquals(0, plan.questions(stranger))
    assertEquals(0.0, plan.spent(stranger))
    assertFailsWith<NotReadyException> { plan.questionsByCommand(stranger) }
    assertFailsWith<NotReadyException> { plan.medianAnswer(stranger) }
    assertFailsWith<NotReadyException> { plan.allAverageAnswer() }
  }

  @Test fun `goals come from the platform's live books`() {
    val goal = Goal("g1", "reach", "Home", target = 120, progress = 20, x = 0, z = 0, createdAt = 0)
    val plan = extension(listOf(goal))
    assertEquals(1, plan.goals(player))
    assertEquals(0, plan.goals(stranger))
    assertEquals(listOf("Home", "100 blocks left", "17%"), plan.goalTable(player).rows.single().take(3))
  }

  @Test fun `who pays, and no subscription lines with a key of the server's own`() {
    val plan = extension(yaml = "provider:\n  mode: byok\n  byok:\n    api_key: \"sk-or-v1-0123456789abcdef0123456789a1b2\"")
    assertEquals("The server's own key", plan.payer())
    assertEquals(false, plan.hasSubscription())
    assertFailsWith<NotReadyException> { plan.subscriptionActive() }
  }
}
