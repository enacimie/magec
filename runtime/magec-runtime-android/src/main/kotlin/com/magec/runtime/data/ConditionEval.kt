package com.magec.runtime.data

/**
 * Condition comparator for the `if` action.
 *
 * Operands arrive already resolved (literal, `=SEL`, `${result.x}`,
 * `${event.x}`) as `Any?`. Comparison is **numeric when both sides are
 * numbers** and lexicographic otherwise, so `${event.x} > 5` works with the
 * sensor's numeric value and an ISO date compares as text without surprises.
 *
 * Pure and Android-free: unit tested on the JVM.
 */
object ConditionEval {

    /** Operadores admitidos por `if.op` (validados también en build). */
    val OPERATORS = setOf(
        "eq", "neq", "gt", "gte", "lt", "lte",
        "contains", "startsWith", "endsWith", "matches",
        "isBlank", "isNotEmpty", "isNull", "isNotNull",
    )

    fun compare(left: Any?, op: String, right: Any?): Boolean {
        val l = text(left)
        val r = text(right)
        return when (op) {
            "eq" -> l == r
            "neq" -> l != r
            "gt" -> order(l, r) > 0
            "gte" -> order(l, r) >= 0
            "lt" -> order(l, r) < 0
            "lte" -> order(l, r) <= 0
            "contains" -> l.contains(r)
            "startsWith" -> l.startsWith(r)
            "endsWith" -> l.endsWith(r)
            // `matches` = el patrón aparece en algún punto (búsqueda no
            // anclada: `\d+` casa "abc123"); para anclar usa ^…$ explícitos.
            "matches" -> Regex(r).containsMatchIn(l)
            "isBlank" -> l.isBlank()
            "isNotEmpty" -> l.isNotEmpty()
            "isNull" -> left == null
            "isNotNull" -> left != null
            else -> throw IllegalArgumentException("Unknown condition operator '$op'")
        }
    }

    private fun text(value: Any?): String = value?.toString() ?: ""

    /** Numeric when both sides parse as numbers, lexicographic otherwise. */
    private fun order(left: String, right: String): Int {
        val ld = left.toDoubleOrNull()
        val rd = right.toDoubleOrNull()
        return if (ld != null && rd != null) ld.compareTo(rd) else left.compareTo(right)
    }
}