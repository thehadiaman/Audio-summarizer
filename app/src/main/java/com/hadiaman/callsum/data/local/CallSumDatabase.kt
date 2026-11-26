package com.hadiaman.callsum.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [CallEntity::class, SummaryEntity::class, SeenSourceEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class CallSumDatabase : RoomDatabase() {
    abstract fun callDao(): CallDao

    companion object {
        const val NAME = "callsum.db"
    }
}
