package chat.allay.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The jar's “What's new”, packed from the real CHANGELOG.md and whats-new/ by the build. */
class WhatsNewTest {
  private fun release(version: String) = WhatsNew.releases.single { it.version == version }

  @Test
  fun `counts the points of each subsection`() {
    with(release("6.38.2")) { assertEquals(Triple(1, 5, 7), Triple(new, improved, fixed)) }
    with(release("6.38.1")) { assertEquals(Triple(0, 1, 4), Triple(new, improved, fixed)) }
    with(release("6.38.0")) { assertEquals(Triple(3, 0, 0), Triple(new, improved, fixed)) }
    with(release("6.37.0")) { assertEquals(Triple(8, 3, 1), Triple(new, improved, fixed)) }
  }

  @Test
  fun `an update of dependencies counts nothing and has no points`() {
    with(release("6.38.6")) {
      assertEquals(0, new + improved + fixed)
      assertTrue(points("en").isEmpty())
    }
  }

  @Test
  fun `starts at 6_37_0, newest first`() {
    val versions = WhatsNew.releases.map { it.version }
    assertEquals("6.37.0", versions.last())
    assertTrue("6.36.0" !in versions)
    val number = { v: String -> v.split('.').map { it.toInt() }.let { it[0] * 1_000_000 + it[1] * 1_000 + it[2] } }
    assertEquals(versions.sortedByDescending(number), versions)
  }

  @Test
  fun `points in the reader's language, else English`() {
    val chat = release("6.38.0")
    assertEquals(2, chat.points("ru").size)
    assertTrue(chat.points("ru").first().startsWith("Allay читает чат"))
    assertEquals(chat.points("en"), chat.points("ja"))
  }

  @Test
  fun `every language the plugin speaks has every version's points`() {
    for (release in WhatsNew.releases.filter { it.new + it.improved + it.fixed > 0 }) {
      for (language in listOf("en", "ru", "es", "pt", "de")) {
        assertTrue(release.points[language].orEmpty().size in 1..3, "${release.version} in $language")
      }
    }
  }
}
