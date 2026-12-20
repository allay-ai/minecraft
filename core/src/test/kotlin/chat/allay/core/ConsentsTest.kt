package chat.allay.core

import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.util.UUID
import java.util.logging.Logger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import chat.allay.core.backend.ApiError
import chat.allay.core.backend.ApiErrorException
import chat.allay.core.privacy.Consented
import chat.allay.core.privacy.Consents

class ConsentsTest {
  private val player = UUID.fromString("00000000-0000-0000-0000-000000000001")
  private var notice = listOf("Allay is an AI helper.", "The backend keeps your data in the EU.", "Allay keeps your conversation for 30 days.")

  /** The backend's store, or a backend that answers [status] to everything; [revision] is null for one before 6.9. */
  private class FakeBackend(var status: Int? = null, var revision: String? = "2026-10-23") : Consents.Backend {
    val given = mutableMapOf<String, Consents.Given>()

    private fun fail() = status?.let { throw ApiErrorException(ApiError("NOT_FOUND", "Not found", it)) }

    override suspend fun consent(userId: String): Consents.Answer {
      fail()
      return Consents.Answer(given[userId], revision)
    }

    override suspend fun giveConsent(userId: String, version: Int, hash: String?, ageConfirmed: Boolean?) {
      fail()
      given[userId] = Consents.Given(version, hash, "2026-10-20T10:00:00Z", ageConfirmed)
    }

    override suspend fun withdrawConsent(userId: String): Boolean {
      fail()
      return given.remove(userId) != null
    }
  }

  private fun consents(backend: Consents.Backend, now: () -> Long = { 0L }) = Consents(backend, { notice }, now = now)

  @Test fun `a player is asked until they agree, and then not for an hour`() = runBlocking {
    var now = 0L
    val backend = FakeBackend()
    val consents = consents(backend) { now }
    assertFalse(consents.known(player))
    assertEquals(Consents.State.MISSING, consents.check(player))
    consents.give(player, ageConfirmed = true)
    assertEquals(Consents.VERSION, backend.given.getValue(player.toString()).version)
    assertEquals(consents.hash("2026-10-23"), backend.given.getValue(player.toString()).hash)
    assertTrue(consents.known(player))
    now += Consents.RECHECK_MS
    // An hour on, the backend says again: the admin panel may have erased the player since.
    assertFalse(consents.known(player))
    backend.given.clear()
    assertEquals(Consents.State.MISSING, consents.check(player))
  }

  @Test fun `the hash covers the notice and the revision, joined by new lines`() {
    val consents = consents(FakeBackend())
    assertEquals(Consents.digest(notice + "r1"), consents.hash("r1"))
    assertEquals(64, consents.hash("r1").length)
    assertTrue(consents.hash("r1") != consents.hash("r2"))
  }

  @Test fun `a changed notice or policy asks again and says since when`() = runBlocking {
    val backend = FakeBackend()
    val consents = consents(backend)
    consents.check(player)
    consents.give(player, ageConfirmed = true)
    assertEquals(Consents.State.GIVEN, consents.check(player))
    // The backend's policy moved on.
    backend.revision = "2026-12-01"
    assertEquals(Consents.State.CHANGED, consents.check(player))
    assertFalse(consents.known(player))
    assertEquals("2026-10-20T10:00:00Z", consents.previous(player))
    consents.give(player, ageConfirmed = true)
    assertNull(consents.previous(player))
    assertEquals(Consents.State.GIVEN, consents.check(player))
    // The English notice changed with a new release.
    notice = notice + "Traces stay 30 days."
    assertEquals(Consents.State.CHANGED, consents.check(player))
  }

  @Test fun `an agreement without a hash or of an older version counts as changed`() = runBlocking {
    val backend = FakeBackend().apply { given[player.toString()] = Consents.Given(Consents.VERSION, null, "2026-10-01T00:00:00Z") }
    assertEquals(Consents.State.CHANGED, consents(backend).check(player))
    backend.given[player.toString()] = Consents.Given(Consents.VERSION - 1, consents(backend).hash("2026-10-23"))
    assertEquals(Consents.State.CHANGED, consents(backend).check(player))
  }

  @Test fun `a backend before 6_9 decides by the version alone`() = runBlocking {
    val backend = FakeBackend(revision = null)
    val consents = consents(backend)
    assertEquals(Consents.State.MISSING, consents.check(player))
    consents.give(player, ageConfirmed = true)
    assertNull(backend.given.getValue(player.toString()).hash)
    assertEquals(Consents.State.GIVEN, consents.check(player))
  }

  @Test fun `the agreement carries the age, and one without it asks again`() = runBlocking {
    val backend = FakeBackend()
    val consents = consents(backend)
    assertEquals(Consents.State.MISSING, consents.check(player))
    assertFalse(consents.ageKnown(player))
    consents.give(player)
    // Agreed, but no age: the question comes back.
    assertEquals(Consents.State.AGE, consents.check(player))
    assertFalse(consents.known(player))
    consents.give(player, ageConfirmed = true)
    assertEquals(true, backend.given.getValue(player.toString()).ageConfirmed)
    assertEquals(Consents.State.GIVEN, consents.check(player))
    assertTrue(consents.ageKnown(player))
    // A changed notice asks again, but not the age.
    backend.revision = "2027-01-01"
    assertEquals(Consents.State.CHANGED, consents.check(player))
    assertTrue(consents.ageKnown(player))
    consents.declined(player)
    assertFalse(consents.ageKnown(player))
  }

  @Test fun `a player from a country without an age of consent agrees without their age`() = runBlocking {
    val backend = FakeBackend()
    val consents = Consents(backend, { notice }, asksAge = { false }, now = { 0L })
    assertEquals(Consents.State.MISSING, consents.check(player))
    consents.give(player)
    assertNull(backend.given.getValue(player.toString()).ageConfirmed)
    assertEquals(Consents.State.GIVEN, consents.check(player))
    assertTrue(consents.known(player))
  }

  @Test fun `a backend before 6_9 never asks the age again`() = runBlocking {
    val backend = FakeBackend(revision = null)
    val consents = consents(backend)
    consents.check(player)
    consents.give(player, ageConfirmed = true)
    assertEquals(Consents.State.GIVEN, consents.check(player))
  }

  @Test fun `the sealed list holds who agreed here, and loses them the ways they leave`() = runBlocking {
    val file = Files.createTempDirectory("allay-consented").resolve(Consented.FILE).toFile()
    val log = Logger.getAnonymousLogger()
    fun list() = Consented(SealedFile(file, { "lic.secret-value" }, "allay consented v1", log), log)
    val backend = FakeBackend()
    val consents = Consents(backend, { notice }, local = list())
    assertFalse(consents.listed(player))
    consents.check(player)
    consents.give(player, ageConfirmed = true)
    // Sealed on disk, and read back by a fresh start.
    assertFalse(file.readText(Charsets.ISO_8859_1).contains(player.toString()))
    assertTrue(list().has(player))
    consents.declined(player)
    assertFalse(list().has(player))
    // The backend knows the agreement: the list learns it back.
    assertEquals(Consents.State.GIVEN, consents.check(player))
    assertTrue(consents.listed(player))
    // Erased in the admin panel: the backend has nothing, so the list drops the player.
    backend.given.clear()
    assertEquals(Consents.State.MISSING, consents.check(player))
    assertFalse(list().has(player))
    consents.check(player)
    consents.give(player, ageConfirmed = true)
    assertTrue(consents.withdraw(player))
    assertFalse(consents.listed(player))
    consents.give(player, ageConfirmed = true)
    consents.forget(player)
    assertFalse(list().has(player))
  }

  @Test fun `withdrawing and erasing ask again`() = runBlocking {
    val backend = FakeBackend()
    val consents = consents(backend)
    consents.check(player)
    consents.give(player, ageConfirmed = true)
    assertTrue(consents.withdraw(player))
    assertFalse(consents.known(player))
    assertFalse(consents.withdraw(player))
    consents.give(player, ageConfirmed = true)
    consents.forget(player)
    assertFalse(consents.known(player))
  }

  @Test fun `a backend before 6_1 asks nobody, until it's updated, and other errors go through`() = runBlocking {
    var now = 0L
    val backend = FakeBackend(status = 404)
    val old = consents(backend) { now }
    assertEquals(Consents.State.UNSUPPORTED, old.check(player))
    assertTrue(old.known(player))
    // The backend moved to 6.1 meanwhile: within the hour the player is asked.
    backend.status = null
    now += Consents.RECHECK_MS
    assertFalse(old.known(player))
    assertEquals(Consents.State.MISSING, old.check(player))
    val down = consents(FakeBackend(status = 503))
    assertFailsWith<ApiErrorException> { down.check(player) }
    assertFalse(down.known(player))
  }
}
