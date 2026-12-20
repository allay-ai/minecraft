plugins {
  kotlin("jvm")
  kotlin("plugin.serialization")
}

// Everything that doesn't touch a game platform: no Bukkit here, so another platform is only an adapter.
dependencies {
  // The expansion API ships inside every jar as it is, never relocated: other plugins and mods compile against it.
  api(project(":expansion"))
  api("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
  api("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
  api("com.squareup.okhttp3:okhttp:5.5.1")
  implementation("com.maxmind.db:maxmind-db:4.2.0")
  implementation("org.yaml:snakeyaml:2.7")
  // Plan, optional on Bukkit and Fabric: only PlanExtension names it, and only once Plan is loaded.
  compileOnly("com.djrapitops:plan-api:5.9-R1.5")

  testImplementation("com.djrapitops:plan-api:5.9-R1.5")
  // Plan brings it at run time; its tables need it.
  testRuntimeOnly("org.apache.commons:commons-lang3:3.20.0")

  testImplementation(kotlin("test"))
  testImplementation(platform("org.junit:junit-bom:6.1.3"))
  testImplementation("org.junit.jupiter:junit-jupiter")
  testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

kotlin {
  jvmToolchain(25)
}

tasks.test {
  useJUnitPlatform()
}

// “What's new”, the message operators get after an update, reads whats-new.json in the jar: for each version since 6.37.0
// the counts of CHANGELOG.md's “### New”, “### Improved”, and “### Fixed” and the points of whats-new/<language>.md.
// The task holds both files to the rule in CLAUDE.md (“Building and releasing”) and fails the build on any slip.
abstract class WhatsNew : DefaultTask() {
  @get:InputFile
  @get:PathSensitive(PathSensitivity.RELATIVE)
  abstract val changelog: RegularFileProperty

  @get:InputDirectory
  @get:PathSensitive(PathSensitivity.RELATIVE)
  abstract val summaries: DirectoryProperty

  /** The plugin's languages, as the files in lang name them. */
  @get:Input
  abstract val languages: SetProperty<String>

  /** The version a build makes: X.Y.Z for a release, empty or dev-<sha> otherwise. */
  @get:Input
  abstract val release: Property<String>

  @get:OutputDirectory
  abstract val output: DirectoryProperty

  private val kinds = listOf("New", "Improved", "Fixed", "Updated")
  private val first = listOf(6, 37, 0)
  private val number = Regex("""\d+\.\d+\.\d+""")
  private val markdown = Regex("""\*\*|__|`|\]\(|^#""")

  private fun parts(version: String) = version.split('.').map { it.toInt() }

  private fun older(version: String) =
    parts(version).zip(first).firstOrNull { (a, b) -> a != b }?.let { (a, b) -> a < b } ?: false

  /** Each “## X.Y.Z” section of a Markdown file, with its lines. */
  private fun sections(text: String): List<Pair<String, List<String>>> {
    val heads = Regex("""^## (.+?)\s*$""", RegexOption.MULTILINE).findAll(text).toList()
    return heads.mapIndexed { i, head ->
      val end = heads.getOrNull(i + 1)?.range?.first ?: text.length
      head.groupValues[1] to text.substring(head.range.last + 1, end).lines()
    }
  }

  @TaskAction
  fun pack() {
    val problems = mutableListOf<String>()
    val counts = linkedMapOf<String, Map<String, Int>>()
    val log = changelog.get().asFile
    for ((version, lines) in sections(log.readText())) {
      if (!number.matches(version)) { problems += "CHANGELOG.md: “## $version” is no version"; continue }
      if (older(version)) continue
      val points = linkedMapOf<String, MutableList<String>>()
      var kind: String? = null
      for (line in lines.filter { it.isNotBlank() }) {
        when {
          line.startsWith("### ") -> {
            val name = line.removePrefix("### ").trim()
            when {
              name !in kinds -> problems += "CHANGELOG.md $version: “### $name” is none of $kinds"
              name in points -> problems += "CHANGELOG.md $version: “### $name” twice"
              points.keys.any { kinds.indexOf(it) > kinds.indexOf(name) } ->
                problems += "CHANGELOG.md $version: “### $name” out of order, they go $kinds"
            }
            kind = name
            points.getOrPut(name) { mutableListOf() }
          }
          line.startsWith("- ") && kind != null -> points.getValue(kind).add(line)
          kind == null -> problems += "CHANGELOG.md $version: ${line.take(60)} stands before any “### New”, “### Improved”, “### Fixed”, or “### Updated”"
          else -> problems += "CHANGELOG.md $version: ${line.take(60)} is no “- ” point"
        }
      }
      if (points.isEmpty()) problems += "CHANGELOG.md $version: no “### New”, “### Improved”, “### Fixed”, or “### Updated”"
      points.filterValues { it.isEmpty() }.keys.forEach { problems += "CHANGELOG.md $version: “### $it” is empty, leave it out" }
      counts[version] = kinds.take(3).associateWith { points[it]?.size ?: 0 }
    }
    val release = release.get()
    // Only a release has a section of its own: CI's dev-<sha> builds don't.
    if (Regex("""\d+\.\d+\.\d+""").matches(release) && sections(log.readText()).none { it.first == release })
      problems += "CHANGELOG.md has no “## $release” section for this release"

    val shown = counts.filterValues { it.values.sum() > 0 }.keys
    val texts = linkedMapOf<String, Map<String, List<String>>>()
    val files = summaries.get().asFile.listFiles { f -> f.name.endsWith(".md") }.orEmpty().sortedBy { it.name }
    for (file in files) {
      val language = file.name.removeSuffix(".md")
      if (language !in languages.get()) problems += "whats-new/${file.name}: no lang/$language.yml for it"
      val bySection = linkedMapOf<String, List<String>>()
      for ((version, lines) in sections(file.readText())) {
        val points = lines.filter { it.isNotBlank() }
        points.filterNot { it.startsWith("- ") }.forEach { problems += "whats-new/${file.name} $version: ${it.take(60)} is no “- ” point" }
        val texts = points.filter { it.startsWith("- ") }.map { it.removePrefix("- ").trim() }
        if (texts.size !in 1..3) problems += "whats-new/${file.name} $version: ${texts.size} points, one to three go there"
        texts.filter { markdown.containsMatchIn(it) }.forEach { problems += "whats-new/${file.name} $version: no Markdown in the game: ${it.take(60)}" }
        if (version !in shown) problems += "whats-new/${file.name} $version: CHANGELOG.md has no New, Improved, or Fixed for it"
        if (version in bySection) problems += "whats-new/${file.name}: “## $version” twice"
        bySection[version] = texts
      }
      texts[language] = bySection
    }
    shown.filter { texts["en"]?.containsKey(it) != true }
      .forEach { problems += "whats-new/en.md has no “## $it” section, and CHANGELOG.md has New, Improved, or Fixed for it" }
    if (problems.isNotEmpty()) throw GradleException("What's new breaks the rule in CLAUDE.md:\n" + problems.joinToString("\n") { "  $it" })

    val releases = counts.map { (version, count) ->
      mapOf(
        "version" to version,
        "new" to count.getValue("New"),
        "improved" to count.getValue("Improved"),
        "fixed" to count.getValue("Fixed"),
        "points" to texts.mapNotNull { (language, bySection) -> bySection[version]?.let { language to it } }.toMap(),
      )
    }
    val target = output.get().file("chat/allay/core/whats-new.json").asFile
    target.parentFile.mkdirs()
    target.writeText(groovy.json.JsonOutput.toJson(mapOf("releases" to releases)))
  }
}

val whatsNew = tasks.register<WhatsNew>("whatsNew") {
  changelog = rootProject.layout.projectDirectory.file("CHANGELOG.md")
  summaries = rootProject.layout.projectDirectory.dir("whats-new")
  languages = layout.projectDirectory.dir("src/main/resources/lang").asFile.listFiles().orEmpty()
    .filter { it.name.endsWith(".yml") }.map { it.name.removeSuffix(".yml") }.toSet()
  release = (findProperty("releaseVersion") as String?).orEmpty().trim()
  output = layout.buildDirectory.dir("generated/whats-new")
}

sourceSets.main { resources.srcDir(whatsNew) }
