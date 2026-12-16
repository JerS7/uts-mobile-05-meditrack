package com.example.meditrack.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.meditrack.data.MediTrackDatabase
import com.example.meditrack.data.demoMedicationRecords
import com.example.meditrack.data.toEntity
import com.example.meditrack.model.MedicationRecord
import com.example.meditrack.reminders.MedicationReminder
import com.example.meditrack.reminders.ReminderManager
import com.example.meditrack.ui.state.HistoryFilter
import com.example.meditrack.ui.state.RecordSummary
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

/** What the record list looks like to the UI: still loading, loaded, or failed to load. */
sealed interface RecordsState {
    data object Loading : RecordsState
    data class Loaded(val records: List<MedicationRecord>) : RecordsState
    data object Failed : RecordsState
}

/** One record for the detail page: still loading, found, or missing (for example deleted). */
sealed interface RecordDetailState {
    data object Loading : RecordDetailState
    data class Found(val record: MedicationRecord) : RecordDetailState
    data object NotFound : RecordDetailState
}

class MedicationViewModel(application: Application) : AndroidViewModel(application) {
    private val database = MediTrackDatabase.getInstance(application)
    private val dao = database.medicationDao()
    private val reload = MutableStateFlow(0)

    /** Newest day first, then most recently added. [retry] starts a new read after a failure. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val records: StateFlow<RecordsState> = reload
        .flatMapLatest {
            dao.observeRecords()
                .map<_, RecordsState> { rows -> RecordsState.Loaded(rows.map { it.toRecord() }) }
                .onStart { emit(RecordsState.Loading) }
                .catch { emit(RecordsState.Failed) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), RecordsState.Loading)

    /**
     * Search text, status, and date chosen on Riwayat. Kept here so they survive switching
     * pages. Compose state (not a StateFlow) so the search field never lags behind typing.
     */
    var historyFilter by mutableStateOf(HistoryFilter())
        private set

    fun updateHistoryFilter(filter: HistoryFilter) {
        historyFilter = filter
    }

    /**
     * Riwayat records, filtered by the database. Every filter change starts a new query and
     * flatMapLatest drops the old one. No Loading in between, so the list does not blink.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val history: StateFlow<RecordsState> = combine(reload, snapshotFlow { historyFilter }) { _, filter -> filter }
        .flatMapLatest { filter ->
            dao.observeFiltered(filter.searchText, filter.statusValue, filter.date)
                .map<_, RecordsState> { rows -> RecordsState.Loaded(rows.map { it.toRecord() }) }
                .catch { emit(RecordsState.Failed) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), RecordsState.Loading)

    /**
     * Dashboard counts from the database for one day, or for every record when [date] is
     * null. Room re-runs the query after every add, edit, or delete, so the numbers follow.
     */
    fun summary(date: String?): Flow<RecordSummary> = dao.observeCounts(date)
        .map { RecordSummary(total = it.total, taken = it.taken, missed = it.missed) }

    /** Daily reminders, used by the dashboard to show the next one. */
    val reminders: StateFlow<List<MedicationReminder>> = ReminderManager.get(application).reminders
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    fun retry() {
        reload.value++
    }

    suspend fun find(id: String): MedicationRecord? = dao.find(id)?.toRecord()

    /** Follows one record by ID, so the detail page shows changes saved from the form. */
    fun recordDetail(id: String): Flow<RecordDetailState> = dao.observeById(id)
        .map { row -> row?.let { RecordDetailState.Found(it.toRecord()) } ?: RecordDetailState.NotFound }
        .onStart { emit(RecordDetailState.Loading) }
        .catch { emit(RecordDetailState.NotFound) }

    suspend fun searchMedicines(query: String): List<String> = database.suggestions(query)

    // Writes survive activity recreation; the UI reports success only after they commit.

    /** Adds a new record or replaces the record with the same ID. */
    suspend fun save(record: MedicationRecord) {
        viewModelScope.async { dao.save(record.toEntity()) }.await()
    }

    suspend fun delete(id: String) {
        viewModelScope.async { dao.delete(id) }.await()
    }

    /** Adds the three UTS sample records for today. Repeated taps do not duplicate them. */
    suspend fun addDemoRecords() {
        viewModelScope.async { dao.insertMissing(demoMedicationRecords().map { it.toEntity() }) }.await()
    }

    private companion object {
        /** Keeps the database query alive across a rotation instead of restarting it. */
        const val STOP_TIMEOUT = 5_000L
    }
}
