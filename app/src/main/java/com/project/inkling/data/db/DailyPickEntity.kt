package com.project.inkling.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "DailyPick",
    foreignKeys = [
        ForeignKey(
            entity = QuoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["quoteId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("quoteId")],
)
data class DailyPickEntity(
    // `YYYY-MM-DD`
    @PrimaryKey val date: String,
    val quoteId: String,
)
