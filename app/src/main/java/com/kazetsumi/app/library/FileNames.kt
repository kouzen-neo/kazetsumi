package com.kazetsumi.app.library

/** Safe file and folder names for downloads and exports. */
object FileNames {
    const val MAX_LENGTH = 80
    private const val MIN_TITLE_LENGTH = 8

    /** Letters, marks, and digits of any script are kept, so titles in Japanese stay distinct. */
    private val UNSAFE = Regex("""[^\p{L}\p{M}\p{N} ._-]""")

    fun safe(
        raw: String,
        fallback: String,
        maxLength: Int = MAX_LENGTH,
    ): String =
        raw
            .trim()
            .replace(UNSAFE, "_")
            .trim('.', ' ', '_')
            .take(maxLength)
            .dropLastWhile { it.isHighSurrogate() }
            .trimEnd('.', ' ', '_')
            .ifBlank { fallback }

    /** "[title] [label]" within [MAX_LENGTH]; a long title is shortened so the label survives. */
    fun titled(
        title: String,
        label: String,
    ): String {
        val safeLabel = safe(label, fallback = "chapter", maxLength = MAX_LENGTH - MIN_TITLE_LENGTH - 1)
        val safeTitle = safe(title, fallback = "", maxLength = MAX_LENGTH - safeLabel.length - 1)
        return "$safeTitle $safeLabel".trim()
    }

    /** [name], or "[name] (2)", "[name] (3)", and so on: the first one that is not [taken]. */
    fun unique(
        name: String,
        taken: (String) -> Boolean,
    ): String = if (!taken(name)) name else generateSequence(2) { it + 1 }.map { "$name ($it)" }.first { !taken(it) }

    /** One distinct export name per label, in order. */
    fun exportNames(
        title: String,
        labels: List<String>,
    ): List<String> {
        val used = mutableSetOf<String>()
        return labels.map { label -> unique(titled(title, label)) { it in used }.also { used += it } }
    }
}
