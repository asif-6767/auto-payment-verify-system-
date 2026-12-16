package com.example.data.local

enum class SyncStatus {
    NEW,
    QUEUED,
    SYNCING,
    SYNCED,
    DUPLICATE,
    REJECTED,
    ERROR;

    val isUnsynced: Boolean
        get() = this == NEW || this == QUEUED || this == SYNCING || this == ERROR
}
