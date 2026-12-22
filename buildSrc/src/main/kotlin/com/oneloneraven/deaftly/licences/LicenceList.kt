package com.oneloneraven.deaftly.licences

const val LICENCE_LIST_PATH = "licences/components.txt"

/** Something the app ships that someone else made. [modules] are Gradle's group:name for it, and empty for native code, models and data. */
data class LicensedComponent(
    val name: String,
    val licence: String,
    val source: String,
    val notices: List<String>,
    val modules: List<String>,
)

private const val NAME_PREFIX = "# "
private val KEYS = setOf("licence", "source", "notice", "module")

/** Reads the licence list: a "# Name" line starts each component, then "key: value" lines. Lines starting "//" are comments. */
fun parseLicenceList(text: String): List<LicensedComponent> {
    val blocks = mutableListOf<Pair<String, MutableList<Pair<String, String>>>>()
    text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("//") }.forEach { line ->
        if (line.startsWith(NAME_PREFIX)) {
            blocks += line.removePrefix(NAME_PREFIX).trim() to mutableListOf()
        } else {
            val key = line.substringBefore(':').trim()
            require(':' in line && key in KEYS) { "$LICENCE_LIST_PATH has a line it can't read: $line" }
            val block = requireNotNull(blocks.lastOrNull()) { "$LICENCE_LIST_PATH has a line before the first component: $line" }
            block.second += key to line.substringAfter(':').trim()
        }
    }
    return blocks.map { (name, fields) ->
        fun all(key: String) = fields.filter { it.first == key }.map { it.second }

        fun one(key: String) = requireNotNull(all(key).singleOrNull()) { "$name in $LICENCE_LIST_PATH needs exactly one $key" }
        val source =
            one(
                "source",
            ).also { require(it.startsWith("https://")) { "$name's source in $LICENCE_LIST_PATH must be an https link" } }
        LicensedComponent(name, one("licence"), source, all("notice"), all("module"))
    }
}

fun licenceViolations(
    components: List<LicensedComponent>,
    shippedModules: Set<String>,
    textFiles: Set<String>,
): List<String> {
    val listed = components.flatMap { it.modules }
    val wanted = components.flatMap { component -> (component.notices + "${component.licence}.txt").map { it to component.name } }
    return (shippedModules - listed.toSet()).sorted().map { "Shipped but not listed: $it" } +
        (listed.toSet() - shippedModules).sorted().map { "Listed but not shipped: $it" } +
        listed
            .groupingBy { it }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .sorted()
            .map { "Listed twice: $it" } +
        wanted.filter { it.first !in textFiles }.map { (file, name) -> "No licences/texts/$file for $name" }
}
