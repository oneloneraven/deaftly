package com.oneloneraven.deaftly.release

private val format = Regex("""(\d{1,3})\.(\d{1,3})\.(\d{1,3})""")

// Each part goes up to 999.
private const val PARTS = 1_000

class AppVersion(
    val name: String,
) {
    val code: Int

    init {
        val match = requireNotNull(format.matchEntire(name)) { "appVersion must be X.Y.Z with each part 0-999, not $name" }
        val (major, minor, patch) = match.destructured.toList().map(String::toInt)
        code = ((major * PARTS + minor) * PARTS + patch).coerceAtLeast(1)
    }
}
