package com.simploid.runtime.data

enum class SyncState {
    LOCAL_ONLY,
    PENDING_UPLOAD,
    SYNCED,
    CONFLICT,
    PENDING_DELETE,
}