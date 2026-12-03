package com.jackson4rocks.evexia.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.ColumnInfo

@Entity(tableName = "subjects")
data class SubjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: Long = 0xFFD8FF63,
    val icon: String = "book",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = ExamPortionEntity::class,
            parentColumns = ["id"],
            childColumns = ["generatedForPortionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("subjectId"), Index("dueDate"), Index("generatedForPortionId")],
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val subjectId: Long? = null,
    val dueDate: Long? = null,
    val dueMinutes: Int? = null,
    val priority: Int = 1,
    val completed: Boolean = false,
    val recurrence: String = "NONE",
    val reminderMinutes: Int? = 30,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
    val generatedForPortionId: Long? = null,
)

@Entity(
    tableName = "timetable",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("subjectId"), Index("dayOfWeek")],
)
data class TimetableEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val subjectId: Long? = null,
    val dayOfWeek: Int = 1,
    val startMinutes: Int = 9 * 60,
    val endMinutes: Int = 10 * 60,
    val location: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "exams",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("subjectId"), Index("examDate")],
)
data class ExamEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val subjectId: Long? = null,
    val examDate: Long,
    val startMinutes: Int = 9 * 60,
    val endMinutes: Int? = null,
    val location: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "exam_portions",
    foreignKeys = [
        ForeignKey(
            entity = ExamEntity::class,
            parentColumns = ["id"],
            childColumns = ["examId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["noteId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = FlashcardSetEntity::class,
            parentColumns = ["id"],
            childColumns = ["flashcardSetId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("examId"), Index("noteId"), Index("flashcardSetId")],
)
data class ExamPortionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val examId: Long,
    val title: String,
    val done: Boolean = false,
    val position: Int = 0,
    @ColumnInfo(defaultValue = "1") val importance: Int = 1,
    @ColumnInfo(defaultValue = "'NOT_STARTED'") val status: String = "NOT_STARTED",
    val noteId: Long? = null,
    val flashcardSetId: Long? = null,
)

@Entity(
    tableName = "notes",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("subjectId")],
)
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
    val subjectId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "flashcard_sets",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("subjectId")],
)
data class FlashcardSetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val subjectId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "flashcards",
    foreignKeys = [
        ForeignKey(
            entity = FlashcardSetEntity::class,
            parentColumns = ["id"],
            childColumns = ["setId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("setId")],
)
data class FlashcardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val setId: Long,
    val question: String,
    val answer: String,
    val position: Int = 0,
    val nextReviewAt: Long? = null,
    @ColumnInfo(defaultValue = "0") val intervalDays: Int = 0,
    @ColumnInfo(defaultValue = "2.5") val easeFactor: Double = 2.5,
    @ColumnInfo(defaultValue = "0") val repetitions: Int = 0,
    val lastReviewedAt: Long? = null,
)

@Entity(
    tableName = "library",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("subjectId")],
)
data class LibraryItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val kind: String = KIND_FILE,
    val location: String,
    val mimeType: String = "",
    val sizeBytes: Long = 0,
    val subjectId: Long? = null,
    val addedAt: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long? = null,
) {
    companion object {
        const val KIND_FILE = "FILE"
        const val KIND_BOOKMARK = "BOOKMARK"
    }
}

@Entity(
    tableName = "focus_sessions",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("subjectId"), Index("taskId"), Index("startedAt")],
)
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long? = null,
    val taskId: Long? = null,
    val startedAt: Long,
    val endedAt: Long? = null,
    val plannedMinutes: Int,
    val breakMinutes: Int = 5,
    @ColumnInfo(defaultValue = "0") val completed: Boolean = false,
    val mode: String = "POMODORO",
)

@Entity(
    tableName = "attendance_records",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("subjectId"),
        Index(value = ["subjectId", "dateEpochDay"], unique = true),
    ],
)
data class AttendanceRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long,
    val dateEpochDay: Long,
    @ColumnInfo(defaultValue = "1") val attended: Boolean = true,
    val note: String = "",
)

@Entity(
    tableName = "assessments",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("subjectId"), Index("assessmentDate")],
)
data class AssessmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long,
    val title: String,
    val assessmentDate: Long,
    val score: Double,
    val maxScore: Double,
    val note: String = "",
)
