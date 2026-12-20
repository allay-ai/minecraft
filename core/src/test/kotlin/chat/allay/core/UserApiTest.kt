package chat.allay.core

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import java.util.logging.Logger
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import chat.allay.core.backend.ApiErrorException
import chat.allay.core.backend.Host
import chat.allay.core.backend.HttpClient
import chat.allay.core.backend.UserApi
import chat.allay.core.billing.Credentials
import chat.allay.core.billing.License
import chat.allay.core.privacy.Consents

/** The backend's REST API for players and the server, against a real local HTTP server. */
class UserApiTest {
  private val servers = mutableListOf<HttpServer>()
  private val token = "t".repeat(32)

  @AfterTest fun stop() = servers.forEach { it.stop(0) }

  /** What reached the fake backend: method, the raw path with its query, and the body. */
  private data class Seen(val method: String, val path: String, val body: String)

  private fun serve(answer: (Seen) -> Pair<Int, String>): Pair<UserApi, MutableList<Seen>> {
    val seen = CopyOnWriteArrayList<Seen>()
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.createContext("/") { exchange: HttpExchange ->
      val request = Seen(exchange.requestMethod, exchange.requestURI.rawPath + (exchange.requestURI.rawQuery?.let { "?$it" } ?: ""), exchange.requestBody.readBytes().decodeToString())
      seen += request
      val (status, body) = answer(request)
      val bytes = body.toByteArray()
      exchange.responseHeaders.add("Content-Type", "application/json")
      exchange.sendResponseHeaders(status, if (bytes.isEmpty()) -1 else bytes.size.toLong())
      if (bytes.isNotEmpty()) exchange.responseBody.use { it.write(bytes) }
      exchange.close()
    }
    server.start()
    servers += server
    val config = Config(YamlConfig(YamlConfig.parse("server:\n  url: \"http://127.0.0.1:${server.address.port}\"\n  token: \"$token\"\n  name: \"Lake\"")), "test")
    val log = Logger.getAnonymousLogger()
    val host = object : Host<Unit> {
      override val log = log
      override val pluginVersion = "6.40.0"
      override val software = "Paper"
      override val gameVersion = "26.3"
      override val loader = "spigot"
      override fun context(run: Run) = Unit
      override fun <T> onMain(seconds: Long, block: () -> T): T = block()
    }
    val credentials = Credentials(config, License(createTempDirectory("allay").toFile()))
    return UserApi(config, HttpClient(log, config, credentials).client, credentials, null, "server one", host) to seen
  }

  @Test fun `memories read and save under the player's id, encoded as one path segment`() = runBlocking {
    val (api, seen) = serve { request ->
      when (request.method) {
        "GET" -> 200 to """{"memories":[{"id":"a","text":"base","title":"Base","place":{"x":1,"y":2,"z":3,"dimension":"overworld"}}]}"""
        else -> 200 to """{"memory":{"id":"b","text":"farm"}}"""
      }
    }
    val memories = api.memories("a b+c")
    assertEquals("Base", memories.single().label)
    assertEquals(UserApi.Place(1, 2, 3, "overworld"), memories.single().place)
    assertEquals("b", api.remember("a b+c", "farm", UserApi.Place(4, 5, 6, "nether")).id)
    assertEquals(listOf("/api/v2/users/a%20b%2Bc/memories", "/api/v2/users/a%20b%2Bc/memories"), seen.map { it.path })
    assertEquals("""{"text":"farm","place":{"x":4,"y":5,"z":6,"dimension":"nether"}}""", seen[1].body)
  }

  @Test fun `the agents' work state falls back to the older route of the first backend that kept it`() = runBlocking {
    val (api, seen) = serve { request -> if ("/workstate" in request.path) 404 to "" else 200 to """{"agents":[{"id":1}]}""" }
    assertEquals(listOf(buildJsonObject { put("id", JsonPrimitive(1)) }), api.agents("p", "server one"))
    assertEquals(listOf("/api/v2/users/p/workstate?server_id=server%20one", "/api/v2/users/p/agents?server_id=server%20one"), seen.map { it.path })
  }

  @Test fun `consent reads, gives, and withdraws on one route`() = runBlocking {
    val (api, seen) = serve { request ->
      when (request.method) {
        "GET" -> 200 to """{"consent":{"version":3,"hash":"h","accepted_at":"2026-12-01T00:00:00Z","age_confirmed":true},"revision":"r"}"""
        "DELETE" -> 200 to """{"withdrawn":true}"""
        else -> 200 to "{}"
      }
    }
    assertEquals(Consents.Answer(Consents.Given(3, "h", "2026-12-01T00:00:00Z", true), "r"), api.consent("p"))
    api.giveConsent("p", 3, null, true)
    assertTrue(api.withdrawConsent("p"))
    assertEquals(listOf("GET", "PUT", "DELETE"), seen.map { it.method })
    assertEquals("""{"version":3,"age_confirmed":true}""", seen[1].body)
  }

  @Test fun `registration names the server and what it runs on`() = runBlocking {
    val (api, seen) = serve { 200 to "{}" }
    api.register("A lake", 20)
    assertEquals("/api/v2/server", seen.single().path)
    assertEquals("""{"id":"server one","name":"Lake","motd":"A lake","software":"Paper","version":"26.3","plugin_version":"6.40.0","loader":"spigot","side":"server","max_players":20}""", seen.single().body)
  }

  @Test fun `an error that echoes the token reaches nobody with it`() {
    val (api, _) = serve { 400 to """{"error":{"code":"BAD_REQUEST","message":"bad token $token"}}""" }
    val error = assertFailsWith<ApiErrorException> { runBlocking { api.erase("p") } }
    assertEquals("BAD_REQUEST", error.apiError.code)
    assertFalse(token in error.apiError.message)
  }
}
