package chat.allay.core.privacy

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.OffsetDateTime
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import chat.allay.core.Audience
import chat.allay.core.Config
import chat.allay.core.ErrorHandler
import chat.allay.core.Lang
import chat.allay.core.Legacy
import chat.allay.core.Line
import chat.allay.core.Locales
import chat.allay.core.Platform
import chat.allay.core.PlayerAudience
import chat.allay.core.PlayerData
import chat.allay.core.Run
import chat.allay.core.Window
import chat.allay.core.backend.ApiErrorException
import chat.allay.core.backend.Backends
import chat.allay.core.send

/**
 * Before a player's first question, the notice asks them to agree in the game's own window (a dialog), with buttons; the
 * backend keeps the answer (since 6.1) and the hash of the notice (6.9), so a player is asked again when the notice or
 * the policy changes. Where the law sets an age of consent, the player says their age first. `/allay privacy` with its
 * data rights is [PrivacyCommands].
 */
class ConsentPrompt(
  private val platform: Platform,
  private val configuration: Config,
  private val locales: Locales,
  private val consents: Consents,
  /** What the plugin holds about a player while they play; it goes to the backend once they agree. */
  private val data: PlayerData,
  /** Who said they're too young to agree, sealed. */
  private val ages: Ages,
  private val scope: CoroutineScope,
) {
  /** The question a player asked before agreeing; it goes on once they agree. [state] is why they were stopped. */
  private class Pending(val at: Long, val question: (() -> Unit)?, var state: Consents.State = Consents.State.MISSING)

  private val pending = ConcurrentHashMap<UUID, Pending>()

  /** Players who just said they're old enough to agree here, and when; it counts for the agreement that follows. */
  private val adults = ConcurrentHashMap<UUID, Long>()

  /**
   * Before a question from a player Allay hasn't seen agree: the backend says whether they did, and if not, the notice
   * asks them. [question] runs on the server thread once they agree, or at once when they already have.
   */
  fun ask(player: PlayerAudience, question: (() -> Unit)?) {
    val lang = locales.of(player)
    // Too young less than a year ago: no question to the backend, and none to the player.
    if (ages.blocked(player.uuid)) return lang.send(player, "consent.age_blocked")
    pending[player.uuid] = Pending(System.currentTimeMillis(), question)
    scope.launch {
      val state = try {
        consents.check(player.uuid)
      } catch (error: Exception) {
        pending.remove(player.uuid)
        platform.log.warning("Couldn't read a player's consent: ${(error as? ApiErrorException)?.apiError?.code ?: error.javaClass.simpleName}")
        onMain { player.send(Legacy.color(ErrorHandler.message(lang, error))) }
        return@launch
      }
      if (state == Consents.State.UNSUPPORTED) platform.log.warning("The backend can't keep players' consent (it's older than 6.1), so Allay asks nobody; update the backend")
      onMain {
        when (state) {
          Consents.State.MISSING, Consents.State.CHANGED, Consents.State.AGE -> {
            pending[player.uuid]?.state = state
            // The age first, unless the backend's agreement already has it, then the notice.
            if (needsAge(player.uuid)) ageQuestion(player) else next(player, state)
            reminder(player)
          }
          else -> pending.remove(player.uuid)?.question?.invoke() ?: lang.send(player, "consent.already")
        }
      }
    }
  }

  /**
   * What Allay does with a player's data, under which law, in a window with the buttons to agree or not. A player who
   * agreed to an older notice first reads that it changed, and when they agreed.
   */
  private fun notice(player: PlayerAudience, changed: Boolean) {
    val lang = locales.of(player)
    val paragraphs = buildList {
      if (changed) {
        val since = consents.previous(player.uuid)?.let { runCatching { OffsetDateTime.parse(it).toLocalDate().toString() }.getOrNull() }
        add(lang.text(if (since != null) "consent.changed" else "consent.changed_undated", "date" to since))
        add(lang.text("consent.changed_summary"))
      }
      add(lang.text("consent.notice"))
      // Whoever runs the server answers for Allay on it, named by the server's name in config.yml when it has one.
      val server = configuration.server.name.takeIf { it.isNotEmpty() }?.let { lang.text("consent.server_named", "name" to it) } ?: lang.text("consent.server_this")
      add(lang.text(Backends.consentKey(configuration.server.url, configuration.server.token), "server" to server))
      add(lang.text("consent.keeps"))
    }
    val buttons = listOfNotNull(
      button(lang, "consent.agree", "consent.agree_hover", command = "/allay privacy agree"),
      button(lang, "consent.decline", "consent.decline_hover", command = "/allay privacy decline"),
      configuration.privacy.policyUrl.takeIf { it.isNotEmpty() }
        ?.let { button(lang, "consent.policy", "consent.policy_hover", url = it, values = arrayOf("url" to it), width = 2 * BUTTON_WIDTH + 4) },
    )
    show(player, lang.text("consent.title"), paragraphs, buttons, columns = 2)
  }

  /** After the age question, or without one: the notice, or for a player who only owed their age, the agreement itself. */
  private fun next(player: PlayerAudience, state: Consents.State) {
    if (state == Consents.State.AGE) agree(player) else notice(player, changed = state == Consents.State.CHANGED)
  }

  /**
   * “How old are you?” in a window with five neutral bands, and above them why Allay asks: the law lets only players
   * above an age, which depends on the country, agree to their data being used.
   */
  private fun ageQuestion(player: PlayerAudience) {
    val lang = locales.of(player)
    val bands = AgeGate.Band.entries.map { band ->
      val key = "consent.age_" + band.wire.replace('-', '_')
      button(lang, key, "consent.age_hover", command = "/allay privacy age ${band.wire}", width = AGE_WIDTH)
    }
    show(player, lang.text("consent.age_question"), listOf(lang.text("consent.age_why")), bands, columns = 1)
  }

  /** The answer closes the window or opens the next one; Escape closes it, and the question waits for [PENDING_MS]. */
  private fun show(player: PlayerAudience, title: String, paragraphs: List<String>, buttons: List<Window.Button>, columns: Int) =
    player.show(Window(title, paragraphs, buttons, columns, Window.BODY, links = true))

  /** One line in chat under the window, to open it again after Escape. */
  private fun reminder(player: PlayerAudience) {
    val lang = locales.of(player)
    val button = Line.Button(Legacy.color(lang.text("consent.reopen_button")), Legacy.color(lang.text("consent.reopen_hover")), Line.Click.Run("/allay privacy review"))
    player.send(Line(Line.Text(Legacy.color(lang.text("consent.reopen"))), Line.SPACE, button))
  }

  /** `/allay privacy review`, from the line under the window: the window again, where the player left it. */
  fun review(sender: Audience) {
    val player = sender as? PlayerAudience ?: return locales.of(sender).send(sender, "messages.players_only")
    if (ages.blocked(player.uuid)) return locales.of(sender).send(sender, "consent.age_blocked")
    val waiting = pending[player.uuid]?.takeIf { System.currentTimeMillis() - it.at < PENDING_MS }
      ?: return ask(player, null)
    if (needsAge(player.uuid)) ageQuestion(player) else next(player, waiting.state)
  }

  /**
   * `/allay privacy age <band>`, from the age question's buttons. Old enough for the player's country goes on to the
   * notice; too young keeps nothing but a sealed note that they said so, so the question waits a year.
   */
  fun age(sender: Audience, answer: String) {
    val player = sender as? PlayerAudience ?: return locales.of(sender).send(sender, "messages.players_only")
    val band = AgeGate.Band.parse(answer) ?: return locales.of(sender).send(sender, "privacy.usage")
    if (AgeGate.allows(band, locales.country(player.uuid))) {
      player.closeWindow()
      adults[player.uuid] = System.currentTimeMillis()
      next(player, pending[player.uuid]?.state ?: Consents.State.MISSING)
      return
    }
    player.closeWindow()
    adults.remove(player.uuid)
    pending.remove(player.uuid)
    consents.declined(player.uuid)
    ages.block(player.uuid)
    locales.of(sender).send(sender, "consent.age_under")
  }

  /**
   * Whether the player still has to say their age: only where the law sets an age of consent, and not just now or on
   * their agreement with the backend.
   */
  private fun needsAge(player: UUID) = AgeGate.asks(locales.country(player)) && !adult(player) && !consents.ageKnown(player)

  private fun adult(player: UUID) = adults[player]?.let { System.currentTimeMillis() - it < PENDING_MS } == true

  private fun button(lang: Lang, text: String, hover: String, command: String? = null, url: String? = null, values: Array<Pair<String, Any>> = emptyArray(), width: Int = BUTTON_WIDTH) =
    Window.Button(Legacy.color(lang.text(text)), Legacy.color(lang.text(hover, *values)), width, command, url)

  /**
   * `/allay privacy agree`: the backend records it, and the question that brought up the notice goes on. A player who
   * hasn't said their age gets the age question first.
   */
  fun agree(sender: Audience) {
    val player = sender as? PlayerAudience ?: return locales.of(sender).send(sender, "messages.players_only")
    if (ages.blocked(player.uuid)) return locales.of(sender).send(sender, "consent.age_blocked")
    if (needsAge(player.uuid)) return ageQuestion(player)
    player.closeWindow()
    var question: (() -> Unit)? = null
    request(sender, after = { question?.invoke() }) { lang ->
      consents.give(player.uuid, ageConfirmed = adults.remove(player.uuid) != null || consents.ageKnown(player.uuid))
      // What the player set before agreeing goes to the backend now, and what it kept comes back.
      data.consented(player.uuid)
      question = pending.remove(player.uuid)?.takeIf { System.currentTimeMillis() - it.at < PENDING_MS }?.question
      lang.text(if (question != null) "consent.given" else "consent.given_idle")
    }
  }

  /** `/allay privacy decline`: nothing goes to the backend, and the question is dropped. */
  fun decline(sender: Audience) {
    val player = sender as? PlayerAudience ?: return locales.of(sender).send(sender, "messages.players_only")
    player.closeWindow()
    pending.remove(player.uuid)
    adults.remove(player.uuid)
    consents.declined(player.uuid)
    locales.of(sender).send(sender, "consent.declined")
  }

  /** Drops the question waiting for [player] to agree: `/allay privacy withdraw` ends what it waited for. */
  fun drop(player: UUID) {
    pending.remove(player)
  }

  private fun request(sender: Audience, after: () -> Unit = {}, block: suspend (Lang) -> String) = privacyRequest(platform, locales, scope, sender, after, block)

  private fun onMain(block: () -> Unit) = platform.scheduler.main(block)

  private companion object {
    /** A question older than this doesn't go on when its asker agrees: they've moved on. */
    const val PENDING_MS = 10 * 60_000L
    /** Widths in the window, in pixels: the notice's buttons and the age bands. */
    const val BUTTON_WIDTH = 150
    const val AGE_WIDTH = 200
  }
}
