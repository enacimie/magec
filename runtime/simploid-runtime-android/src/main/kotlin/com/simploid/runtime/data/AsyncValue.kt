package com.simploid.runtime.data

sealed class AsyncValue<out T> {
    object Loading : AsyncValue<Nothing>()
    object Empty : AsyncValue<Nothing>()
    data class Success<T>(val data: T) : AsyncValue<T>()
    data class Error(val throwable: Throwable) : AsyncValue<Nothing>()
}