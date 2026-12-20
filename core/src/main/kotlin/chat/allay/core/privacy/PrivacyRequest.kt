package chat.allay.core.privacy

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import chat.allay.core.Audience
import chat.allay.core.ErrorHandler
import chat.allay.core.Lang
import chat.allay.core.Legacy
import chat.allay.core.Locales
import chat.allay.core.Platform
import chat.allay.core.backend.ApiErrorException
import chat.allay.core.backend.ErrorCodes

/**
 * One request of `/allay privacy` or the consent prompt: runs [block] off the server thread; it returns the line to show
 * [sender], colored on the way. [after] runs next, on the server thread.
 */
internal fun privacyRequest(platform: Platform, locales: Locales, scope: CoroutineScope, sender: Audience, after: () -> Unit, block: suspend (Lang) -> String) {
  val lang = locales.of(sender)
  scope.launch {
    val line = try {
      block(lang)
    } catch (error: ApiErrorException) {
      // The player sees that the license is full; operators read why in the log.
      if (error.apiError.code == ErrorCodes.PLAYER_LIMIT) platform.log.warning("A player couldn't agree to Allay's notice: this license already has as many players as allay.chat allows a license. Players who withdraw free a place")
      // A backend before 6.0 has no such route.
      if (error.apiError.statusCode in setOf(404, 405)) lang.text("privacy.unsupported") else ErrorHandler.message(lang, error.apiError)
    } catch (error: Exception) {
      platform.log.warning("Privacy request failed: ${error.javaClass.simpleName}")
      ErrorHandler.message(lang, error)
    }
    platform.scheduler.main {
      sender.send(Legacy.color(line))
      after()
    }
  }
}
