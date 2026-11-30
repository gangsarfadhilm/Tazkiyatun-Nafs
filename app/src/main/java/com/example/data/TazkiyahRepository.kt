package com.example.data

import com.example.data.local.MuhasabahEntryEntity
import com.example.data.local.SakinahSessionEntity
import com.example.data.local.TazkiyahDao
import com.example.data.local.UserProfileEntity
import com.example.model.HeartAilment
import com.example.model.MuhasabahEntry
import com.example.model.SakinahSession
import com.example.model.TimeWindow
import com.example.model.UserProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID

class TazkiyahRepository(
    private val dao: TazkiyahDao
) {
    fun observeUserProfile(): Flow<UserProfile?> =
        dao.observeUserProfile().map { it?.toDomain() }

    fun observeMuhasabahEntries(): Flow<List<MuhasabahEntry>> =
        dao.observeMuhasabahEntries().map { list -> list.map { it.toDomain() } }

    fun observeSakinahSessions(): Flow<List<SakinahSession>> =
        dao.observeSakinahSessions().map { list -> list.map { it.toDomain() } }

    suspend fun ensureUserProfile(): Result<Unit> {
        return try {
            val existing = dao.getUserProfileOnce()
            if (existing == null) {
                val now = System.currentTimeMillis()
                dao.upsertUserProfile(
                    UserProfileEntity(
                        id = LOCAL_USER_ID,
                        displayName = DEFAULT_DISPLAY_NAME,
                        dailyGoalCount = 5L,
                        currentStreak = 0L,
                        longestStreak = 0L,
                        lastCheckInDate = "",
                        createdAtMillis = now,
                        updatedAtMillis = now
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateDisplayName(name: String): Result<Unit> {
        return try {
            val safeName = name.trim().take(80).ifBlank { DEFAULT_DISPLAY_NAME }
            val now = System.currentTimeMillis()
            val existing = dao.getUserProfileOnce()
            if (existing == null) {
                dao.upsertUserProfile(
                    UserProfileEntity(
                        id = LOCAL_USER_ID,
                        displayName = safeName,
                        dailyGoalCount = 5L,
                        currentStreak = 0L,
                        longestStreak = 0L,
                        lastCheckInDate = "",
                        createdAtMillis = now,
                        updatedAtMillis = now
                    )
                )
            } else {
                dao.upsertUserProfile(
                    existing.copy(
                        displayName = safeName,
                        updatedAtMillis = now
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateDailyGoal(dailyGoalCount: Long): Result<Unit> {
        return try {
            val safeGoal = dailyGoalCount.coerceIn(1L, 5L)
            val now = System.currentTimeMillis()
            val existing = dao.getUserProfileOnce()
            if (existing == null) {
                dao.upsertUserProfile(
                    UserProfileEntity(
                        id = LOCAL_USER_ID,
                        displayName = DEFAULT_DISPLAY_NAME,
                        dailyGoalCount = safeGoal,
                        currentStreak = 0L,
                        longestStreak = 0L,
                        lastCheckInDate = "",
                        createdAtMillis = now,
                        updatedAtMillis = now
                    )
                )
            } else {
                dao.upsertUserProfile(
                    existing.copy(
                        dailyGoalCount = safeGoal,
                        updatedAtMillis = now
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveMuhasabahEntry(
        existingEntryId: String?,
        dateKey: String,
        timeWindow: TimeWindow,
        qalbScore: Long,
        detectedAilment: HeartAilment,
        completedHabits: List<String>,
        triggerNote: String,
        reframingNote: String,
        gratitudeNote: String
    ): Result<Unit> {
        return try {
            val now = System.currentTimeMillis()
            val existing = if (!existingEntryId.isNullOrBlank()) {
                dao.getMuhasabahEntryById(existingEntryId)
            } else {
                null
            }
            val entryId = existing?.id ?: UUID.randomUUID().toString()
            val createdAt = existing?.createdAtMillis ?: now

            dao.upsertMuhasabahEntry(
                MuhasabahEntryEntity(
                    id = entryId,
                    dateKey = dateKey,
                    timeWindow = timeWindow.name,
                    qalbScore = qalbScore.coerceIn(1L, 5L),
                    detectedAilment = detectedAilment.name,
                    completedHabits = completedHabits.distinct().take(10),
                    triggerNote = triggerNote.trim().take(500),
                    reframingNote = reframingNote.trim().take(500),
                    gratitudeNote = gratitudeNote.trim().take(500),
                    createdAtMillis = createdAt,
                    updatedAtMillis = now
                )
            )

            updateStreakAfterCheckIn(dateKey, now)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun updateStreakAfterCheckIn(checkInDateKey: String, now: Long) {
        val existing = dao.getUserProfileOnce()
        if (existing == null) {
            dao.upsertUserProfile(
                UserProfileEntity(
                    id = LOCAL_USER_ID,
                    displayName = DEFAULT_DISPLAY_NAME,
                    dailyGoalCount = 5L,
                    currentStreak = 1L,
                    longestStreak = 1L,
                    lastCheckInDate = checkInDateKey,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )
            return
        }

        if (existing.lastCheckInDate == checkInDateKey) return

        val yesterdayKey = previousDateKey(checkInDateKey)
        val newStreak = if (existing.lastCheckInDate == yesterdayKey) {
            (existing.currentStreak + 1L).coerceAtMost(10000L)
        } else {
            1L
        }
        val newLongest = maxOf(existing.longestStreak, newStreak).coerceAtMost(10000L)

        dao.upsertUserProfile(
            existing.copy(
                currentStreak = newStreak,
                longestStreak = newLongest,
                lastCheckInDate = checkInDateKey,
                updatedAtMillis = now
            )
        )
    }

    suspend fun deleteMuhasabahEntry(entryId: String): Result<Unit> {
        return try {
            dao.deleteMuhasabahEntryById(entryId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordSakinahSession(
        protocolId: String,
        durationSeconds: Long,
        cyclesCompleted: Long,
        preCalmScore: Long,
        postCalmScore: Long
    ): Result<Unit> {
        return try {
            val now = System.currentTimeMillis()
            dao.insertSakinahSession(
                SakinahSessionEntity(
                    id = UUID.randomUUID().toString(),
                    protocolId = protocolId.trim().take(60).ifBlank { "LEPASKAN_CEMAS" },
                    durationSeconds = durationSeconds.coerceIn(5L, 3600L),
                    cyclesCompleted = cyclesCompleted.coerceIn(1L, 100L),
                    preCalmScore = preCalmScore.coerceIn(1L, 5L),
                    postCalmScore = postCalmScore.coerceIn(1L, 5L),
                    createdAtMillis = now
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        private const val LOCAL_USER_ID = "local_user"
        private const val DEFAULT_DISPLAY_NAME = "Sahabat Tazkiyah"

        fun todayDateKey(): String {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            return sdf.format(Calendar.getInstance().time)
        }

        fun previousDateKey(dateKey: String): String {
            return try {
                val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val parsed = sdf.parse(dateKey) ?: return ""
                val cal = Calendar.getInstance()
                cal.time = parsed
                cal.add(Calendar.DAY_OF_YEAR, -1)
                sdf.format(cal.time)
            } catch (_: Exception) {
                ""
            }
        }
    }
}
