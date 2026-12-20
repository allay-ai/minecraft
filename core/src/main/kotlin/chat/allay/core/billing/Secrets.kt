package chat.allay.core.billing

import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions

/** Keys and licenses as people may see them: a few characters at each end, never the whole thing. */
object Secrets {
  /** `sk-or-v1-…a1b2` becomes `sk-or…a1b2`: at most the first 5 and the last 4 characters, fewer for short values. */
  fun mask(value: String?): String {
    val text = value?.trim().orEmpty()
    return when {
      text.isEmpty() -> ""
      text.length >= 16 -> text.take(5) + "…" + text.takeLast(4)
      text.length >= 8 -> text.take(2) + "…"
      else -> "…"
    }
  }

  /** [text] with every one of [secrets] masked, so an error message can't carry a key into chat or the log. */
  fun scrub(text: String, secrets: Collection<String?>): String = secrets.asSequence()
    .filterNotNull().map(String::trim).filter { it.length >= 6 }.sortedByDescending { it.length }
    .fold(text) { result, secret -> result.replace(secret, mask(secret)) }
}

/** Makes [file] readable and writable by its owner alone: `license.key` and the spool of unsent player data. */
internal fun ownerOnly(file: File) {
  try {
    Files.setPosixFilePermissions(file.toPath(), PosixFilePermissions.fromString("rw-------"))
  } catch (_: UnsupportedOperationException) {
    // Windows: no POSIX bits, so take away what java.io can.
    file.setReadable(false, false)
    file.setReadable(true, true)
    file.setWritable(false, false)
    file.setWritable(true, true)
  }
}
