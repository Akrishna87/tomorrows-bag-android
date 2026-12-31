package com.akrishna87.tomorrowsbag

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.akrishna87.tomorrowsbag.data.db.AppDatabase
import com.akrishna87.tomorrowsbag.data.db.DefaultSubjects
import com.akrishna87.tomorrowsbag.data.prefs.ProfilePrefs
import com.akrishna87.tomorrowsbag.data.repository.TomorrowsBagRepository
import com.akrishna87.tomorrowsbag.ui.TomorrowsBagViewModel
import com.akrishna87.tomorrowsbag.ui.UiState
import com.akrishna87.tomorrowsbag.util.Dates
import java.time.LocalDate
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class TomorrowsBagViewModelTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    private val repository = TomorrowsBagRepository(db)
    private var today = LocalDate.of(2027, 1, 3) // a Sunday, so tomorrow is Monday
    private lateinit var viewModel: TomorrowsBagViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        viewModel = TomorrowsBagViewModel(repository, ProfilePrefs(context)) { today }
        runBlocking {
            repository.addSubject("Math", "🔢", 0)
            repository.addSubject("Art", "🎨", 1)
        }
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun awaitState(condition: (UiState) -> Boolean = { true }): UiState = runBlocking {
        withTimeout(10_000) { viewModel.uiState.first { it.loaded && condition(it) } }
    }

    private fun planMondayMath(): String {
        val math = awaitState { it.subjects.size == 2 }.subjects.first().id
        viewModel.toggleWeeklyPlanSubject(Calendar.MONDAY, math, currentlyOn = false)
        return math
    }

    @Test
    fun weeklyPlanIsSuggestedForTomorrow() {
        val math = planMondayMath()
        val state = awaitState { it.weeklyPlan.isNotEmpty() }
        assertEquals(setOf(math), viewModel.selectedSubjectIds(state))
    }

    @Test
    fun holidayTomorrowOverridesTheSuggestion() {
        planMondayMath()
        viewModel.addSchoolHoliday("2027-01-04", "Closed")
        val state = awaitState { it.weeklyPlan.isNotEmpty() && it.schoolHolidays.isNotEmpty() }
        assertEquals(emptySet<String>(), viewModel.selectedSubjectIds(state))
    }

    @Test
    fun afterMidnightThePlanIsSavedForTheNewTomorrow() {
        val math = awaitState { it.subjects.size == 2 }.subjects.first().id
        viewModel.toggleDraftSubject(awaitState(), math)
        viewModel.saveTomorrowPlan(awaitState())
        awaitState { it.tomorrowPackedSubjectIds == listOf(math) }

        today = today.plusDays(1)
        viewModel.refreshDate()
        val nextDay = awaitState { it.today == today && it.history.isNotEmpty() }
        assertNull(nextDay.tomorrowPackedSubjectIds)
        assertEquals("2027-01-04", nextDay.history.single().dateKey)
        assertEquals(emptySet<String>(), viewModel.selectedSubjectIds(nextDay))

        viewModel.saveTomorrowPlan(nextDay)
        awaitState { it.tomorrowPackedSubjectIds != null }
        val keys = runBlocking { repository.observeAllDailyPlansDesc().first().map { it.dateKey } }
        assertEquals(listOf("2027-01-05", "2027-01-04"), keys)
    }

    @Test
    fun removedSubjectIsNotSaved() {
        val math = awaitState { it.subjects.size == 2 }.subjects.first()
        viewModel.toggleDraftSubject(awaitState(), math.id)
        viewModel.removeSubject(math)
        viewModel.saveTomorrowPlan(awaitState { it.subjects.size == 1 })
        assertEquals(emptyList<String>(), awaitState { it.tomorrowPackedSubjectIds != null }.tomorrowPackedSubjectIds)
    }

    @Test
    fun newDatabaseStartsWithTheDefaultSubjects() = runBlocking {
        val subjects = AppDatabase.getInstance(context).subjectDao().observeAll().first()
        assertEquals(DefaultSubjects.seed, subjects)
    }

    @Test
    fun onlyRealPaddedDatesAreValidKeys() {
        assertTrue(Dates.isValidKey("2027-01-05"))
        assertFalse(Dates.isValidKey("2027-1-5"))
        assertFalse(Dates.isValidKey("2027-02-30"))
    }
}
