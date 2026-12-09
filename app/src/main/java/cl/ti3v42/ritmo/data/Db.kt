package cl.ti3v42.ritmo.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val username: String,
    val saltB64: String,
    val hashB64: String,
    val iterations: Int,
    val createdAt: Long
)

@Entity(tableName = "game_events")
data class GameEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ts: Long,
    val user: String,
    val result: String,   // S / E / L / Z
    val position: Int,
    val score: Int,
    val synced: Int = 0   // 0 = pendiente, 1 = exportado/sincronizado
)

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE username = :username LIMIT 1")
    suspend fun find(username: String): UserEntity?

    @Query("SELECT COUNT(*) FROM users")
    suspend fun count(): Int

    @Insert
    suspend fun insert(user: UserEntity): Long

    @Query("DELETE FROM users")
    suspend fun deleteAll()
}

@Dao
interface GameEventDao {
    @Insert
    suspend fun insert(event: GameEventEntity): Long

    @Query("SELECT * FROM game_events ORDER BY ts DESC LIMIT 200")
    fun observeAll(): Flow<List<GameEventEntity>>

    @Query("SELECT * FROM game_events WHERE synced = 0 ORDER BY ts ASC")
    suspend fun pending(): List<GameEventEntity>

    @Query("UPDATE game_events SET synced = 1 WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<Long>)

    @Query("SELECT COUNT(*) FROM game_events WHERE synced = 0")
    fun observePendingCount(): Flow<Int>

    @Query("DELETE FROM game_events")
    suspend fun deleteAll()
}

@Database(
    entities = [UserEntity::class, GameEventEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun eventDao(): GameEventDao

    companion object {
        fun open(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "ritmo.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}
