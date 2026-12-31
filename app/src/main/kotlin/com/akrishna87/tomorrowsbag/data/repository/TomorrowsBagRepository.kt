package com.akrishna87.tomorrowsbag.data.repository

import androidx.room.withTransaction
import com.akrishna87.tomorrowsbag.data.db.AppDatabase
import com.akrishna87.tomorrowsbag.data.db.DailyPlanEntity
import com.akrishna87.tomorrowsbag.data.db.SchoolHolidayEntity
import com.akrishna87.tomorrowsbag.data.db.SubjectEntity
import com.akrishna87.tomorrowsbag.data.db.WeeklyPlanEntity
import java.util.UUID
import kotlinx.coroutines.flow.Flow

class TomorrowsBagRepository(private val database: AppDatabase) {
    private val subjectDao = database.subjectDao()
    private val weeklyPlanDao = database.weeklyPlanDao()
    private val dailyPlanDao = database.dailyPlanDao()
    private val packedSubjectDao = database.packedSubjectDao()
    private val schoolHolidayDao = database.schoolHolidayDao()

    fun observeSubjects(): Flow<List<SubjectEntity>> = subjectDao.observeAll()

    fun observeWeeklyPlan(): Flow<List<WeeklyPlanEntity>> = weeklyPlanDao.observeAll()

    fun observeDailyPlan(dateKey: String): Flow<DailyPlanEntity?> = dailyPlanDao.observeForDate(dateKey)

    fun observeAllDailyPlansDesc(): Flow<List<DailyPlanEntity>> = dailyPlanDao.observeAllDesc()

    fun observePackedSubjects(dateKey: String) = packedSubjectDao.observeForDate(dateKey)

    fun observeAllPackedSubjects() = packedSubjectDao.observeAll()

    fun observeSchoolHolidays(): Flow<List<SchoolHolidayEntity>> = schoolHolidayDao.observeAll()

    suspend fun saveDailyPlan(dateKey: String, subjectIds: List<String>, note: String) {
        database.withTransaction {
            dailyPlanDao.upsert(DailyPlanEntity(dateKey, note, System.currentTimeMillis()))
            packedSubjectDao.replaceForDate(dateKey, subjectIds)
        }
    }

    suspend fun addSubject(name: String, emoji: String, sortOrder: Int) {
        subjectDao.upsert(SubjectEntity(id = UUID.randomUUID().toString(), name = name, emoji = emoji, sortOrder = sortOrder))
    }

    suspend fun renameSubject(subject: SubjectEntity, name: String, emoji: String) {
        subjectDao.update(subject.copy(name = name, emoji = emoji))
    }

    suspend fun removeSubject(subject: SubjectEntity) {
        database.withTransaction {
            subjectDao.delete(subject)
            weeklyPlanDao.deleteForSubject(subject.id)
            packedSubjectDao.deleteForSubject(subject.id)
        }
    }

    suspend fun toggleWeeklyPlanSubject(dayOfWeek: Int, subjectId: String, currentlyOn: Boolean) {
        if (currentlyOn) {
            weeklyPlanDao.delete(WeeklyPlanEntity(dayOfWeek, subjectId))
        } else {
            weeklyPlanDao.insert(WeeklyPlanEntity(dayOfWeek, subjectId))
        }
    }

    suspend fun addSchoolHoliday(date: String, name: String) {
        schoolHolidayDao.insert(SchoolHolidayEntity(id = UUID.randomUUID().toString(), date = date, name = name))
    }

    suspend fun removeSchoolHoliday(holiday: SchoolHolidayEntity) {
        schoolHolidayDao.delete(holiday)
    }
}
