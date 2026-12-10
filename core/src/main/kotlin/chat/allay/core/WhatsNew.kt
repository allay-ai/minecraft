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
}
