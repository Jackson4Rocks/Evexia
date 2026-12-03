package com.jackson4rocks.evexia.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SubjectEntity::class,
        TaskEntity::class,
        TimetableEntity::class,
        ExamEntity::class,
        ExamPortionEntity::class,
        NoteEntity::class,
        FlashcardSetEntity::class,
        FlashcardEntity::class,
        LibraryItemEntity::class,
        FocusSessionEntity::class,
        AttendanceRecordEntity::class,
        AssessmentEntity::class,
    ],
    version = 5,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun subjects(): SubjectDao
    abstract fun tasks(): TaskDao
    abstract fun timetable(): TimetableDao
    abstract fun exams(): ExamDao
    abstract fun notes(): NoteDao
    abstract fun flashcards(): FlashcardDao
    abstract fun library(): LibraryDao
    abstract fun focusSessions(): FocusSessionDao
    abstract fun attendance(): AttendanceDao
    abstract fun assessments(): AssessmentDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "docflow.db",
                )
                    .addMigrations(*ALL_MIGRATIONS)
                    .build()
                    .also { instance = it }
            }

        /**
         * Version 2 adds the exam timetable (`exams`) and its portion checklist
         * (`exam_portions`). Existing tables are untouched.
         */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `exams` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`title` TEXT NOT NULL, `subjectId` INTEGER, `examDate` INTEGER NOT NULL, " +
                        "`startMinutes` INTEGER NOT NULL, `endMinutes` INTEGER, `location` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, FOREIGN KEY(`subjectId`) REFERENCES `subjects`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE SET NULL )",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_exams_subjectId` ON `exams` (`subjectId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_exams_examDate` ON `exams` (`examDate`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `exam_portions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`examId` INTEGER NOT NULL, `title` TEXT NOT NULL, `done` INTEGER NOT NULL, " +
                        "`position` INTEGER NOT NULL, FOREIGN KEY(`examId`) REFERENCES `exams`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_exam_portions_examId` ON `exam_portions` (`examId`)")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `flashcards` ADD COLUMN `nextReviewAt` INTEGER")
                db.execSQL("ALTER TABLE `flashcards` ADD COLUMN `intervalDays` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `flashcards` ADD COLUMN `easeFactor` REAL NOT NULL DEFAULT 2.5")
                db.execSQL("ALTER TABLE `flashcards` ADD COLUMN `repetitions` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `flashcards` ADD COLUMN `lastReviewedAt` INTEGER")

                db.execSQL("ALTER TABLE `exam_portions` ADD COLUMN `importance` INTEGER NOT NULL DEFAULT 1")
                db.execSQL(
                    "ALTER TABLE `exam_portions` ADD COLUMN `status` TEXT NOT NULL DEFAULT 'NOT_STARTED'",
                )
                db.execSQL("UPDATE `exam_portions` SET `status` = 'COMPLETED' WHERE `done` = 1")
                db.execSQL(
                    "ALTER TABLE `exam_portions` ADD COLUMN `noteId` INTEGER REFERENCES `notes`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE SET NULL",
                )
                db.execSQL(
                    "ALTER TABLE `exam_portions` ADD COLUMN `flashcardSetId` INTEGER " +
                        "REFERENCES `flashcard_sets`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_exam_portions_noteId` ON `exam_portions` (`noteId`)")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_exam_portions_flashcardSetId` " +
                        "ON `exam_portions` (`flashcardSetId`)",
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `tasks` ADD COLUMN `generatedForPortionId` INTEGER " +
                        "REFERENCES `exam_portions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_tasks_generatedForPortionId` " +
                        "ON `tasks` (`generatedForPortionId`)",
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `focus_sessions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`subjectId` INTEGER, `taskId` INTEGER, `startedAt` INTEGER NOT NULL, `endedAt` INTEGER, " +
                        "`plannedMinutes` INTEGER NOT NULL, `breakMinutes` INTEGER NOT NULL, " +
                        "`completed` INTEGER NOT NULL DEFAULT 0, `mode` TEXT NOT NULL, " +
                        "FOREIGN KEY(`subjectId`) REFERENCES `subjects`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL, " +
                        "FOREIGN KEY(`taskId`) REFERENCES `tasks`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_focus_sessions_subjectId` ON `focus_sessions` (`subjectId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_focus_sessions_taskId` ON `focus_sessions` (`taskId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_focus_sessions_startedAt` ON `focus_sessions` (`startedAt`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `attendance_records` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`subjectId` INTEGER NOT NULL, `dateEpochDay` INTEGER NOT NULL, " +
                        "`attended` INTEGER NOT NULL DEFAULT 1, `note` TEXT NOT NULL, " +
                        "FOREIGN KEY(`subjectId`) REFERENCES `subjects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_attendance_records_subjectId` ON `attendance_records` (`subjectId`)")
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_attendance_records_subjectId_dateEpochDay` " +
                        "ON `attendance_records` (`subjectId`, `dateEpochDay`)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `assessments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`subjectId` INTEGER NOT NULL, `title` TEXT NOT NULL, `assessmentDate` INTEGER NOT NULL, " +
                        "`score` REAL NOT NULL, `maxScore` REAL NOT NULL, `note` TEXT NOT NULL, " +
                        "FOREIGN KEY(`subjectId`) REFERENCES `subjects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_assessments_subjectId` ON `assessments` (`subjectId`)")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_assessments_assessmentDate` ON `assessments` (`assessmentDate`)",
                )
            }
        }

        val ALL_MIGRATIONS: Array<Migration> =
            arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
    }
}
