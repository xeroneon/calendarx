package dev.calendarx.app.data.cache

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase

/**
 * Room snapshot cache (plan §3): one row per collection/item/occurrence plus a single
 * `sync_state` row describing the saved window and the last successful sync.
 */
@Entity(tableName = "collections")
data class CollectionEntity(
    @androidx.room.PrimaryKey val key: String,
    val displayName: String,
    val color: String? = null,
    val description: String? = null,
)

@Entity(tableName = "items", primaryKeys = ["calendarKey", "uid"])
data class ItemEntity(
    val calendarKey: String,
    val uid: String,
    val kind: String? = null,
    val summary: String? = null,
    /** Raw wire item JSON so detail rows keep attendees/alarms/recurrence. */
    val json: String,
)

@Entity(
    tableName = "occurrences",
    primaryKeys = ["calendarKey", "uid", "startUtc", "startLocal"],
)
data class OccurrenceEntity(
    val calendarKey: String,
    val uid: String,
    val startUtc: String,
    val endUtc: String,
    val startLocal: String,
    val allDay: Boolean,
    /** Raw wire occurrence JSON. */
    val json: String,
)

@Entity(tableName = "sync_state")
data class SyncStateEntity(
    @androidx.room.PrimaryKey val id: Int = 1,
    val lastSyncedAt: Long? = null,
    val windowStart: String? = null,
    val windowEnd: String? = null,
    val status: String? = null,
    val lastError: String? = null,
    val updatedAt: Long? = null,
)

@Entity(tableName = "optimistic_backups")
data class OptimisticBackupEntity(
    @androidx.room.PrimaryKey val calendarKey: String,
    val itemsJson: String,
    val occurrencesJson: String,
    val createdAt: Long,
)

@Dao
interface CacheDao {
    @Query("SELECT * FROM collections ORDER BY displayName COLLATE NOCASE")
    suspend fun collections(): List<CollectionEntity>

    @Query("SELECT * FROM items")
    suspend fun items(): List<ItemEntity>

    @Query("SELECT * FROM occurrences")
    suspend fun occurrences(): List<OccurrenceEntity>

    @Query("SELECT * FROM sync_state WHERE id = 1")
    suspend fun syncState(): SyncStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCollections(rows: List<CollectionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(rows: List<ItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOccurrences(rows: List<OccurrenceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putSyncState(row: SyncStateEntity)

    @Query("DELETE FROM collections")
    suspend fun clearCollections()

    @Query("DELETE FROM items")
    suspend fun clearItems()

    @Query("DELETE FROM occurrences")
    suspend fun clearOccurrences()

    @Query("DELETE FROM items WHERE calendarKey = :calendarKey")
    suspend fun clearItemsFor(calendarKey: String)

    @Query("DELETE FROM occurrences WHERE calendarKey = :calendarKey")
    suspend fun clearOccurrencesFor(calendarKey: String)

    @Query("DELETE FROM sync_state")
    suspend fun clearSyncState()

    @Query("SELECT * FROM optimistic_backups WHERE calendarKey = :calendarKey")
    suspend fun optimisticBackup(calendarKey: String): OptimisticBackupEntity?

    @Query("SELECT * FROM optimistic_backups")
    suspend fun optimisticBackups(): List<OptimisticBackupEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putOptimisticBackup(row: OptimisticBackupEntity)

    @Query("DELETE FROM optimistic_backups WHERE calendarKey = :calendarKey")
    suspend fun clearOptimisticBackup(calendarKey: String)

    @Query("DELETE FROM optimistic_backups")
    suspend fun clearOptimisticBackups()
}

@Database(
    entities = [
        CollectionEntity::class,
        ItemEntity::class,
        OccurrenceEntity::class,
        SyncStateEntity::class,
        OptimisticBackupEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class CalendarCacheDatabase : RoomDatabase() {
    abstract fun cacheDao(): CacheDao

    companion object {
        /** v2 adds the optimistic backup table; existing caches upgrade in place. */
        val MIGRATION_1_2 = androidx.room.migration.Migration(1, 2) {
            it.execSQL(
                "CREATE TABLE IF NOT EXISTS `optimistic_backups` (" +
                    "`calendarKey` TEXT NOT NULL, `itemsJson` TEXT NOT NULL, " +
                    "`occurrencesJson` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`calendarKey`))",
            )
        }
    }
}
