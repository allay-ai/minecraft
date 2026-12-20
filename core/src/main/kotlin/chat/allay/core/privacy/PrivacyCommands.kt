package chat.allay.core.privacy

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID
import chat.allay.core.Audience
import chat.allay.core.ErrorHandler
import chat.allay.core.Lang
import chat.allay.core.Legacy
import chat.allay.core.Line
import chat.allay.core.Locales
import chat.allay.core.Permissions
import chat.allay.core.Platform
import chat.allay.core.PlayerAudience
import chat.allay.core.PlayerData
import chat.allay.core.PlayerSettings
import chat.allay.core.Window
import chat.allay.core.backend.ApiErrorException
import chat.allay.core.backend.UserApi
import chat.allay.core.send

/**
 * `/allay privacy`: what Allay keeps about a player and for how long, and their data on request (since backend 6.0).
 * A player exports or erases their own; admins do it for anyone who asked them. An export is a link to the backend,
 * good for a day (6.9), shown only to whoever asked for it, never in the log. The notice a player agrees to before
 * their first question is [ConsentPrompt].
 */
class PrivacyCommands(
  private val platform: Platform,
  private val locales: Locales,
  private val api: UserApi,
  private val consents: Consents,
  /** The notice before a first question, whose waiting question a withdrawal drops. */
  private val prompt: ConsentPrompt,
  private val settings: PlayerSettings,
  /** What the plugin holds about a player while they play; the backend keeps the rest. */
  private val data: PlayerData,
  /** Forgets what the platform's own pieces hold about a player in memory: their last death, their goals' boss bars. */
  private val forgetHere: (UUID) -> Unit,
  private val scope: CoroutineScope,
  /** Stops the player's automation agents, which ask the backend on their own. */
  private val stopAgents: (PlayerAudience) -> Unit,
) {
  /**
   * `/allay privacy withdraw`: Allay stops answering, the player's agents stop, and what the agreement covered goes: the
   * backend erases memories, places, deaths, settings, and the conversation (6.9), and nothing of theirs stays here.
   */
  fun withdraw(sender: Audience) {
    val player = sender as? PlayerAudience ?: return locales.of(sender).send(sender, "messages.players_only")
    player.closeWindow()
    prompt.drop(player.uuid)
    forget(player.uuid)
    request(sender, after = { stopAgents(player) }) { lang ->
      lang.text(if (consents.withdraw(player.uuid)) "consent.withdrawn" else "consent.not_given")
    }
  }

  /**
   * `/allay privacy full [on|off]`: the backend's admin panel knows the player by pseudonym only, without their name,
   * UUID, or face. The switch lives here and goes with every question; the backend hears it at once only from a player
   * who agreed to the notice, since nothing about anyone else reaches it.
   */
  fun full(sender: Audience, word: String?) {
    val lang = locales.of(sender)
    val player = sender as? PlayerAudience ?: return lang.send(sender, "messages.players_only")
    val now = settings.of(player.uuid).full_privacy
    val on = when (word?.lowercase()) {
      null -> return lang.send(player, if (now) "privacy.full_is_on" else "privacy.full_is_off")
      "on" -> true
      "off" -> false
      "toggle" -> !now
      else -> return lang.send(player, "privacy.usage")
    }
    setFull(player, on)
  }

  /** Flips the switch and tells the backend; the settings window calls it too. */
  fun setFull(player: PlayerAudience, on: Boolean) {
    settings.update(player.uuid) { it.copy(full_privacy = on) }
    request(player) { lang ->
      if (consents.known(player.uuid) || consents.check(player.uuid) == Consents.State.GIVEN) {
        try {
          api.privacy(player.uuid.toString(), on)
        } catch (error: ApiErrorException) {
          // A backend before 6.5 has no switch: it shows the name either way, and the player should know.
          if (error.apiError.statusCode in setOf(404, 405)) return@request lang.text("privacy.full_unsupported") else throw error
        }
      }
      lang.text(if (on) "privacy.full_on" else "privacy.full_off")
    }
  }

  /** The switch in the privacy window: flips it and shows the window again, without a line in chat. */
  fun toggleFull(player: PlayerAudience) {
    val on = !settings.of(player.uuid).full_privacy
    settings.update(player.uuid) { it.copy(full_privacy = on) }
    scope.launch {
      try {
        if (consents.known(player.uuid) || consents.check(player.uuid) == Consents.State.GIVEN) api.privacy(player.uuid.toString(), on)
      } catch (error: Exception) {
        platform.log.warning("Couldn't send full privacy to the backend: ${error.javaClass.simpleName}")
      }
      onMain { info(player) }
    }
  }

  /**
   * `/allay privacy`: a player's data in a window: what Allay keeps, full privacy as a switch, and buttons to download,
   * withdraw, or erase it all. The console reads it in lines.
   */
  fun info(sender: Audience) {
    val player = sender as? PlayerAudience ?: return infoLines(sender)
    val lang = locales.of(player)
    val full = settings.of(player.uuid).full_privacy
    val paragraphs = buildList {
      addAll(lang.text("privacy.info").split('\n'))
      add(lang.text(if (full) "privacy.window.full_is_on" else "privacy.window.full_is_off"))
      if (player.can(Permissions.ADMIN)) add(lang.text("privacy.admin"))
    }
    val buttons = listOf(
      Window.button(lang, if (full) "privacy.window.full_off" else "privacy.window.full_on", "privacy.window.full_hover", "/allay privacy full toggle"),
      Window.button(lang, "privacy.window.export", "privacy.window.export_hover", "/allay privacy export"),
      Window.button(lang, "privacy.window.withdraw", "privacy.window.withdraw_hover", "/allay privacy withdraw"),
      Window.button(lang, "privacy.window.erase", "privacy.erase_hover", "/allay privacy erase"),
    )
    player.show(Window(lang.text("privacy.window.title"), paragraphs, buttons, 1, Window.BODY, exit = Window.button(lang, "windows.back", "windows.back_hover", "/allay")))
  }

  /** `/allay privacy withdraw` from a player: it erases what the agreement covered, so the window asks once more. */
  fun confirmWithdraw(sender: Audience) {
    val player = sender as? PlayerAudience ?: return withdraw(sender)
    val lang = locales.of(player)
    player.show(Window(
      lang.text("privacy.window.withdraw_title"), listOf(lang.text("privacy.window.withdraw_about")),
      listOf(Window.button(lang, "privacy.window.withdraw_yes", "privacy.window.withdraw_hover", "/allay privacy withdraw $CONFIRM")),
      1, Window.BODY, exit = Window.button(lang, "windows.back", "windows.back_hover", "/allay privacy"),
    ))
  }

  private fun infoLines(sender: Audience) {
    val lang = locales.of(sender)
    lang.send(sender, "privacy.info")
    (sender as? PlayerAudience)?.let { lang.send(it, if (settings.of(it.uuid).full_privacy) "privacy.full_is_on" else "privacy.full_is_off") }
    lang.send(sender, "privacy.commands")
    if (sender.can(Permissions.ADMIN)) lang.send(sender, "privacy.admin")
  }

  /** `/allay privacy erase`: asks once more in a window, since nothing brings the data back. */
  fun confirmSelf(sender: Audience) {
    val lang = locales.of(sender)
    val player = sender as? PlayerAudience ?: return lang.send(sender, "privacy.admin")
    player.show(Window(
      lang.text("privacy.window.erase_title"), listOf(lang.text("privacy.erase_confirm")),
      listOf(Window.button(lang, "privacy.window.erase_yes", "privacy.erase_hover", "/allay privacy erase $CONFIRM")),
      1, Window.BODY, exit = Window.button(lang, "windows.back", "windows.back_hover", "/allay privacy"),
    ))
  }

  fun eraseSelf(sender: Audience) {
    val player = sender as? PlayerAudience ?: return locales.of(sender).send(sender, "messages.players_only")
    player.closeWindow()
    // The agents first: a wake still out would keep something about the player after the erasure.
    stopAgents(player)
    forget(player.uuid)
    request(sender) { lang ->
      val erased = api.erase(player.uuid.toString())
      consents.forget(player.uuid)
      // Without the name: the log shouldn't keep who asked to be forgotten.
      platform.log.info("A player erased what Allay kept about them")
      lang.text("privacy.erased_self", "memories" to erased.memories)
    }
  }

  /** `/allay privacy export`: a link to everything kept about the player, for them alone, in chat, where it can be copied. */
  fun exportSelf(sender: Audience) {
    val player = sender as? PlayerAudience ?: return locales.of(sender).send(sender, "privacy.admin")
    player.closeWindow()
    link(sender, player.uuid, null)
  }

  /** `/allay privacy export <player|uuid>`: the same link for an admin to hand to a player who asked. */
  fun export(sender: Audience, who: String) {
    val target = playerOf(who) ?: return locales.of(sender).send(sender, "privacy.unknown_player", "player" to who)
    link(sender, target.first, target.second ?: who)
    platform.log.info("${sender.name} asked for a link to what Allay keeps about a player")
  }

  /**
   * Asks the backend for the link and shows it, clickable, to [sender] alone: whoever holds it can download the data
   * for 24 hours. The console gets it as text, since the console asked.
   */
  private fun link(sender: Audience, uuid: UUID, name: String?) {
    val lang = locales.of(sender)
    scope.launch {
      val line: () -> Unit = try {
        val link = api.exportLink(uuid.toString())
        val until = link.expires_at?.let { runCatching { OffsetDateTime.parse(it).atZoneSameInstant(ZoneId.systemDefault()).format(UNTIL) }.getOrNull() } ?: "24 h"
        val intro = if (name == null) lang.text("privacy.export_ready", "until" to until) else lang.text("privacy.export_ready_for", "player" to name, "until" to until)
        ({
          if (sender is PlayerAudience) {
            val button = Line.Button(Legacy.color(lang.text("privacy.export_button")), Legacy.color(lang.text("privacy.export_hover")), Line.Click.Open(link.url))
            sender.send(Line(Line.Text(Legacy.color(intro)), Line.SPACE, button))
          } else sender.send(Legacy.color(intro) + " " + link.url)
        })
      } catch (error: ApiErrorException) {
        // A backend before 6.9 has no links.
        val text = if (error.apiError.statusCode in setOf(404, 405)) lang.text("privacy.export_unsupported") else ErrorHandler.message(lang, error.apiError)
        ({ sender.send(Legacy.color(text)) })
      } catch (error: Exception) {
        platform.log.warning("Privacy request failed: ${error.javaClass.simpleName}")
        val text = ErrorHandler.message(lang, error)
        ({ sender.send(Legacy.color(text)) })
      }
      onMain(line)
    }
  }

  /** `/allay privacy erase <player|uuid>`: for a player who asked an admin to be forgotten. */
  fun erase(sender: Audience, who: String) {
    val target = playerOf(who) ?: return locales.of(sender).send(sender, "privacy.unknown_player", "player" to who)
    // A player offline has no agents: they end on quit.
    platform.player(target.first)?.let(stopAgents)
    forget(target.first)
    request(sender) { lang ->
      val erased = api.erase(target.first.toString())
      consents.forget(target.first)
      platform.log.info("${sender.name} erased what Allay kept about a player")
      lang.text("privacy.erased", "player" to (target.second ?: who), "memories" to erased.memories, "runs" to erased.runs)
    }
  }

  /**
   * What the plugin holds in memory goes on the server thread, where boss bars live, before the backend's copy, so
   * nothing waits here to be sent again. Settings, time zone, goals, and the last death start over.
   */
  private fun forget(uuid: UUID) {
    forgetHere(uuid)
    data.forget(uuid)
  }

  /** A UUID as typed, or a player this server has seen by that name; never one it hasn't, to keep typos from erasing a stranger. */
  private fun playerOf(who: String): Pair<UUID, String?>? = platform.known(who)

  private fun request(sender: Audience, after: () -> Unit = {}, block: suspend (Lang) -> String) = privacyRequest(platform, locales, scope, sender, after, block)

  private fun onMain(block: () -> Unit) = platform.scheduler.main(block)

  companion object {
    /** The word the confirmation button adds, so a typed `/allay privacy erase` never erases at once. */
    const val CONFIRM = "confirm"
    private val UNTIL = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
  }
}
