package com.example.domain.models

enum class LibrarySection {
    PURCHASES,
    DOWNLOADS,
    SAVED,
    BOOKMARKS,
    HISTORY,
}

data class HistoryEntry(
    val contentId: String,
    val lastOpenedEpochMs: Long,
    val progressPercent: Int,
)

data class LibraryState(
    val purchasedIds: Set<String> = emptySet(),
    val downloadedIds: Set<String> = emptySet(),
    val savedIds: Set<String> = emptySet(),
    val bookmarkedIds: Set<String> = emptySet(),
    val history: List<HistoryEntry> = emptyList(),
)
