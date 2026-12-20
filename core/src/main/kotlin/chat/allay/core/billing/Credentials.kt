package chat.allay.core.billing

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import chat.allay.core.Config
import chat.allay.core.backend.Protocol

/**
 * Who asks and who pays, on every request to the backend. `Authorization` names the server (since backend 6.0): a
 * self-hosted backend's token from `server.token`, else the license, which a byok server also gets as its identity.
 * In byok the server's key goes in `X-Provider-Key` and the rest in the body's `provider` block. None is ever logged.
 */
class Credentials(private val config: Config, val license: License) {
  private val provider get() = config.provider

  val byok get() = provider.byok

  /** The token of a self-hosted backend, when `server.token` is set. */
  val token get() = config.server.token.takeIf { it.isNotEmpty() }

  fun headers(): Map<String, String> = buildMap {
    (token ?: license.read())?.let { put("Authorization", "Bearer $it") }
    if (byok) provider.apiKey.takeIf { it.isNotEmpty() }?.let { put("X-Provider-Key", it) }
  }

  /**
   * The body's `provider` block. [model] is the one the asker's tier picks: in byok mode it replaces the configured
   * model; in hosted mode it goes alone, and only a backend with billing off (self-hosted) honors it.
   */
  fun block(model: String? = null): Protocol.Provider? = when {
    byok -> Protocol.Provider(provider.baseUrl, model ?: provider.model, provider.searchModel)
    model != null -> Protocol.Provider("", model, "")
    else -> null
  }

  /** [text] without the key, the license, or the token in it. */
  fun scrub(text: String): String {
    val license = license.read()
    return Secrets.scrub(text, listOf(provider.apiKey, provider.legacyKey, license, license?.substringAfter('.'), token))
  }

  /**
   * Adds [headers] to requests for the backend, and to no other host. A network interceptor, so it runs again for every
   * redirect: a backend that redirects elsewhere never takes the key or the token along.
   */
  fun interceptor() = Interceptor { chain ->
    val request = chain.request()
    val backend = config.server.url.toHttpUrlOrNull()
    if (backend == null || request.url.host != backend.host || request.url.port != backend.port) return@Interceptor chain.proceed(request)
    val builder = request.newBuilder()
    headers().forEach { (name, value) -> if (request.header(name) == null) builder.header(name, value) }
    chain.proceed(builder.build())
  }
}
