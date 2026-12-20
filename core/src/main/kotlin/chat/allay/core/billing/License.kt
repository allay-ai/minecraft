package chat.allay.core.billing

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * The server's license, `<id>.<secret>`, in `license.key` next to `config.yml`. It stays out of `config.yml` so a
 * config shared for help never carries it. Only the owner may read the file where the system knows permissions.
 */
class License(folder: File) {
  val file = File(folder, FILE)

  @Volatile private var cached: Pair<Long, String?>? = null

  /**
   * The license, or null when there's no file, it doesn't hold one, or Allay can't read it. Reread only when the file
   * changes; a failed read isn't kept, so a file that becomes readable (its owner or mode fixed) counts at once.
   */
  fun read(): String? {
    if (!file.isFile) return null
    val modified = file.lastModified()
    cached?.takeIf { it.first == modified }?.let { return it.second }
    val line = try {
      file.readLines().firstOrNull()?.trim()
    } catch (_: IOException) {
      return null
    }
    val value = line?.takeIf(::valid)
    cached = modified to value
    return value
  }

  /** A file is there, but Allay may not read it: the server runs as another user than the file's owner. */
  val unreadable get() = file.isFile && !file.canRead()

  /** A file is there but gives no license, unreadable or edited: a new license must not overwrite it. */
  val broken get() = file.isFile && read() == null

  /** The public half, which the backend's status also names. */
  val id get() = read()?.substringBefore('.')

  @Synchronized fun write(license: String) {
    require(valid(license)) { "not a license" }
    val folder = file.absoluteFile.parentFile
    folder.mkdirs()
    val temp = File(folder, "$FILE.tmp")
    temp.delete()
    temp.createNewFile()
    ownerOnly(temp)
    temp.writeText(license.trim() + "\n")
    Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    cached = null
  }

  companion object {
    const val FILE = "license.key"
    private val LICENSE = Regex("[^\\s.]+\\.\\S+")

    fun valid(value: String) = LICENSE.matches(value.trim())
  }
}
