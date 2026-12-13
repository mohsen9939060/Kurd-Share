package app.kurdshare.core.transfer

/**
 * The sender chooses the file name, so it is untrusted: it must never be able to point outside the
 * download folder or create a hidden/odd file. Pure functions.
 */
object FileNames {
    const val MAX_BYTES = 120
    private const val FALLBACK = "file"
    private val RESERVED = setOf("CON", "PRN", "AUX", "NUL") + (1..9).map { "COM$it" } + (1..9).map { "LPT$it" }

    fun sanitize(raw: String): String {
        // Keep only what follows the last path separator.
        var name = raw.substringAfterLast('/').substringAfterLast('\\')
        name = name.map { ch -> if (ch.code < 0x20 || ch.code == 0x7F || ch in "<>:\"|?*") '_' else ch }.joinToString("")
        name = name.trim().trimStart('.').trimEnd('.', ' ')
        if (name.isEmpty()) return FALLBACK
        name = limitBytes(name)
        val base = name.substringBefore('.')
        if (base.uppercase() in RESERVED) name = "_$name"
        return name
    }

    /** Cuts the base name (never the extension) so the whole name fits in [MAX_BYTES] UTF-8 bytes. */
    private fun limitBytes(name: String): String {
        if (name.toByteArray(Charsets.UTF_8).size <= MAX_BYTES) return name
        val dot = name.lastIndexOf('.')
        val extension = if (dot > 0 && name.length - dot <= 16) name.substring(dot) else ""
        var base = name.substring(0, name.length - extension.length)
        while (base.isNotEmpty() && (base + extension).toByteArray(Charsets.UTF_8).size > MAX_BYTES) {
            base = base.dropLast(1) // drops whole characters, never half of one
            if (base.isNotEmpty() && base.last().isHighSurrogate()) base = base.dropLast(1)
        }
        return if (base.isEmpty()) FALLBACK + extension else base + extension
    }

    /** "photo.jpg" -> "photo (1).jpg" -> "photo (2).jpg" ... until [exists] says the name is free. */
    fun unique(name: String, exists: (String) -> Boolean): String {
        if (!exists(name)) return name
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val extension = if (dot > 0) name.substring(dot) else ""
        for (n in 1..9999) {
            val candidate = "$base ($n)$extension"
            if (!exists(candidate)) return candidate
        }
        return "$base (${System.currentTimeMillis()})$extension"
    }
}
