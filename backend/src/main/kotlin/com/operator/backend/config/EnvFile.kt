package com.operator.backend.config

import java.io.File

/**
 * Minimal `.env` reader: `KEY=value`, optional `export ` prefix, `#` comments, single or double
 * quotes stripped. Real environment variables take precedence over the file. No dependency,
 * no interpolation, no surprises.
 */
object EnvFile {
    /** In quotes, and perhaps a comment after them. */
    private val QUOTED = Regex("""(?:"([^"]*)"|'([^']*)')(?:\s+#.*)?""")

    fun parse(text: String): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        // Windows editors may begin a file with an invisible mark, which would become part of the first name.
        text.removePrefix("\uFEFF").lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEach
            val body = line.removePrefix("export ").trim()
            val eq = body.indexOf('=')
            if (eq <= 0) return@forEach
            val key = body.substring(0, eq).trim()
            var value = body.substring(eq + 1).trim()
            value = when {
                QUOTED.matches(value) -> QUOTED.matchEntire(value)!!.groupValues.let { it[1] + it[2] }
                else -> value.substringBefore(" #").trim()
            }
            out[key] = value
        }
        return out
    }

    fun load(file: File): Map<String, String> = if (file.isFile) parse(file.readText()) else emptyMap()
}
