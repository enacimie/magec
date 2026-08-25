package com.magec.runtime.form

/**
 * A selectable option for a relation field: the referenced entity's id plus
 * a human-readable label (its title/name/label field, falling back to id).
 */
data class RelationOption(
    val id: String,
    val label: String,
)
