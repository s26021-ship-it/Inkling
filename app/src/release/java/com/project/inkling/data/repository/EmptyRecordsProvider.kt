package com.project.inkling.data.repository

class EmptyRecordsProvider : InitialRecordsProvider {
    override fun createInitialRecords(): InitialRecords = InitialRecords()
}
