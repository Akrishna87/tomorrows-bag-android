package com.akrishna87.tomorrowsbag.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SubjectEntity::class,
        WeeklyPlanEntity::class,
        DailyPlanEntity::class,
        PackedSubjectEntity::class,
        SchoolHolidayEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun subjectDao(): SubjectDao
    abstract fun weeklyPlanDao(): WeeklyPlanDao
    abstract fun dailyPlanDao(): DailyPlanDao
    abstract fun packedSubjectDao(): PackedSubjectDao
    abstract fun schoolHolidayDao(): SchoolHolidayDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: build(context).also { INSTANCE = it }
            }
        }

        private fun build(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "tomorrows-bag.db"
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        // Runs inside the transaction that creates the tables, so the
                        // app can't be killed in between and end up with no subjects.
                        DefaultSubjects.seed.forEach {
                            db.execSQL(
                                "INSERT INTO subjects (id, name, emoji, sortOrder) VALUES (?, ?, ?, ?)",
                                arrayOf<Any>(it.id, it.name, it.emoji, it.sortOrder)
                            )
                        }
                    }
                })
                .build()
        }
    }
}
