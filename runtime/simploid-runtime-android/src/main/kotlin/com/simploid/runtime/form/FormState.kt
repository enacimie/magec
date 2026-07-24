package com.simploid.runtime.form

data class FormState<T>(
    val entity: T,
    val original: T,
    val errors: Map<String, List<String>> = emptyMap(),
    val isDirty: Boolean = false,
    val isSaving: Boolean = false,
)