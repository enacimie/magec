package com.magec.runtime.data

sealed class AsyncValue<out T> {
    object Loading : AsyncValue<Nothing>()
    object Empty : AsyncValue<Nothing>()
    data class Success<T>(val data: T) : AsyncValue<T>()
    data class Error(val throwable: Throwable) : AsyncValue<Nothing>()

    /**
     * Current data when this is [Success], else null. Lets generated code read
     * a record outside the `when (val item = state.item)` scope (for example
     * inside an event subscription) without naming the entity type.
     */
    @Suppress("UNCHECKED_CAST")
    fun dataOrNull(): T? = (this as? Success<T>)?.data
}