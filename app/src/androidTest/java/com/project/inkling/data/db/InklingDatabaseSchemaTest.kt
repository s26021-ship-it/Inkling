package com.project.inkling.data.db

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** 저장소에 남긴 스키마 파일로 DB를 만들 수 있어야 다음 버전의 마이그레이션을 시험할 수 있다. */
class InklingDatabaseSchemaTest {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        InklingDatabase::class.java,
    )

    @Test
    fun versionOne_isCreatedFromTheSavedSchema() {
        helper.createDatabase(TEST_FILE, 1).use { database ->
            database.query("SELECT name FROM sqlite_master WHERE type = 'table'").use { cursor ->
                val tables = List(cursor.count) { row ->
                    cursor.moveToPosition(row)
                    cursor.getString(0)
                }
                assertEquals(
                    setOf("Book", "Quote", "DailyPick"),
                    tables.toSet() - setOf("android_metadata", "room_master_table"),
                )
            }
        }
        helper.runMigrationsAndValidate(TEST_FILE, 1, true).close()
    }

    private companion object {
        const val TEST_FILE = "schema-test.db"
    }
}
