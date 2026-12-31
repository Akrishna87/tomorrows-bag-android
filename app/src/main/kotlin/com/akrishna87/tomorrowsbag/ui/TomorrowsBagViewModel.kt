package com.akrishna87.tomorrowsbag.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akrishna87.tomorrowsbag.data.db.DailyPlanEntity
import com.akrishna87.tomorrowsbag.data.db.PackedSubjectEntity
import com.akrishna87.tomorrowsbag.data.db.SchoolHolidayEntity
import com.akrishna87.tomorrowsbag.data.db.SubjectEntity
import com.akrishna87.tomorrowsbag.data.db.WeeklyPlanEntity
import com.akrishna87.tomorrowsbag.data.prefs.ProfilePrefs
import com.akrishna87.tomorrowsbag.data.repository.TomorrowsBagRepository
import com.akrishna87.tomorrowsbag.util.Dates
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HistoryEntry(
    val dateKey: String,
    val subjects: List<SubjectEntity>,
    val note: String
)

data class ProfileState(
    val kidName: String = "",
    val kidClass: String = "",
    val parentName: String = "",
    val schoolLocation: String = ""
)

data class UiState(
    /** False until the first database read finishes; the other fields are empty placeholders until then. */
    val loaded: Boolean = false,
    val today: LocalDate = Dates.today(),
    val subjects: List<SubjectEntity> = emptyList(),
    val weeklyPlan: Map<Int, List<String>> = emptyMap(),
    val schoolHolidays: List<SchoolHolidayEntity> = emptyList(),
    val tomorrowPackedSubjectIds: List<String>? = null,
    val tomorrowNote: String = "",
    val history: List<HistoryEntry> = emptyList()
) {
    val tomorrow: LocalDate get() = today.plusDays(1)
    val holidayTomorrow: SchoolHolidayEntity? get() = schoolHolidays.firstOrNull { it.date == Dates.key(tomorrow) }
}

class TomorrowsBagViewModel(
    private val repository: TomorrowsBagRepository,
    private val profilePrefs: ProfilePrefs,
    private val currentDate: () -> LocalDate = Dates::today
) : ViewModel() {

    private val today = MutableStateFlow(currentDate())

    private data class TomorrowData(
        val subjects: List<SubjectEntity>,
        val weeklyPlanRows: List<WeeklyPlanEntity>,
        val holidays: List<SchoolHolidayEntity>,
        val tomorrowPlan: DailyPlanEntity?,
        val tomorrowPacked: List<PackedSubjectEntity>
    )

    private data class HistoryData(
        val allPlans: List<DailyPlanEntity>,
        val allPacked: List<PackedSubjectEntity>
    )

    private fun tomorrowDataFlow(tomorrowKey: String) = combine(
        repository.observeSubjects(),
        repository.observeWeeklyPlan(),
        repository.observeSchoolHolidays(),
        repository.observeDailyPlan(tomorrowKey),
        repository.observePackedSubjects(tomorrowKey)
    ) { subjects, weeklyPlanRows, holidays, tomorrowPlan, tomorrowPacked ->
        TomorrowData(subjects, weeklyPlanRows, holidays, tomorrowPlan, tomorrowPacked)
    }

    private val historyDataFlow = combine(
        repository.observeAllDailyPlansDesc(),
        repository.observeAllPackedSubjects()
    ) { allPlans, allPacked -> HistoryData(allPlans, allPacked) }

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<UiState> = today.flatMapLatest { uiStateFor(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState())

    private fun uiStateFor(today: LocalDate): Flow<UiState> = combine(
        tomorrowDataFlow(Dates.key(today.plusDays(1))),
        historyDataFlow
    ) { tomorrow, historyData ->
        val subjectsById = tomorrow.subjects.associateBy { it.id }
        val weeklyPlan = tomorrow.weeklyPlanRows.groupBy({ it.dayOfWeek }, { it.subjectId })
        val packedByDate = historyData.allPacked.groupBy({ it.dateKey }, { it.subjectId })
        val history = historyData.allPlans
            .filter { it.dateKey <= Dates.key(today) }
            .map { plan ->
                val ids = packedByDate[plan.dateKey].orEmpty()
                HistoryEntry(plan.dateKey, ids.mapNotNull { subjectsById[it] }, plan.note)
            }

        UiState(
            loaded = true,
            today = today,
            subjects = tomorrow.subjects,
            weeklyPlan = weeklyPlan,
            schoolHolidays = tomorrow.holidays,
            tomorrowPackedSubjectIds = if (tomorrow.tomorrowPlan == null) null else tomorrow.tomorrowPacked.map { it.subjectId },
            tomorrowNote = tomorrow.tomorrowPlan?.note.orEmpty(),
            history = history
        )
    }

    private val _profile = MutableStateFlow(
        ProfileState(
            kidName = profilePrefs.kidName,
            kidClass = profilePrefs.kidClass,
            parentName = profilePrefs.parentName,
            schoolLocation = profilePrefs.schoolLocation
        )
    )
    val profile: StateFlow<ProfileState> = _profile.asStateFlow()

    // Draft selection for tomorrow, held only in memory until "All Packed!" is
    // tapped. Null means "not touched yet": show the saved or suggested state.
    var draftSelection by mutableStateOf<Set<String>?>(null)
        private set
    var draftNote by mutableStateOf<String?>(null)
        private set
    var isEditingSavedPlan by mutableStateOf(false)
        private set

    /** Moves on to the new day if the date changed, dropping any draft made for the old one. */
    fun refreshDate() {
        val now = currentDate()
        if (now == today.value) return
        today.value = now
        draftSelection = null
        draftNote = null
        isEditingSavedPlan = false
    }

    /** What the kid's grid shows as picked: the draft, else the saved plan, else the usual weekly plan. */
    fun selectedSubjectIds(state: UiState): Set<String> =
        draftSelection
            ?: state.tomorrowPackedSubjectIds?.toSet()
            ?: state.weeklyPlan[Dates.calendarDayOfWeek(state.tomorrow)]
                ?.takeIf { state.holidayTomorrow == null }
                ?.toSet()
            ?: emptySet()

    fun toggleDraftSubject(state: UiState, subjectId: String) {
        val current = selectedSubjectIds(state)
        draftSelection = if (subjectId in current) current - subjectId else current + subjectId
    }

    fun updateDraftNote(note: String) {
        draftNote = note
    }

    fun saveTomorrowPlan(state: UiState) {
        val selected = selectedSubjectIds(state)
        // A subject may have been removed in Parent mode after it was picked here.
        val selection = state.subjects.map { it.id }.filter { it in selected }
        val note = draftNote ?: state.tomorrowNote
        viewModelScope.launch {
            repository.saveDailyPlan(Dates.key(state.tomorrow), selection, note)
        }
        isEditingSavedPlan = false
    }

    fun startEditingSavedPlan(state: UiState) {
        draftSelection = state.tomorrowPackedSubjectIds?.toSet() ?: emptySet()
        draftNote = state.tomorrowNote
        isEditingSavedPlan = true
    }

    fun updateProfile(
        kidName: String = _profile.value.kidName,
        kidClass: String = _profile.value.kidClass,
        parentName: String = _profile.value.parentName,
        schoolLocation: String = _profile.value.schoolLocation
    ) {
        profilePrefs.kidName = kidName
        profilePrefs.kidClass = kidClass
        profilePrefs.parentName = parentName
        profilePrefs.schoolLocation = schoolLocation
        _profile.value = ProfileState(kidName, kidClass, parentName, schoolLocation)
    }

    fun addSubject(name: String, emoji: String) {
        val nextOrder = (uiState.value.subjects.maxOfOrNull { it.sortOrder } ?: -1) + 1
        viewModelScope.launch { repository.addSubject(name, emoji, nextOrder) }
    }

    fun renameSubject(subject: SubjectEntity, name: String, emoji: String) {
        viewModelScope.launch { repository.renameSubject(subject, name, emoji) }
    }

    fun removeSubject(subject: SubjectEntity) {
        viewModelScope.launch { repository.removeSubject(subject) }
    }

    fun toggleWeeklyPlanSubject(dayOfWeek: Int, subjectId: String, currentlyOn: Boolean) {
        viewModelScope.launch { repository.toggleWeeklyPlanSubject(dayOfWeek, subjectId, currentlyOn) }
    }

    fun addSchoolHoliday(date: String, name: String) {
        viewModelScope.launch { repository.addSchoolHoliday(date, name) }
    }

    fun removeSchoolHoliday(holiday: SchoolHolidayEntity) {
        viewModelScope.launch { repository.removeSchoolHoliday(holiday) }
    }
}
