package com.simploid.runtime.sync

interface SyncEngine {
    suspend fun pushPending(): Int
    suspend fun pullRemote(): Int
    suspend fun pushDeletes(): Int
}
