package com.project.inkling.data.repository

class InMemoryRecordsRepository(
    private val recordStore: InMemoryRecordStore,
) : RecordsRepository {
    override suspend fun clearAllRecords() {
        val removedQuotes = recordStore.update { recordState ->
            RecordState(
                settings = recordState.settings.copy(lastSelectedBookId = null),
                nextSavedOrder = recordState.nextSavedOrder,
            ) returning recordState.quotes.values
        }
        recordStore.cancelPurges(removedQuotes.mapNotNull(StoredQuote::deletionToken))
    }
}
