package com.simploid.runtime.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

sealed interface RefreshState {
    object Idle : RefreshState
    object Refreshing : RefreshState
    object Success : RefreshState
    data class Error(val throwable: Throwable) : RefreshState
}

class NetworkBoundResource<T>(
    private val query: () -> Flow<T>,
    private val fetch: suspend () -> T,
    private val saveFetchResult: suspend (T) -> Unit,
    private val shouldFetch: (T?) -> Boolean = { true },
) {
    private val _refreshState = MutableStateFlow<RefreshState>(RefreshState.Idle)
    val refreshState: StateFlow<RefreshState> = _refreshState.asStateFlow()

    val data: Flow<T> = query().distinctUntilChanged()

    suspend fun refresh() {
        _refreshState.value = RefreshState.Refreshing
        try {
            val current = query().first()
            if (shouldFetch(current)) {
                val remote = fetch()
                saveFetchResult(remote)
            }
            _refreshState.value = RefreshState.Success
        } catch (e: Exception) {
            _refreshState.value = RefreshState.Error(e)
        }
    }
}