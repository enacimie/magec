package com.magec.runtime.plugins.text

/**
 * Pure string operations backing the `text` factory plugin.
 *
 * No Android/no I/O: everything here is deterministic and unit tested. These
 * are the transformations the App Inventor `text` block set offers
 * (split/join/replace/trim/case/contains) stripped to primitives that compose
 * through `call` chains and `${result.value}` placeholders.
 */
object TextOps {

    /** Trims leading/trailing whitespace (Kotlin `trim`, Unicode-aware). */
    fun trim(text: String): String = text.trim()

    fun upper(text: String): String = text.uppercase()

    fun lower(text: String): String = text.lowercase()

    /**
     * Part of [text] after the first occurrence of [delimiter].
     * Empty string when [delimiter] is absent or empty.
     */
    fun after(text: String, delimiter: String): String {
        if (delimiter.isEmpty()) return ""
        val index = text.indexOf(delimiter)
        return if (index < 0) "" else text.substring(index + delimiter.length)
    }

    /**
     * Part of [text] before the first occurrence of [delimiter].
     * Empty string when [delimiter] is absent or empty.
     */
    fun before(text: String, delimiter: String): String {
        if (delimiter.isEmpty()) return ""
        val index = text.indexOf(delimiter)
        return if (index < 0) "" else text.substring(0, index)
    }

    /** Part of [text] after the **last** occurrence of [delimiter]. */
    fun afterLast(text: String, delimiter: String): String {
        if (delimiter.isEmpty()) return ""
        val index = text.lastIndexOf(delimiter)
        return if (index < 0) "" else text.substring(index + delimiter.length)
    }

    /** Part of [text] before the **last** occurrence of [delimiter]. */
    fun beforeLast(text: String, delimiter: String): String {
        if (delimiter.isEmpty()) return ""
        val index = text.lastIndexOf(delimiter)
        return if (index < 0) "" else text.substring(0, index)
    }

    /** Replaces every literal occurrence of [search] with [replacement]. */
    fun replace(text: String, search: String, replacement: String): String =
        if (search.isEmpty()) text else text.replace(search, replacement)

    /**
     * Replaces every match of the regular expression [pattern] with
     * [replacement]. Throws [IllegalArgumentException] on an invalid pattern.
     */
    fun replaceRegex(text: String, pattern: String, replacement: String): String =
        Regex(pattern).replace(text, replacement)

    /**
     * Substring from [start] (inclusive) to [end] (exclusive). [end] defaults
     * to the end of the string. Indices are clamped to the valid range so a
     * slightly off range degrades gracefully instead of crashing the screen.
     */
    fun substring(text: String, start: Int, end: Int? = null): String {
        val from = start.coerceIn(0, text.length)
        val to = (end ?: text.length).coerceIn(from, text.length)
        return text.substring(from, to)
    }

    fun length(text: String): Int = text.length

    fun contains(text: String, search: String): Boolean =
        if (search.isEmpty()) false else text.contains(search)

    fun startsWith(text: String, prefix: String): Boolean = text.startsWith(prefix)

    fun endsWith(text: String, suffix: String): Boolean = text.endsWith(suffix)

    /** True when [text] matches [pattern] entirely or partially. */
    /** El patrón aparece en algún punto de [text] (búsqueda no anclada; usa ^…$ para anclar). */
    fun matches(text: String, pattern: String): Boolean = Regex(pattern).containsMatchIn(text)

    fun isBlank(text: String): Boolean = text.isBlank()

    /** [text] when it has content, otherwise [fallback]. */
    fun orDefault(text: String, fallback: String): String =
        if (text.isBlank()) fallback else text

    /**
     * Percent-encodes [text] for use in a URL query. Spaces become `%20`
     * (not `+`) so the value is valid in any query position.
     */
    fun urlEncode(text: String): String =
        java.net.URLEncoder.encode(text, Charsets.UTF_8.name()).replace("+", "%20")

    /** Decodes a percent-encoded [text] (`+` also becomes a space). */
    fun urlDecode(text: String): String =
        java.net.URLDecoder.decode(text, Charsets.UTF_8.name())

    /**
     * First match of [pattern] in [text], returning capture group [group]
     * (default: 1 when the pattern has groups, else 0). Empty string when
     * there is no match. Throws [IllegalArgumentException] on a bad pattern.
     */
    fun extract(text: String, pattern: String, group: Int? = null): String {
        val regex = Regex(pattern)
        val match = regex.find(text) ?: return ""
        val index = group ?: if (match.groups.size > 1) 1 else 0
        return match.groupValues.getOrNull(index) ?: ""
    }
}