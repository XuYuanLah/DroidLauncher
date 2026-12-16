package com.xuyuanlah.droidlauncher.data

/**
 * Settings backup as plain text: a header line, then one "<type>:<key>=<value>" line per setting.
 * Types: b boolean, s string, i int, l long, f float, d double. Backslash and newline in values are
 * escaped, so multi-line settings (favorites, the look) fit on one line. Pure, for JVM unit tests.
 */
object BackupCodec {

    const val HEADER = "# DroidLauncher settings backup v1"

    data class Entry(val type: Char, val key: String, val value: String)

    private val TYPES = setOf('b', 's', 'i', 'l', 'f', 'd')

    /** [header] lets other files reuse this format with their own first line, as theme files do. */
    fun encode(entries: List<Entry>, header: String = HEADER): String = buildString {
        appendLine(header)
        entries.sortedBy { it.key }.forEach { appendLine("${it.type}:${escape(it.key)}=${escape(it.value)}") }
    }

    /** Null when [text] does not start with [header]. Unreadable lines are skipped. */
    fun decode(text: String, header: String = HEADER): List<Entry>? {
        val lines = text.lines()
        if (lines.firstOrNull()?.trim() != header) return null
        return lines.drop(1).mapNotNull { line ->
            if (line.length < 3 || line[1] != ':' || line[0] !in TYPES) return@mapNotNull null
            val eq = line.indexOf('=', startIndex = 2)
            if (eq < 0) return@mapNotNull null
            val entry = Entry(line[0], unescape(line.substring(2, eq)), unescape(line.substring(eq + 1)))
            entry.takeIf { isValid(it) }
        }
    }

    private fun isValid(e: Entry): Boolean = e.key.isNotEmpty() && when (e.type) {
        'b' -> e.value == "true" || e.value == "false"
        'i' -> e.value.toIntOrNull() != null
        'l' -> e.value.toLongOrNull() != null
        'f' -> e.value.toFloatOrNull() != null
        'd' -> e.value.toDoubleOrNull() != null
        else -> true
    }

    fun escape(text: String): String =
        text.replace("\\", "\\\\").replace("\n", "\\n").replace("\r", "\\r").replace("=", "\\e")

    fun unescape(text: String): String = buildString {
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '\\' && i + 1 < text.length) {
                when (text[i + 1]) {
                    'n' -> append('\n')
                    'r' -> append('\r')
                    'e' -> append('=')
                    else -> append(text[i + 1])
                }
                i += 2
            } else {
                append(c)
                i++
            }
        }
    }
}
