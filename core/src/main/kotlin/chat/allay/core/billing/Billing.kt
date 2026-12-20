package chat.allay.core.billing

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import chat.allay.core.Config
import chat.allay.core.backend.ApiError
import chat.allay.core.backend.ApiErrorException
import chat.allay.core.backend.ErrorParser

/**
 * The license endpoints. Blocking; call them off the server thread. [loader] and [side] go with a new license, so the
 * backend can make one from a player's own game Solo (backend 6.12).
 */
class Billing(private val client: OkHttpClient, private val config: Config, val license: License, private val loader: String? = null, private val side: String? = null) {
  private val json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
  }
  private val errorParser = ErrorParser()

  @Serializable private data class LinkRequest(val name: String? = null, val loader: String? = null, val side: String? = null, val max_players: Int? = null)
  @Serializable private data class PanelRequest(val user_id: String? = null, val role: String, val recover: Boolean? = null)
  @Serializable private data class StarsRequest(val plan: String? = null, val topup: Int? = null, val locale: String? = null)

  /**
   * The license's state. [country] is the asking operator's, from GeoIP: since backend 7.0 it picks the ways to pay, and
   * only the two letters ever leave the server.
   */
  fun status(country: String? = null): LicenseStatus {
    val code = country?.trim()?.uppercase()?.takeIf { COUNTRY.matches(it) }
    return json.decodeFromString(send(Request.Builder().url(url() + (code?.let { "?country=$it" } ?: "")).get().build()))
  }

  /**
   * A one-time link for `/allay panel` (backend 7.0): [full] for whoever may buy, else read-only. [userId] is the asking
   * player's UUID, null from the console. On a self-hosted backend it opens the Allay panel; [recover] asks for its
   * recovery link instead of the sign-in.
   */
  fun panelLink(userId: String?, full: Boolean, recover: Boolean = false): PanelLink {
    val body = json.encodeToString(PanelRequest(userId, if (full) "full" else "view", recover.takeIf { it }))
    return json.decodeFromString(send(Request.Builder().url("${config.server.url}/api/v2/panel/link").post(body.toRequestBody(JSON)).build()))
  }

  /** A Stars invoice link (backend 7.0) for [plan] or a top-up of [topup] Stars, in [locale]'s language. */
  fun stars(plan: String? = null, topup: Int? = null, locale: String? = null): StarsInvoice {
    val body = json.encodeToString(StarsRequest(plan, topup, locale))
    return json.decodeFromString(send(Request.Builder().url("${url()}/stars").post(body.toRequestBody(JSON)).build()))
  }

  /** The backend's version and whether it bills; open to anyone, so it says whether the backend answers at all. */
  fun health(): BackendHealth = json.decodeFromString(send(Request.Builder().url("${config.server.url}/api/health").get().build()))

  /**
   * A payment link. With a license, a fresh claim code for it; without one, a new license, saved before this returns
   * so a crash can't lose what someone may pay for. A `license.key` that holds no license is never overwritten.
   * The bot shows the server's name to whoever pays, so they know which server it is: `server.name`, else [serverName] (the MOTD).
   */
  fun link(serverName: String?, maxPlayers: Int? = null): LicenseClaim {
    if (license.broken) throw ApiErrorException(ApiError(LICENSE_FILE_BROKEN, "license.key holds no license"))
    val hadLicense = license.read() != null
    val name = config.server.name.ifEmpty { null } ?: serverName?.let { Billing.serverName(it) }?.ifEmpty { null }
    // Since backend 7.0 the player count helps it recognise a server that tried Allay before; older ones ignore it.
    val body = json.encodeToString(LinkRequest(name, loader, side, maxPlayers))
    val claim = json.decodeFromString<LicenseClaim>(send(Request.Builder().url(url()).post(body.toRequestBody(JSON)).build()))
    if (!hadLicense && claim.billing) claim.license?.takeIf(License::valid)?.let(license::write)
    return claim
  }

  private fun url() = "${config.server.url}/api/v2/license"

  private fun send(request: Request): String = client.newCall(request).execute().use { response ->
    if (!response.isSuccessful) throw ApiErrorException(errorParser.parseErrorFromResponse(response))
    response.body.string()
  }

  companion object {
    /** Not from the backend: `license.key` is there but holds no license. */
    const val LICENSE_FILE_BROKEN = "LICENSE_FILE_BROKEN"

    private val JSON = "application/json".toMediaType()
    private val COUNTRY = Regex("[A-Z]{2}")
    private val FORMAT = Regex("[§&][0-9a-fk-orx]", RegexOption.IGNORE_CASE)

    /** A MOTD as plain text for the bot: no color or format codes, one line, at most 64 characters. */
    fun serverName(motd: String): String = motd.replace(FORMAT, "").replace(Regex("\\s+"), " ").trim().take(64).trim()

    /** A MOTD as plain text for the admin panel: no color or format codes, its lines kept, at most 128 characters. */
    fun motd(motd: String): String =
      motd.replace(FORMAT, "").lines().map { it.replace(Regex("\\s+"), " ").trim() }.filter { it.isNotEmpty() }.joinToString("\n").take(128).trim()
  }
}
