package chat.allay.core.backend

import chat.allay.core.tasks.AgentStore
import chat.allay.core.tools.Death
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import okhttp3.OkHttpClient
import chat.allay.core.ChatHistory
import chat.allay.core.Config
import chat.allay.core.Line
import chat.allay.core.PlayerData
import chat.allay.core.PlayerState
import chat.allay.core.billing.Credentials
import chat.allay.core.billing.Identity
import chat.allay.core.privacy.Consents

/**
 * The backend's REST API for players and the server: memories and places, the conversation, export and erasure, state,
 * the agents' work state, deaths, the server's chat, registration, full privacy, and consent. [Service] holds the chat.
 */
class UserApi(
  private val config: Config,
  client: OkHttpClient,
  credentials: Credentials,
  /** A byok server's license as its identity on a hosted backend, fetched before the first request that needs it. */
  identity: Identity?,
  /** Names the server on the backend: its chat and its agents go under it. */
  private val serverId: String,
  /** The server software, versions, and address that registration tells the backend. */
  private val host: Host<*>,
) : Consents.Backend, PlayerData.Backend, AgentStore.Backend {
  private val calls = BackendCalls(config, client, credentials, identity)
  private val json = calls.json

  /**
   * A remembered fact; since backend 6.9 one may have a [place], as notes once did. Since 6.27 it has a [kind]
   * (fact, preference, goal, place), a [title] for the list, [tags], a [pinned] flag, and a place a [category].
   */
  @Serializable data class Memory(
    val id: String, val text: String, val place: Place? = null, val created_at: String? = null,
    val kind: String? = null, val title: String? = null, val tags: List<String> = emptyList(), val pinned: Boolean = false, val category: String? = null,
  ) {
    /** What the list shows: the title, or the text. */
    val label get() = title ?: text
  }
  @Serializable data class Place(val x: Int, val y: Int, val z: Int, val dimension: String, val world: String? = null, val radius: Int? = null)
  @Serializable private data class Memories(val memories: List<Memory> = emptyList())
  @Serializable private data class Deleted(val deleted: Int = 0)
  @Serializable private data class Remember(val text: String, val place: Place? = null, val title: String? = null, val tags: List<String>? = null)
  @Serializable private data class Remembered(val memory: Memory)

  /**
   * The memory window's edits (backend 6.27): what [changes] holds replaces what was, an empty title removes it.
   * Too many pinned answers `MEMORY_PINS_FULL`.
   */
  suspend fun change(userId: String, id: String, changes: JsonObject): Memory = withContext(IO) {
    json.decodeFromString<Remembered>(send("/api/v2/users/${path(userId)}/memories/${path(id)}", "PATCH", changes.toString())).memory
  }

  /** `/allay new`: the backend forgets the conversation but keeps the memories. */
  suspend fun resetSession(userId: String) = withContext(IO) { send("/api/v2/users/${path(userId)}/session", "DELETE") }

  suspend fun memories(userId: String): List<Memory> = withContext(IO) {
    json.decodeFromString<Memories>(send("/api/v2/users/${path(userId)}/memories", "GET")).memories
  }

  /**
   * `/allay memory add <text>` (the memory window) and the note button: saves a fact as the memories tool would, with a [place] (backend 6.9;
   * an older one drops it). A full memory answers `MEMORY_FULL`.
   */
  suspend fun remember(userId: String, text: String, place: Place? = null, title: String? = null, tags: List<String> = emptyList()): Memory = withContext(IO) {
    val body = json.encodeToString(Remember.serializer(), Remember(text, place, title, tags.ifEmpty { null }))
    json.decodeFromString<Remembered>(send("/api/v2/users/${path(userId)}/memories", "POST", body)).memory
  }

  @Serializable data class Erased(val erased: Boolean = false, val memories: Int = 0, val runs: Int = 0, val traces: Int = 0)

  @Serializable data class ExportLink(val url: String, val expires_at: String? = null)

  /** `/allay privacy export`: a link to everything the backend keeps about the player, good for 24 hours (backend 6.9). */
  suspend fun exportLink(userId: String): ExportLink = withContext(IO) {
    json.decodeFromString<ExportLink>(send("/api/v2/users/${path(userId)}/export", "POST", "{}"))
  }

  @Serializable private data class StateAnswer(val state: PlayerState? = null, val updated_at: String? = null)

  /** The player's time zone, settings, and goals, kept by the backend since 6.9. */
  override suspend fun state(userId: String): PlayerState? = withContext(IO) {
    json.decodeFromString<StateAnswer>(send("/api/v2/users/${path(userId)}/state", "GET")).state
  }

  override suspend fun saveState(userId: String, state: PlayerState) = withContext(IO) {
    send("/api/v2/users/${path(userId)}/state", "PUT", json.encodeToString(PlayerState.serializer(), state))
    Unit
  }

  @Serializable private data class AgentsAnswer(val agents: List<JsonObject> = emptyList())
  @Serializable private data class AgentsBody(val server_id: String, val agents: List<JsonObject>)

  /** A player's automation agents on this server (backend 6.31), to bring them back after a rejoin or a restart. */
  override suspend fun agents(userId: String, serverId: String): List<JsonObject> = withContext(IO) {
    json.decodeFromString<AgentsAnswer>(workState(userId) { route -> send("$route?server_id=${path(serverId)}", "GET") }).agents
  }

  override suspend fun saveAgents(userId: String, serverId: String, agents: List<JsonObject>) = withContext(IO) {
    workState(userId) { route -> send(route, "PUT", json.encodeToString(AgentsBody.serializer(), AgentsBody(serverId, agents))) }
    Unit
  }

  /** The player's work state on the backend: `/workstate` since 6.32, `/agents` on 6.31.0, which knew only that name. */
  private fun workState(userId: String, call: (String) -> String): String = try {
    call("/api/v2/users/${path(userId)}/workstate")
  } catch (error: ApiErrorException) {
    if (error.apiError.statusCode != 404) throw error
    call("/api/v2/users/${path(userId)}/agents")
  }

  /** One death, for the history the backend pages for the model (6.9). */
  override suspend fun death(userId: String, death: Death) = withContext(IO) {
    send("/api/v2/users/${path(userId)}/deaths", "POST", json.encodeToString(Death.serializer(), death))
    Unit
  }

  @Serializable private data class ChatHistoryBody(val server_id: String, val lines: List<ChatHistory.Line>)

  /** A batch of the server's chat for `chat_history` (backend 6.34). */
  suspend fun chatHistory(lines: List<ChatHistory.Line>) = withContext(IO) {
    send("/api/v2/chat-history", "POST", json.encodeToString(ChatHistoryBody.serializer(), ChatHistoryBody(serverId, lines)))
    Unit
  }

  @Serializable private data class ChatReset(val deleted: Int = 0)

  /** `/allay chathistory reset`: the backend forgets this server's whole chat (backend 6.34). */
  suspend fun resetChatHistory(): Int = withContext(IO) {
    json.decodeFromString<ChatReset>(send("/api/v2/chat-history?server_id=${path(serverId)}", "DELETE")).deleted
  }

  /** `/allay privacy erase`: the backend forgets the player on this server; their questions stay only as numbers. */
  suspend fun erase(userId: String): Erased = withContext(IO) { json.decodeFromString<Erased>(send("/api/v2/users/${path(userId)}", "DELETE")) }

  @Serializable private data class Register(
    val id: String,
    val name: String? = null,
    val motd: String? = null,
    val software: String,
    val version: String,
    val plugin_version: String,
    val address: String? = null,
    val port: Int? = null,
    val loader: String? = null,
    val side: String? = null,
    /** Since backend 7.0: how many players the server takes, which helps it recognise a server that tried Allay before. */
    val max_players: Int? = null,
  )

  /**
   * At start and on reload: the server's name, MOTD, and address for the backend's admin panel (since backend 6.7).
   * A name another server on the backend holds fails with `NAME_TAKEN`.
   */
  suspend fun register(motd: String?, maxPlayers: Int? = null) = withContext(IO) {
    val body = Register(serverId, config.server.name.ifEmpty { null }, motd, host.software, host.gameVersion, host.pluginVersion, config.server.address.ifEmpty { host.address }, host.port, host.loader, host.side, maxPlayers)
    send("/api/v2/server", "PUT", json.encodeToString(Register.serializer(), body))
    Unit
  }

  @Serializable private data class Privacy(val full: Boolean)
  @Serializable data class PrivacyAnswer(val full: Boolean = false, val forgotten: Boolean = false)

  /** `/allay privacy full`: the admin panel forgets the player's name at once, or names them again from the next question (since backend 6.5). */
  suspend fun privacy(userId: String, full: Boolean): PrivacyAnswer = withContext(IO) {
    json.decodeFromString<PrivacyAnswer>(send("/api/v2/users/${path(userId)}/privacy", "PUT", json.encodeToString(Privacy.serializer(), Privacy(full))))
  }

  @Serializable data class Consent(val version: Int, val hash: String? = null, val revision: String? = null, val accepted_at: String? = null, val age_confirmed: Boolean? = null)
  @Serializable private data class ConsentAnswer(val consent: Consent? = null, val revision: String? = null)
  @Serializable private data class GiveConsent(val version: Int, val hash: String? = null, val age_confirmed: Boolean? = null)
  @Serializable private data class Withdrawn(val withdrawn: Boolean = false)

  /** The notice the player agreed to (since backend 6.1), and the policy revision with its hash (6.9). */
  override suspend fun consent(userId: String): Consents.Answer = withContext(IO) {
    val answer = json.decodeFromString<ConsentAnswer>(send("/api/v2/users/${path(userId)}/consent", "GET"))
    Consents.Answer(answer.consent?.let { Consents.Given(it.version, it.hash, it.accepted_at, it.age_confirmed) }, answer.revision)
  }

  override suspend fun giveConsent(userId: String, version: Int, hash: String?, ageConfirmed: Boolean?) = withContext(IO) {
    send("/api/v2/users/${path(userId)}/consent", "PUT", json.encodeToString(GiveConsent.serializer(), GiveConsent(version, hash, ageConfirmed)))
    Unit
  }

  override suspend fun withdrawConsent(userId: String): Boolean = withContext(IO) {
    json.decodeFromString<Withdrawn>(send("/api/v2/users/${path(userId)}/consent", "DELETE")).withdrawn
  }

  /** Forgets one memory, or all of them when [id] is null; returns how many went. */
  suspend fun forget(userId: String, id: String?): Int = withContext(IO) {
    val suffix = id?.let { "/${path(it)}" } ?: ""
    json.decodeFromString<Deleted>(send("/api/v2/users/${path(userId)}/memories$suffix", "DELETE")).deleted
  }

  private fun path(segment: String) = BackendCalls.path(segment)

  private fun send(path: String, method: String, body: String? = null): String = calls.send(path, method, body)
}
