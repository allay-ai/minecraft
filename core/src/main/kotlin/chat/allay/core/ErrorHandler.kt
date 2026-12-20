package chat.allay.core

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import chat.allay.core.backend.ApiError
import chat.allay.core.backend.ApiErrorException
import chat.allay.core.backend.ErrorCodes
import chat.allay.core.backend.ErrorResponse
import chat.allay.core.backend.Unreachable
import chat.allay.core.billing.BillingDates
import chat.allay.core.billing.instant

/**
 * What a player reads when a question fails, in their language: `errors.api.<code>`, then `errors.http.<status>`,
 * then the general ones. [zone] is the reader's, for the day a spent quota refills.
 */
object ErrorHandler {
  fun message(lang: Lang, error: Any?, zone: ZoneId = ZoneOffset.UTC): String = when (error) {
    is ApiErrorException -> api(lang, error.apiError, zone)
    is ApiError -> api(lang, error, zone)
    is ErrorResponse -> lang.has("errors.api.${error.code}").let { if (it) lang.text("errors.api.${error.code}") else lang.text("errors.other", "message" to error.error) }
    is Unreachable -> lang.text("errors.unreachable")
    is Exception -> when {
      isTimeout(error) -> lang.text("errors.timeout")
      isNetwork(error) -> lang.text("errors.network")
      else -> lang.text("errors.default")
    }
    else -> lang.text("errors.default")
  }

  private fun api(lang: Lang, error: ApiError, zone: ZoneId): String = when {
    // A trial that's over refills with a subscription only; players hear no date.
    error.code == ErrorCodes.QUOTA_EXCEEDED && error.trial -> lang.text("errors.trial_ended")
    // Many servers trying Allay at once: players hear of demand and when to look again, never of limits.
    error.code == ErrorCodes.TRIAL_BUSY -> hoursUntil(error.retryAt)
      ?.let { lang.text("errors.api.TRIAL_BUSY", "hours" to it) } ?: lang.text("errors.trial_busy")
    // Without resets_at only a new payment helps; without retry_after the plain 429 text says enough.
    error.code == ErrorCodes.QUOTA_EXCEEDED -> BillingDates.format(lang, error.resetsAt, zone)
      ?.let { lang.text("errors.api.QUOTA_EXCEEDED", "date" to it) } ?: lang.text("errors.quota_spent")
    error.code == ErrorCodes.RATE_LIMITED -> error.retryAfter?.takeIf { it > 0 }
      ?.let { lang.text("errors.api.RATE_LIMITED", "seconds" to it) } ?: lang.text("errors.http.429")
    lang.has("errors.api.${error.code}") -> lang.text("errors.api.${error.code}")
    error.statusCode != null && lang.has("errors.http.${error.statusCode}") -> lang.text("errors.http.${error.statusCode}")
    else -> lang.text("errors.other", "message" to error.message)
  }

  /** Whole hours until [iso], at least one; null without a time or with one that's passed. */
  internal fun hoursUntil(iso: String?, now: Instant = Instant.now()): Long? {
    val at = iso?.let(::instant) ?: return null
    val seconds = Duration.between(now, at).seconds
    return if (seconds <= 0) null else ((seconds + 3599) / 3600).coerceAtLeast(1)
  }

  private fun isTimeout(error: Exception): Boolean {
    val message = error.message ?: return false
    return message.contains("timeout", ignoreCase = true) || message.contains("SocketTimeoutException", ignoreCase = true)
  }

  private fun isNetwork(error: Exception): Boolean {
    val message = error.message ?: return false
    return message.contains("ConnectException", ignoreCase = true) || message.contains("UnknownHostException", ignoreCase = true) || message.contains("NetworkException", ignoreCase = true)
  }
}
