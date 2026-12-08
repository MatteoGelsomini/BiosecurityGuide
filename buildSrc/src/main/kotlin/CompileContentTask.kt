import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File
import java.net.URI

/**
 * Compiles `content/` (Markdown topics with JSON front matter, glossary files and the
 * category list) into the single `files/content.json` bundle shipped inside the app.
 *
 * The task validates the content and fails the build on errors, so a broken page never
 * reaches a release. See `content/CONTENT_GUIDE.md` for the authoring rules.
 */
abstract class CompileContentTask : DefaultTask() {

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val contentDir: DirectoryProperty

    @get:Input
    abstract val appVersion: Property<String>

    @get:Input
    abstract val releaseCommit: Property<String>

    @get:Input
    abstract val snapshotDate: Property<String>

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val codeLicence: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val contentLicence: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val thirdPartyNotices: RegularFileProperty

    /** When true, links and `related` ids that point to missing topics fail the build. */
    @get:Input
    abstract val strictLinks: Property<Boolean>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    private val idPattern = Regex("^[a-z0-9]+(-[a-z0-9]+)*$")
    private val topicLink = Regex("\\]\\(topic:([^)#\\s]+)(#[^)\\s]*)?\\)")

    @Suppress("UNCHECKED_CAST")
    @TaskAction
    fun compile() {
        val root = contentDir.get().asFile
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        val slurper = JsonSlurper()

        val categories = slurper.parse(File(root, "categories.json")) as List<Map<String, Any?>>
        val manifest = slurper.parse(File(root, "source-manifest.json")) as Map<String, Any?>
        val publicSources = (manifest["sources"] as List<Map<String, Any?>>).map { it["file"] as String }.toSet()
        val categoryIds = categories.map { it["id"] as String }.toSet()
        if (categoryIds.size != categories.size) errors += "categories.json: duplicate category id"

        val topics = mutableListOf<MutableMap<String, Any?>>()
        val seen = mutableMapOf<String, String>()
        val topicsDir = File(root, "topics")
        topicsDir.walkTopDown().filter { it.isFile && it.extension == "md" }.sortedBy { it.path }.forEach { file ->
            val rel = file.relativeTo(root).path
            val text = file.readText().replace("\r\n", "\n")
            if (!text.startsWith("---\n")) {
                errors += "$rel: missing front matter"; return@forEach
            }
            val end = text.indexOf("\n---\n", 4)
            if (end < 0) {
                errors += "$rel: front matter is not closed with ---"; return@forEach
            }
            val meta = try {
                slurper.parseText(text.substring(4, end)) as Map<String, Any?>
            } catch (e: Exception) {
                errors += "$rel: front matter is not valid JSON (${e.message?.lineSequence()?.firstOrNull()})"; return@forEach
            }
            val body = text.substring(end + 5).trim()
            val id = meta["id"] as? String ?: ""
            fun str(key: String) = (meta[key] as? String)?.trim().orEmpty()
            if (!idPattern.matches(id)) errors += "$rel: id '$id' must be lowercase kebab-case"
            if (id != file.nameWithoutExtension) errors += "$rel: id '$id' must equal the file name"
            seen.put(id, rel)?.let { errors += "$rel: duplicate id '$id' (also in $it)" }
            if (str("title").isEmpty()) errors += "$rel: title is required"
            val category = str("category")
            if (category !in categoryIds) errors += "$rel: unknown category '$category'"
            if (file.parentFile.name != category) errors += "$rel: file must live in topics/$category/"
            if (str("group").isEmpty()) errors += "$rel: group is required"
            if (meta["order"] !is Number) errors += "$rel: order must be a number"
            val summary = str("summary")
            if (summary.isEmpty()) errors += "$rel: summary is required"
            if (summary.length > 200) errors += "$rel: summary is ${summary.length} characters (max 200)"
            val sources = meta["sources"] as? List<Map<String, Any?>> ?: emptyList()
            if (sources.isEmpty()) errors += "$rel: at least one source is required"
            sources.forEachIndexed { i, s ->
                for (key in listOf("title", "publisher", "licence")) {
                    if ((s[key] as? String).isNullOrBlank()) errors += "$rel: sources[$i].$key is required"
                }
                val path = (s["file"] as? String).orEmpty()
                if (path !in publicSources) errors += "$rel: sources[$i].file is not in the public source manifest"
                val parts = path.replace('\\', '/').split('/')
                if (path.isBlank() || path.startsWith('/') || ':' in path || parts.any {
                    it == ".." || it.lowercase() in setOf("certs", "certificates")
                }) errors += "$rel: sources[$i].file must be a public source path, never a personal certificate"
                val url = (s["url"] as? String).orEmpty()
                if (url.isNotEmpty()) {
                    val uri = runCatching { URI(url) }.getOrNull()
                    if (uri?.scheme != "https" || uri.host.isNullOrBlank() || uri.userInfo != null) {
                        errors += "$rel: sources[$i].url must be a valid HTTPS URL"
                    }
                }
            }
            if (body.isEmpty()) errors += "$rel: body is empty"
            if (Regex("(?m)^# ").containsMatchIn(body)) errors += "$rel: use ## and ### headings only"
            if (Regex("(?m)^#{4,} ").containsMatchIn(body)) errors += "$rel: headings deeper than ### are not rendered"
            if (Regex("<[a-zA-Z/][^>]*>").containsMatchIn(body.replace(Regex("`[^`]*`"), ""))) {
                warnings += "$rel: looks like it contains HTML, which is not rendered"
            }
            topics += mutableMapOf(
                "id" to id,
                "title" to str("title"),
                "category" to category,
                "group" to str("group"),
                "order" to ((meta["order"] as? Number)?.toInt() ?: 0),
                "summary" to summary,
                "keywords" to ((meta["keywords"] as? List<*>)?.map { it.toString() } ?: emptyList<String>()),
                "sources" to sources.map { s ->
                    listOf("title", "publisher", "version", "date", "url", "licence", "file")
                        .associateWith { (s[it] as? String)?.trim().orEmpty() }
                },
                "related" to ((meta["related"] as? List<*>)?.map { it.toString() } ?: emptyList<String>()),
                "body" to body,
            )
        }

        val ids = topics.map { it["id"] as String }.toSet()
        fun missing(message: String) {
            if (strictLinks.get()) errors += message else warnings += message
        }
        topics.forEach { topic ->
            val id = topic["id"] as String
            val related = topic["related"] as List<String>
            related.filter { it !in ids }.forEach { missing("$id: related topic '$it' does not exist") }
            topic["related"] = related.filter { it in ids && it != id }.distinct()
            topicLink.findAll(topic["body"] as String).map { it.groupValues[1] }.filter { it !in ids }.distinct()
                .forEach { missing("$id: link to missing topic '$it'") }
        }

        val glossary = mutableListOf<Map<String, Any?>>()
        File(root, "glossary").listFiles { f -> f.extension == "json" }?.sortedBy { it.name }?.forEach { file ->
            val rel = file.relativeTo(root).path
            val entries = try {
                slurper.parse(file) as List<Map<String, Any?>>
            } catch (e: Exception) {
                errors += "$rel: not a valid JSON array (${e.message?.lineSequence()?.firstOrNull()})"; return@forEach
            }
            entries.forEachIndexed { i, entry ->
                val term = (entry["term"] as? String)?.trim().orEmpty()
                val definition = (entry["definition"] as? String)?.trim().orEmpty()
                if (term.isEmpty() || definition.isEmpty()) {
                    errors += "$rel[$i]: term and definition are required"; return@forEachIndexed
                }
                val links = (entry["topics"] as? List<*>)?.map { it.toString() }.orEmpty()
                links.filter { it !in ids }.forEach { missing("$rel[$i]: glossary topic '$it' does not exist") }
                glossary += mapOf(
                    "term" to term,
                    "abbr" to (entry["abbr"] as? String)?.trim().orEmpty(),
                    "definition" to definition,
                    "source" to (entry["source"] as? String)?.trim().orEmpty(),
                    "topics" to links.filter { it in ids },
                )
            }
        }
        // The same term is often defined by several documents: keep one entry per term and source.
        val mergedGlossary = glossary
            .groupBy { (it["term"] as String).lowercase() to (it["definition"] as String).lowercase() }
            .map { (_, same) ->
                same.first() + mapOf(
                    "topics" to same.flatMap { it["topics"] as List<String> }.distinct(),
                    "source" to same.map { it["source"] as String }.filter { it.isNotBlank() }.distinct().joinToString("; "),
                )
            }
            .sortedBy { (it["term"] as String).lowercase() }

        warnings.forEach { logger.warn("content warning: $it") }
        if (errors.isNotEmpty()) {
            throw GradleException("Content has ${errors.size} error(s):\n" + errors.joinToString("\n") { " - $it" })
        }

        val usedCategories = topics.map { it["category"] }.toSet()
        val bundle = mapOf(
            "version" to appVersion.get(),
            "commit" to releaseCommit.get(),
            "snapshotDate" to snapshotDate.get(),
            "categories" to categories.filter { it["id"] in usedCategories },
            "topics" to topics.sortedWith(compareBy({ it["category"] as String }, { it["order"] as Int }, { it["title"] as String })),
            "glossary" to mergedGlossary,
        )
        val out = File(outputDir.get().asFile, "files/content.json")
        out.parentFile.mkdirs()
        out.writeText(JsonOutput.toJson(bundle))
        codeLicence.get().asFile.copyTo(File(out.parentFile, "LICENSE.txt"), overwrite = true)
        contentLicence.get().asFile.copyTo(File(out.parentFile, "CONTENT-LICENSE.txt"), overwrite = true)
        thirdPartyNotices.get().asFile.copyTo(File(out.parentFile, "THIRD_PARTY_NOTICES.txt"), overwrite = true)
        logger.lifecycle("Content: ${topics.size} topics, ${mergedGlossary.size} glossary terms, ${warnings.size} warning(s) -> ${out.length() / 1024} KiB")
    }
}
