package chat.allay.core.backend

import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.net.URLEncoder
import chat.allay.core.Config
import chat.allay.core.billing.Credentials
import chat.allay.core.billing.Identity

/**
 * What [Service] and [UserApi] share for a call to the backend: the HTTP client, a byok server's identity fetched
 * before each request that needs it, the JSON, and errors with the key and the license masked out.
 */
internal class BackendCalls(
  private val config: Config,
  val client: OkHttpClient,
  private val credentials: Credentials,
  /** A byok server's license as its identity on a hosted backend, fetched before the first request that needs it. */
  private val identity: Identity?,
) {
  // encodeDefaults sends platform: without it the backend files v1 requests under "unknown".
  val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    explicitNulls = false
  }
  val jsonType = "application/json".toMediaType()
  private val errorParser = ErrorParser()

  /** Gets a byok server its license on a hosted backend, once, before a request that needs it. */
  fun ensure() {
    identity?.ensure()
  }

  /** The backend's error in [response]. */
  fun error(response: Response): ApiError = errorParser.parseErrorFromResponse(response)

  /** The error with the key and the license masked out of its message, should the backend ever echo them. */
  fun failure(error: ApiError) = ApiErrorException(error.copy(message = credentials.scrub(error.message)))

  /** One request to [path] on the backend; its body as text, or the backend's error thrown. */
  fun send(path: String, method: String, body: String? = null): String {
    ensure()
    val request = Request.Builder().url("${config.server.url}$path").method(method, body?.toRequestBody(jsonType)).build()
    client.newCall(request).execute().use { response ->
      if (!response.isSuccessful) throw failure(error(response))
      return response.body.string()
    }
  }

  companion object {
    /** One segment of a path, encoded: a space as %20, never +. */
    fun path(segment: String): String = URLEncoder.encode(segment, Charsets.UTF_8).replace("+", "%20")
  }
}
