package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "swap_history")
data class SwapHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val mediaType: String,
    val originalPath: String,
    val resultPath: String,
    val sourcePath: String,
    val fidelity: String,
    val blendPreset: String,
    val compatibilityScore: Int,
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface SwapHistoryDao {
    @Query("SELECT * FROM swap_history ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SwapHistoryEntity>>

    @Query("SELECT * FROM swap_history WHERE mediaType = :mediaType ORDER BY createdAt DESC")
    fun observeByType(mediaType: String): Flow<List<SwapHistoryEntity>>

    @Query("SELECT * FROM swap_history WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SwapHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SwapHistoryEntity): Long

    @Query("DELETE FROM swap_history WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Database(entities = [SwapHistoryEntity::class], version = 1, exportSchema = false)
abstract class MorphLabDatabase : RoomDatabase() {
    abstract fun swapHistoryDao(): SwapHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: MorphLabDatabase? = null

        fun getInstance(context: Context): MorphLabDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MorphLabDatabase::class.java,
                    "morphlab.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
