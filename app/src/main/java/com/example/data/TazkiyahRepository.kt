package com.example.data

import android.content.Context
import com.example.R
import com.example.model.HeartAilment
import com.example.model.MuhasabahEntry
import com.example.model.SakinahSession
import com.example.model.TimeWindow
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class TazkiyahRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google sebelum mengakses Firestore.")
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "UID pengguna tidak sesuai." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeMuhasabahEntries(userId: String): Flow<List<MuhasabahEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "UID pengguna tidak sesuai." }
        val path = "users/$uid/muhasabah_entries"
        emitAll(
            db.collection("users").document(uid)
                .collection("muhasabah_entries")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MuhasabahEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeSakinahSessions(userId: String): Flow<List<SakinahSession>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "UID pengguna tidak sesuai." }
        val path = "users/$uid/sakinah_sessions"
        emitAll(
            db.collection("users").document(uid)
                .collection("sakinah_sessions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SakinahSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(userId: String, displayName: String): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Sesi pengguna berubah; menolak penulisan lintas pengguna." }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val safeName = displayName.trim().take(80).ifBlank { "Sahabat Tazkiyah" }
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "dailyGoalCount" to 5L,
                    "currentStreak" to 0L,
                    "longestStreak" to 0L,
                    "lastCheckInDate" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateDailyGoal(userId: String, dailyGoalCount: Long): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Sesi pengguna berubah." }
            val safeGoal = dailyGoalCount.coerceIn(1L, 10L)
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "dailyGoalCount" to safeGoal,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveMuhasabahEntry(
        userId: String,
        existingEntryId: String?,
        dateKey: String,
        timeWindow: TimeWindow,
        qalbScore: Long,
        detectedAilment: HeartAilment,
        completedHabits: List<String>,
        triggerNote: String,
        reframingNote: String,
        gratitudeNote: String,
        fallbackDisplayName: String
    ): Result<Unit> {
        val isUpdate = !existingEntryId.isNullOrBlank()
        var docPath = "users/$userId/muhasabah_entries"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Sesi pengguna berubah; menolak penulisan lintas pengguna." }
            require(DATE_KEY_REGEX.matches(dateKey)) { "Format tanggal harus YYYY-MM-DD." }

            val safeScore = qalbScore.coerceIn(1L, 5L)
            val safeHabits = completedHabits.distinct().take(10)
            val safeTrigger = triggerNote.trim().take(500)
            val safeReframing = reframingNote.trim().take(500)
            val safeGratitude = gratitudeNote.trim().take(500)

            val collectionRef = db.collection("users").document(uid).collection("muhasabah_entries")
            val docRef = if (isUpdate && existingEntryId != null) {
                collectionRef.document(existingEntryId)
            } else {
                collectionRef.document()
            }
            docPath = docRef.path

            if (isUpdate) {
                docRef.update(
                    mapOf(
                        "dateKey" to dateKey,
                        "timeWindow" to timeWindow.name,
                        "qalbScore" to safeScore,
                        "detectedAilment" to detectedAilment.name,
                        "completedHabits" to safeHabits,
                        "triggerNote" to safeTrigger,
                        "reframingNote" to safeReframing,
                        "gratitudeNote" to safeGratitude,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "dateKey" to dateKey,
                        "timeWindow" to timeWindow.name,
                        "qalbScore" to safeScore,
                        "detectedAilment" to detectedAilment.name,
                        "completedHabits" to safeHabits,
                        "triggerNote" to safeTrigger,
                        "reframingNote" to safeReframing,
                        "gratitudeNote" to safeGratitude,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            updateStreakAfterCheckIn(uid, dateKey, fallbackDisplayName)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (isUpdate) OperationType.UPDATE else OperationType.CREATE,
                docPath
            )
            Result.failure(e)
        }
    }

    private suspend fun updateStreakAfterCheckIn(
        uid: String,
        checkInDateKey: String,
        fallbackDisplayName: String
    ) {
        val userRef = db.collection("users").document(uid)
        val snapshot = userRef.get().await()
        if (!snapshot.exists()) {
            val safeName = fallbackDisplayName.trim().take(80).ifBlank { "Sahabat Tazkiyah" }
            userRef.set(
                mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "dailyGoalCount" to 5L,
                    "currentStreak" to 1L,
                    "longestStreak" to 1L,
                    "lastCheckInDate" to checkInDateKey,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            return
        }

        val lastDate = snapshot.getString("lastCheckInDate") ?: ""
        val currentStreak = snapshot.getLong("currentStreak") ?: 0L
        val longestStreak = snapshot.getLong("longestStreak") ?: 0L

        if (lastDate == checkInDateKey) return

        val yesterdayKey = previousDateKey(checkInDateKey)
        val newStreak = if (lastDate == yesterdayKey) {
            (currentStreak + 1L).coerceAtMost(10000L)
        } else {
            1L
        }
        val newLongest = maxOf(longestStreak, newStreak).coerceAtMost(10000L)

        userRef.update(
            mapOf(
                "currentStreak" to newStreak,
                "longestStreak" to newLongest,
                "lastCheckInDate" to checkInDateKey,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun deleteMuhasabahEntry(userId: String, entryId: String): Result<Unit> {
        var docPath = "users/$userId/muhasabah_entries/$entryId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Sesi pengguna berubah." }
            require(entryId.isNotBlank()) { "ID entri tidak valid." }
            val docRef = db.collection("users").document(uid)
                .collection("muhasabah_entries").document(entryId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordSakinahSession(
        userId: String,
        protocolId: String,
        durationSeconds: Long,
        cyclesCompleted: Long,
        preCalmScore: Long,
        postCalmScore: Long
    ): Result<Unit> {
        var docPath = "users/$userId/sakinah_sessions"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Sesi pengguna berubah." }
            val safeProtocol = protocolId.trim().take(60).ifBlank { "LEPASKAN_CEMAS" }
            val safeDuration = durationSeconds.coerceIn(5L, 3600L)
            val safeCycles = cyclesCompleted.coerceIn(1L, 100L)
            val safePre = preCalmScore.coerceIn(1L, 5L)
            val safePost = postCalmScore.coerceIn(1L, 5L)

            val docRef = db.collection("users").document(uid)
                .collection("sakinah_sessions").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "protocolId" to safeProtocol,
                    "durationSeconds" to safeDuration,
                    "cyclesCompleted" to safeCycles,
                    "preCalmScore" to safePre,
                    "postCalmScore" to safePost,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    companion object {
        private val DATE_KEY_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")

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
