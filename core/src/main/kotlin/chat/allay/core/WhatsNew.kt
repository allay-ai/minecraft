package chat.allay.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * “What's new”, as core's `whatsNew` build task packed it from CHANGELOG.md and whats-new/: every version since 6.37.0,
 * newest first, with the counts of its New, Improved, and Fixed points and its short points in each language.
 */
object WhatsNew {
  @Serializable
  data class Release(
    val version: String,
    val new: Int,
    val improved: Int,
    val fixed: Int,
    val points: Map<String, List<String>> = emptyMap(),
  ) {
    /** The points in [language], in English when nobody translated them. */
    fun points(language: String): List<String> = points[language] ?: points["en"].orEmpty()
  }

  @Serializable
  private class Book(val releases: List<Release>)

  private val json = Json { ignoreUnknownKeys = true }

  /** What this jar knows; empty only when the build left the file out. */
  val releases: List<Release> by lazy {
    WhatsNew::class.java.getResourceAsStream("/chat/allay/core/whats-new.json")
      ?.bufferedReader(Charsets.UTF_8)?.use { read(it.readText()) }
      .orEmpty()
  }

  fun read(text: String): List<Release> = json.decodeFromString<Book>(text).releases

  /** [version]'s numbers, like `[6, 39, 0]`; null for a dev build or anything else that isn't X.Y.Z. */
  fun number(version: String): List<Int>? =
    VERSION.matchEntire(version.trim())?.groupValues?.drop(1)?.map { it.toInt() }

  /** Orders two X.Y.Z versions as semver does; null when either isn't one. */
  fun compare(a: String, b: String): Int? {
    val x = number(a) ?: return null
    val y = number(b) ?: return null
    return x.zip(y).firstOrNull { (p, q) -> p != q }?.let { (p, q) -> p.compareTo(q) } ?: 0
  }

  /** What one or more versions brought together: the counts summed, the points the newest versions' first. */
  data class Summary(val from: String, val to: String, val releases: List<Release>) {
    val new get() = releases.sumOf { it.new }
    val improved get() = releases.sumOf { it.improved }
    val fixed get() = releases.sumOf { it.fixed }

    /** Whether it spans more than the one version [to]. */
    val many get() = releases.size > 1

    /** Up to [max] points for a reader of [language], newest versions first. */
    fun points(language: String, max: Int = 3): List<String> = releases.flatMap { it.points(language) }.take(max)

    /** The release on GitHub for one version, CHANGELOG.md for several. */
    val link get() = if (many) CHANGELOG else "https://github.com/allay-ai/minecraft/releases/tag/v$to"
  }

  /**
   * What [current] brings to someone who last saw [seen]: every version newer than [seen] and not newer than [current].
   * Null when nothing there counts: the same version, a rollback, a dev build, or only updated dependencies.
   */
  fun since(seen: String, current: String, releases: List<Release> = this.releases): Summary? {
    if ((compare(current, seen) ?: return null) <= 0) return null
    val span = releases.filter { (compare(it.version, seen) ?: 0) > 0 && (compare(it.version, current) ?: 1) <= 0 }
      .sortedWith { a, b -> compare(b.version, a.version) ?: 0 }
    return Summary(seen, current, span).takeIf { span.isNotEmpty() && it.new + it.improved + it.fixed > 0 }
  }

  /** The version just before [current] this jar knows, so a first update shows only what [current] brought. */
  fun before(current: String, releases: List<Release> = this.releases): String? =
    releases.map { it.version }.filter { (compare(it, current) ?: 0) < 0 }.maxWithOrNull { a, b -> compare(a, b) ?: 0 }

  const val CHANGELOG = "https://github.com/allay-ai/minecraft/blob/master/CHANGELOG.md"
  private val VERSION = Regex("""(\d+)\.(\d+)\.(\d+)""")
}
