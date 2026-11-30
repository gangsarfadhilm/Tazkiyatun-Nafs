package com.example.data.local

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
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.example.model.MuhasabahEntry
import com.example.model.SakinahSession
import com.example.model.UserProfile
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: String = "local_user",
    val displayName: String,
    val dailyGoalCount: Long,
    val currentStreak: Long,
    val longestStreak: Long,
    val lastCheckInDate: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): UserProfile = UserProfile(
        id = id,
        displayName = displayName,
        dailyGoalCount = dailyGoalCount,
        currentStreak = currentStreak,
        longestStreak = longestStreak,
        lastCheckInDate = lastCheckInDate,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )
}

@Entity(tableName = "muhasabah_entries")
data class MuhasabahEntryEntity(
    @PrimaryKey val id: String,
    val dateKey: String,
    val timeWindow: String,
    val qalbScore: Long,
    val detectedAilment: String,
    val completedHabits: List<String>,
    val triggerNote: String,
    val reframingNote: String,
    val gratitudeNote: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): MuhasabahEntry = MuhasabahEntry(
        id = id,
        dateKey = dateKey,
        timeWindow = timeWindow,
        qalbScore = qalbScore,
        detectedAilment = detectedAilment,
        completedHabits = completedHabits,
        triggerNote = triggerNote,
        reframingNote = reframingNote,
        gratitudeNote = gratitudeNote,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )
}

@Entity(tableName = "sakinah_sessions")
data class SakinahSessionEntity(
    @PrimaryKey val id: String,
    val protocolId: String,
    val durationSeconds: Long,
    val cyclesCompleted: Long,
    val preCalmScore: Long,
    val postCalmScore: Long,
    val createdAtMillis: Long
) {
    fun toDomain(): SakinahSession = SakinahSession(
        id = id,
        protocolId = protocolId,
        durationSeconds = durationSeconds,
        cyclesCompleted = cyclesCompleted,
        preCalmScore = preCalmScore,
        postCalmScore = postCalmScore,
        createdAtMillis = createdAtMillis
    )
}

class TazkiyahTypeConverters {
    @TypeConverter
    fun fromStringList(list: List<String>): String {
        val array = JSONArray()
        list.forEach { array.put(it) }
        return array.toString()
    }

    @TypeConverter
    fun toStringList(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            List(array.length()) { index -> array.optString(index, "") }
                .filter { it.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

@Dao
interface TazkiyahDao {
    @Query("SELECT * FROM user_profile WHERE id = 'local_user' LIMIT 1")
    fun observeUserProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 'local_user' LIMIT 1")
    suspend fun getUserProfileOnce(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserProfile(profile: UserProfileEntity)

    @Query("SELECT * FROM muhasabah_entries ORDER BY createdAtMillis DESC")
    fun observeMuhasabahEntries(): Flow<List<MuhasabahEntryEntity>>

    @Query("SELECT * FROM muhasabah_entries WHERE id = :id LIMIT 1")
    suspend fun getMuhasabahEntryById(id: String): MuhasabahEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMuhasabahEntry(entry: MuhasabahEntryEntity)

    @Query("DELETE FROM muhasabah_entries WHERE id = :id")
    suspend fun deleteMuhasabahEntryById(id: String)

    @Query("SELECT * FROM sakinah_sessions ORDER BY createdAtMillis DESC")
    fun observeSakinahSessions(): Flow<List<SakinahSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSakinahSession(session: SakinahSessionEntity)
}

@Database(
    entities = [
        UserProfileEntity::class,
        MuhasabahEntryEntity::class,
        SakinahSessionEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(TazkiyahTypeConverters::class)
abstract class TazkiyahDatabase : RoomDatabase() {
    abstract fun tazkiyahDao(): TazkiyahDao

    companion object {
        @Volatile
        private var INSTANCE: TazkiyahDatabase? = null

        fun getInstance(context: Context): TazkiyahDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TazkiyahDatabase::class.java,
                    "tazkiyatun_nafs.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
