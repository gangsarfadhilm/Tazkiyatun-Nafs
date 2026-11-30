package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.TazkiyahRepository
import com.example.model.DAILY_HIKMAH_LIST
import com.example.model.DailyHikmah
import com.example.model.HeartAilment
import com.example.model.MuhasabahEntry
import com.example.model.SakinahProtocol
import com.example.model.SakinahSession
import com.example.model.TimeWindow
import com.example.model.UiState
import com.example.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

enum class AppTab {
    HOME,
    MUHASABAH,
    THERAPY,
    PROGRESS
}

internal fun defaultTimeWindow(): TimeWindow {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when {
        hour < 11 -> TimeWindow.PAGI
        hour < 17 -> TimeWindow.SIANG
        else -> TimeWindow.MALAM
    }
}

data class MuhasabahFormState(
    val editingEntryId: String? = null,
    val dateKey: String = TazkiyahRepository.todayDateKey(),
    val timeWindow: TimeWindow = defaultTimeWindow(),
    val qalbScore: Long = 3L,
    val detectedAilment: HeartAilment = HeartAilment.TENANG,
    val selectedHabits: Set<String> = emptySet(),
    val triggerNote: String = "",
    val reframingNote: String = "",
    val gratitudeNote: String = "",
    val isSaving: Boolean = false
)

class TazkiyahViewModel(
    private val repository: TazkiyahRepository,
    private val currentUserId: String,
    private val initialDisplayName: String
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(AppTab.HOME)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _formState = MutableStateFlow(MuhasabahFormState())
    val formState: StateFlow<MuhasabahFormState> = _formState.asStateFlow()

    private val _activeBreathingProtocol = MutableStateFlow<SakinahProtocol?>(null)
    val activeBreathingProtocol: StateFlow<SakinahProtocol?> = _activeBreathingProtocol.asStateFlow()

    private val _selectedDetailEntry = MutableStateFlow<MuhasabahEntry?>(null)
    val selectedDetailEntry: StateFlow<MuhasabahEntry?> = _selectedDetailEntry.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    val userProfileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreOrThrowCancellation(error)
            Log.w(TAG, "Error observing user profile", root)
            emit(UiState.Error(root.message ?: "Gagal memuat profil tazkiyah"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val entriesState: StateFlow<UiState<List<MuhasabahEntry>>> = repository.observeMuhasabahEntries(currentUserId)
        .map<List<MuhasabahEntry>, UiState<List<MuhasabahEntry>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreOrThrowCancellation(error)
            Log.w(TAG, "Error observing muhasabah entries", root)
            emit(UiState.Error(root.message ?: "Gagal memuat catatan muhasabah"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val sessionsState: StateFlow<UiState<List<SakinahSession>>> = repository.observeSakinahSessions(currentUserId)
        .map<List<SakinahSession>, UiState<List<SakinahSession>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreOrThrowCancellation(error)
            Log.w(TAG, "Error observing sakinah sessions", root)
            emit(UiState.Error(root.message ?: "Gagal memuat riwayat terapi sakinah"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val todayHikmah: DailyHikmah = DAILY_HIKMAH_LIST[
        Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % DAILY_HIKMAH_LIST.size
    ]

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId, initialDisplayName)
        }
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun openEntryDetail(entry: MuhasabahEntry) {
        _selectedDetailEntry.value = entry
    }

    fun closeEntryDetail() {
        _selectedDetailEntry.value = null
    }

    fun startNewMuhasabah() {
        _formState.value = MuhasabahFormState(
            dateKey = TazkiyahRepository.todayDateKey(),
            timeWindow = defaultTimeWindow()
        )
        _selectedTab.value = AppTab.MUHASABAH
    }

    fun editEntry(entry: MuhasabahEntry) {
        _selectedDetailEntry.value = null
        _formState.value = MuhasabahFormState(
            editingEntryId = entry.id,
            dateKey = entry.dateKey.ifBlank { TazkiyahRepository.todayDateKey() },
            timeWindow = entry.resolvedTimeWindow(),
            qalbScore = entry.qalbScore.coerceIn(1L, 5L),
            detectedAilment = entry.resolvedAilment(),
            selectedHabits = entry.completedHabits.toSet(),
            triggerNote = entry.triggerNote,
            reframingNote = entry.reframingNote,
            gratitudeNote = entry.gratitudeNote
        )
        _selectedTab.value = AppTab.MUHASABAH
    }

    fun updateTimeWindow(window: TimeWindow) {
        _formState.update { it.copy(timeWindow = window) }
    }

    fun updateQalbScore(score: Long) {
        _formState.update { it.copy(qalbScore = score.coerceIn(1L, 5L)) }
    }

    fun updateDetectedAilment(ailment: HeartAilment) {
        _formState.update { it.copy(detectedAilment = ailment) }
    }

    fun toggleHabit(habitId: String) {
        _formState.update { current ->
            val updated = if (habitId in current.selectedHabits) {
                current.selectedHabits - habitId
            } else {
                current.selectedHabits + habitId
            }
            current.copy(selectedHabits = updated)
        }
    }

    fun updateTriggerNote(note: String) {
        _formState.update { it.copy(triggerNote = note.take(500)) }
    }

    fun updateReframingNote(note: String) {
        _formState.update { it.copy(reframingNote = note.take(500)) }
    }

    fun updateGratitudeNote(note: String) {
        _formState.update { it.copy(gratitudeNote = note.take(500)) }
    }

    fun saveMuhasabah() {
        val current = _formState.value
        if (current.isSaving) return
        _formState.update { it.copy(isSaving = true) }

        viewModelScope.launch {
            val result = repository.saveMuhasabahEntry(
                userId = currentUserId,
                existingEntryId = current.editingEntryId,
                dateKey = current.dateKey,
                timeWindow = current.timeWindow,
                qalbScore = current.qalbScore,
                detectedAilment = current.detectedAilment,
                completedHabits = current.selectedHabits.toList(),
                triggerNote = current.triggerNote,
                reframingNote = current.reframingNote,
                gratitudeNote = current.gratitudeNote,
                fallbackDisplayName = initialDisplayName
            )
            _formState.update { it.copy(isSaving = false) }
            if (result.isSuccess) {
                val wasEdit = !current.editingEntryId.isNullOrBlank()
                _formState.value = MuhasabahFormState(
                    dateKey = TazkiyahRepository.todayDateKey(),
                    timeWindow = defaultTimeWindow()
                )
                _snackbarMessage.value = if (wasEdit) {
                    "Catatan muhasabah berhasil diperbarui."
                } else {
                    "Alhamdulillah, muhasabah hari ini tersimpan."
                }
                _selectedTab.value = AppTab.HOME
            } else {
                _snackbarMessage.value = "Gagal menyimpan muhasabah. Periksa koneksi Anda."
            }
        }
    }

    fun deleteEntry(entry: MuhasabahEntry) {
        _selectedDetailEntry.value = null
        viewModelScope.launch {
            val result = repository.deleteMuhasabahEntry(currentUserId, entry.id)
            _snackbarMessage.value = if (result.isSuccess) {
                "Catatan muhasabah dihapus."
            } else {
                "Gagal menghapus catatan."
            }
        }
    }

    fun startBreathingSession(protocol: SakinahProtocol) {
        _activeBreathingProtocol.value = protocol
    }

    fun closeBreathingSession() {
        _activeBreathingProtocol.value = null
    }

    fun completeBreathingSession(
        protocol: SakinahProtocol,
        durationSeconds: Long,
        cyclesCompleted: Long,
        preCalmScore: Long,
        postCalmScore: Long
    ) {
        viewModelScope.launch {
            val result = repository.recordSakinahSession(
                userId = currentUserId,
                protocolId = protocol.id,
                durationSeconds = durationSeconds,
                cyclesCompleted = cyclesCompleted,
                preCalmScore = preCalmScore,
                postCalmScore = postCalmScore
            )
            _activeBreathingProtocol.value = null
            _snackbarMessage.value = if (result.isSuccess) {
                "Sesi ${protocol.title} selesai dan tercatat."
            } else {
                "Sesi selesai, namun gagal sinkron ke cloud."
            }
        }
    }

    fun updateDailyGoal(newGoal: Long) {
        viewModelScope.launch {
            val result = repository.updateDailyGoal(currentUserId, newGoal)
            if (result.isFailure) {
                _snackbarMessage.value = "Gagal memperbarui target harian."
            }
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    private fun unwrapFirestoreOrThrowCancellation(error: Throwable): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        return firestoreError ?: error
    }

    private companion object {
        const val TAG = "TazkiyahVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
