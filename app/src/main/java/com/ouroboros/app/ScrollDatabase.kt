package com.ouroboros.app

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** Scrolled seconds per day ("2026-12-25") and app package. Nothing from the screen is stored. */
@Entity(tableName = "scroll_minute", primaryKeys = ["date", "app"])
data class ScrollMinute(val date: String, val app: String, val seconds: Int)

@Dao
interface ScrollDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfMissing(row: ScrollMinute)

    @Query("UPDATE scroll_minute SET seconds = seconds + :seconds WHERE date = :date AND app = :app")
    suspend fun increase(date: String, app: String, seconds: Int)

    // Not an UPSERT: that needs a newer SQLite than minSdk 26 ships.
    @Transaction
    suspend fun add(date: String, app: String, seconds: Int) {
        insertIfMissing(ScrollMinute(date, app, 0))
        increase(date, app, seconds)
    }

    @Query("SELECT * FROM scroll_minute WHERE date >= :date ORDER BY date, app")
    fun since(date: String): Flow<List<ScrollMinute>>

    @Query("DELETE FROM scroll_minute")
    suspend fun clear()
}

@Database(entities = [ScrollMinute::class], version = 1, exportSchema = false)
abstract class ScrollDatabase : RoomDatabase() {
    abstract fun dao(): ScrollDao

    companion object {
        @Volatile
        private var instance: ScrollDatabase? = null

        fun get(context: Context): ScrollDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, ScrollDatabase::class.java, "scroll.db")
                .build().also { instance = it }
        }
    }
}
