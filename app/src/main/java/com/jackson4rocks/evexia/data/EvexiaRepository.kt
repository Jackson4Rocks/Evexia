package com.jackson4rocks.evexia.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.jackson4rocks.evexia.notifications.ReminderScheduler
import com.jackson4rocks.evexia.util.DateUtils
import com.jackson4rocks.evexia.util.FileStore
import com.jackson4rocks.evexia.util.ReviewRating
import com.jackson4rocks.evexia.util.afterReview
import com.jackson4rocks.evexia.widget.WidgetUpdater
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.time.LocalDate
import java.time.temporal.ChronoUnit

class EvexiaRepository(
    private val context: Context,
    private val database: AppDatabase,
) {
    private val subjectDao = database.subjects()
    private val taskDao = database.tasks()
    private val timetableDao = database.timetable()
    private val examDao = database.exams()
    private val noteDao = database.notes()
    private val flashcardDao = database.flashcards()
    private val libraryDao = database.library()
    private val focusSessionDao = database.focusSessions()
    private val attendanceDao = database.attendance()
    private val assessmentDao = database.assessments()

    val subjects: Flow<List<SubjectEntity>> = subjectDao.observeAll()
    val tasks: Flow<List<TaskEntity>> = taskDao.observeAll()
    val timetable: Flow<List<TimetableEntity>> = timetableDao.observeAll()
    val exams: Flow<List<ExamEntity>> = examDao.observeAll()
    val examPortions: Flow<List<ExamPortionEntity>> = examDao.observeAllPortions()
    val notes: Flow<List<NoteEntity>> = noteDao.observeAll()
    val flashcardSets: Flow<List<FlashcardSetEntity>> = flashcardDao.observeSets()
    val flashcards: Flow<List<FlashcardEntity>> = flashcardDao.observeAllCards()
    val library: Flow<List<LibraryItemEntity>> = libraryDao.observeAll()
    val recentLibrary: Flow<List<LibraryItemEntity>> = libraryDao.observeRecent()
    val focusSessions: Flow<List<FocusSessionEntity>> = focusSessionDao.observeAll()
    val attendanceRecords: Flow<List<AttendanceRecordEntity>> = attendanceDao.observeAll()
    val assessments: Flow<List<AssessmentEntity>> = assessmentDao.observeAll()

    fun subject(id: Long): Flow<SubjectEntity?> = subjectDao.observeById(id)
    fun subjectTasks(id: Long): Flow<List<TaskEntity>> = taskDao.observeBySubject(id)
    fun subjectNotes(id: Long): Flow<List<NoteEntity>> = noteDao.observeBySubject(id)
    fun subjectSets(id: Long): Flow<List<FlashcardSetEntity>> = flashcardDao.observeSetsBySubject(id)
    fun subjectLibrary(id: Long): Flow<List<LibraryItemEntity>> = libraryDao.observeBySubject(id)
    fun cards(setId: Long): Flow<List<FlashcardEntity>> = flashcardDao.observeCards(setId)
    fun flashcardSet(id: Long): Flow<FlashcardSetEntity?> = kotlinx.coroutines.flow.flow {
        emit(flashcardDao.getSet(id))
    }

    suspend fun subjectById(id: Long): SubjectEntity? = subjectDao.getById(id)
    suspend fun taskById(id: Long): TaskEntity? = taskDao.getById(id)
    suspend fun timetableById(id: Long): TimetableEntity? = timetableDao.getById(id)
    suspend fun noteById(id: Long): NoteEntity? = noteDao.getById(id)
    suspend fun flashcardSetById(id: Long): FlashcardSetEntity? = flashcardDao.getSet(id)
    suspend fun cardsForSet(setId: Long): List<FlashcardEntity> = flashcardDao.getCards(setId)
    suspend fun libraryItemById(id: Long): LibraryItemEntity? = libraryDao.getById(id)

    suspend fun saveSubject(subject: SubjectEntity): Long {
        val id = subjectDao.upsert(subject)
        WidgetUpdater.refresh(context)
        return if (subject.id == 0L) id else subject.id
    }

    suspend fun deleteSubject(id: Long) {
        subjectDao.deleteById(id)
        WidgetUpdater.refresh(context)
    }

    suspend fun saveTask(task: TaskEntity): Long {
        val id = taskDao.upsert(task)
        val taskId = if (task.id == 0L) id else task.id
        val saved = task.copy(id = taskId)
        if (saved.completed) {
            ReminderScheduler.cancel(context, taskId)
        } else {
            ReminderScheduler.schedule(context, saved)
        }
        WidgetUpdater.refresh(context)
        return taskId
    }

    suspend fun setTaskCompleted(id: Long, completed: Boolean): TaskEntity? {
        val task = taskDao.getById(id) ?: return null
        if (completed) {
            taskDao.markCompleted(id, System.currentTimeMillis())
            task.generatedForPortionId?.let { examDao.setPortionStatus(it, "COMPLETED", true) }
            ReminderScheduler.cancel(context, id)
            WidgetUpdater.refresh(context)
            if (task.recurrence != "NONE" && task.dueDate != null) {
                val next = DateUtils.nextOccurrence(LocalDate.ofEpochDay(task.dueDate), task.recurrence)
                val clone = task.copy(
                    id = 0,
                    completed = false,
                    completedAt = null,
                    dueDate = next.toEpochDay(),
                    createdAt = System.currentTimeMillis(),
                )
                val newId = taskDao.upsert(clone)
                ReminderScheduler.schedule(context, clone.copy(id = newId))
            }
        } else {
            val reopened = task.copy(completed = false, completedAt = null)
            taskDao.upsert(reopened)
            ReminderScheduler.schedule(context, reopened)
        }
        WidgetUpdater.refresh(context)
        return taskDao.getById(id)
    }

    suspend fun deleteTask(id: Long) {
        taskDao.deleteById(id)
        ReminderScheduler.cancel(context, id)
        WidgetUpdater.refresh(context)
    }

    suspend fun clearCompletedTasks() {
        taskDao.deleteCompleted()
        WidgetUpdater.refresh(context)
    }

    suspend fun saveTimetable(entry: TimetableEntity): Long {
        val id = timetableDao.upsert(entry)
        WidgetUpdater.refresh(context)
        return if (entry.id == 0L) id else entry.id
    }

    suspend fun deleteTimetable(id: Long) {
        timetableDao.deleteById(id)
        WidgetUpdater.refresh(context)
    }

    /** Saves an exam; portion lines are only stored when the exam is new. */
    suspend fun saveExam(exam: ExamEntity, initialPortions: List<String> = emptyList()): Long {
        val id = examDao.upsert(exam)
        val examId = if (exam.id == 0L) id else exam.id
        if (exam.id == 0L) {
            initialPortions.forEachIndexed { index, line ->
                val title = line.trim()
                if (title.isNotBlank()) {
                    examDao.upsertPortion(ExamPortionEntity(examId = examId, title = title, position = index))
                }
            }
        }
        return examId
    }

    suspend fun deleteExam(id: Long) {
        examDao.getPortionsFor(id).forEach { portion ->
            taskDao.getGeneratedForPortion(portion.id)?.let { task ->
                ReminderScheduler.cancel(context, task.id)
            }
        }
        examDao.deleteById(id)
    }

    suspend fun savePortion(portion: ExamPortionEntity): Long = examDao.upsertPortion(portion)

    suspend fun setPortionDone(id: Long, done: Boolean) {
        examDao.setPortionDone(id, done)
        taskDao.getGeneratedForPortion(id)?.let { task -> setTaskCompleted(task.id, done) }
    }

    suspend fun updatePortion(portion: ExamPortionEntity) {
        val updated = portion.copy(done = portion.status == "COMPLETED")
        examDao.upsertPortion(updated)
        taskDao.getGeneratedForPortion(portion.id)?.let { task ->
            setTaskCompleted(task.id, updated.done)
        }
    }

    suspend fun setPortionStatus(id: Long, status: String) {
        require(status in setOf("NOT_STARTED", "LEARNING", "COMPLETED")) {
            "Unsupported syllabus status."
        }
        val done = status == "COMPLETED"
        examDao.setPortionStatus(id, status, done)
        taskDao.getGeneratedForPortion(id)?.let { task -> setTaskCompleted(task.id, done) }
    }

    suspend fun createStudyTasksForExam(examId: Long): Int {
        val exam = examDao.getById(examId) ?: return 0
        val today = LocalDate.now()
        val examDate = LocalDate.ofEpochDay(exam.examDate)
        if (examDate.isBefore(today)) return 0
        val portions = examDao.getPortionsFor(examId)
            .filter { it.status != "COMPLETED" }
            .sortedWith(compareByDescending<ExamPortionEntity> { it.importance }.thenBy { it.position })
            .filter { taskDao.getGeneratedForPortion(it.id) == null }
        if (portions.isEmpty()) return 0
        val daysUntilExam = ChronoUnit.DAYS.between(today, examDate).coerceAtLeast(0)
        portions.forEachIndexed { index, portion ->
            val dayOffset = if (daysUntilExam <= 1L || portions.size == 1) {
                0L
            } else {
                index.toLong() * (daysUntilExam - 1) / (portions.size - 1)
            }
            saveTask(
                TaskEntity(
                    title = "Study: ${portion.title}",
                    description = "Preparation for ${exam.title}",
                    subjectId = exam.subjectId,
                    dueDate = today.plusDays(dayOffset).toEpochDay(),
                    priority = (portion.importance - 1).coerceIn(0, 2),
                    generatedForPortionId = portion.id,
                ),
            )
        }
        return portions.size
    }

    suspend fun deletePortion(id: Long) {
        taskDao.getGeneratedForPortion(id)?.let { task -> ReminderScheduler.cancel(context, task.id) }
        examDao.deletePortion(id)
    }

    suspend fun clearDonePortions(examId: Long) {
        examDao.getPortionsFor(examId).filter { it.status == "COMPLETED" }.forEach { portion ->
            taskDao.getGeneratedForPortion(portion.id)?.let { task ->
                ReminderScheduler.cancel(context, task.id)
            }
        }
        examDao.deleteDonePortions(examId)
    }

    suspend fun saveNote(note: NoteEntity): Long {
        val withUpdated = note.copy(updatedAt = System.currentTimeMillis())
        val id = noteDao.upsert(withUpdated)
        WidgetUpdater.refresh(context)
        return if (note.id == 0L) id else note.id
    }

    suspend fun deleteNote(id: Long) {
        noteDao.deleteById(id)
        WidgetUpdater.refresh(context)
    }

    suspend fun saveFlashcardSet(set: FlashcardSetEntity): Long {
        val id = flashcardDao.upsertSet(set)
        return if (set.id == 0L) id else set.id
    }

    suspend fun saveGeneratedFlashcardSet(
        title: String,
        subjectId: Long?,
        cards: List<Pair<String, String>>,
    ): Long = database.withTransaction {
        require(cards.isNotEmpty()) { "A flashcard set needs at least one card." }
        val set = FlashcardSetEntity(
            title = title.trim().take(70).ifBlank { "AI study deck" },
            description = "AI-generated study cards",
            subjectId = subjectId,
        )
        val setId = flashcardDao.upsertSet(set)
        cards.forEachIndexed { index, (question, answer) ->
            flashcardDao.upsertCard(
                FlashcardEntity(
                    setId = setId,
                    question = question.trim().take(500),
                    answer = answer.trim().take(1_000),
                    position = index,
                ),
            )
        }
        setId
    }

    suspend fun deleteFlashcardSet(id: Long) {
        flashcardDao.deleteSet(id)
    }

    suspend fun saveFlashcard(card: FlashcardEntity): Long {
        val id = flashcardDao.upsertCard(card)
        return if (card.id == 0L) id else card.id
    }

    suspend fun reviewFlashcard(id: Long, rating: ReviewRating) {
        val card = flashcardDao.getCard(id) ?: return
        flashcardDao.upsertCard(card.afterReview(rating, System.currentTimeMillis()))
    }

    suspend fun deleteFlashcard(id: Long) {
        flashcardDao.deleteCard(id)
    }

    suspend fun importLibraryFile(uri: Uri, subjectId: Long?): Long? {
        val original = FileStore.displayName(context, uri)
        val mime = FileStore.mimeType(context, uri)
        val size = FileStore.sizeOf(context, uri)
        val file = FileStore.importDocument(context, uri) ?: return null
        val id = libraryDao.upsert(
            LibraryItemEntity(
                title = original,
                kind = LibraryItemEntity.KIND_FILE,
                location = file.absolutePath,
                mimeType = if (mime.isBlank()) "application/octet-stream" else mime,
                sizeBytes = if (size > 0) size else file.length(),
                subjectId = subjectId,
            ),
        )
        WidgetUpdater.refresh(context)
        return id
    }

    suspend fun addGeneratedPdf(file: File, subjectId: Long? = null, title: String? = null): Long {
        val id = libraryDao.upsert(
            LibraryItemEntity(
                title = title ?: file.name,
                kind = LibraryItemEntity.KIND_FILE,
                location = file.absolutePath,
                mimeType = "application/pdf",
                sizeBytes = file.length(),
                subjectId = subjectId,
            ),
        )
        WidgetUpdater.refresh(context)
        return id
    }

    suspend fun addBookmark(title: String, url: String, subjectId: Long?): Long {
        val id = libraryDao.upsert(
            LibraryItemEntity(
                title = title.ifBlank { url.hostLabel() },
                kind = LibraryItemEntity.KIND_BOOKMARK,
                location = url,
                mimeType = "text/uri-list",
                subjectId = subjectId,
            ),
        )
        WidgetUpdater.refresh(context)
        return id
    }

    suspend fun touchLibrary(id: Long) {
        libraryDao.touch(id, System.currentTimeMillis())
    }

    suspend fun moveLibraryItem(id: Long, subjectId: Long?) {
        libraryDao.moveToSubject(id, subjectId)
    }

    suspend fun deleteLibraryItem(id: Long) {
        val item = libraryDao.getById(id)
        libraryDao.deleteById(id)
        if (item != null && item.kind == LibraryItemEntity.KIND_FILE) {
            FileStore.deleteFile(item.location)
        }
        WidgetUpdater.refresh(context)
    }

    suspend fun clearRecentlyOpened() {
        libraryDao.clearHistory()
    }

    suspend fun startFocusSession(
        plannedMinutes: Int,
        breakMinutes: Int,
        subjectId: Long?,
        taskId: Long?,
    ): Long = database.withTransaction {
        focusSessionDao.getActive()?.id ?: focusSessionDao.upsert(
            FocusSessionEntity(
                subjectId = subjectId,
                taskId = taskId,
                startedAt = System.currentTimeMillis(),
                plannedMinutes = plannedMinutes.coerceIn(1, 240),
                breakMinutes = breakMinutes.coerceIn(0, 60),
            ),
        )
    }

    suspend fun finishFocusSession(id: Long): Boolean {
        val session = focusSessionDao.getById(id) ?: return false
        if (session.endedAt != null) return session.completed
        val finishedAt = System.currentTimeMillis()
        val completed = finishedAt - session.startedAt >= session.plannedMinutes * 60_000L
        focusSessionDao.finish(id, finishedAt, completed)
        return completed
    }

    suspend fun recordAttendance(subjectId: Long, date: Long, attended: Boolean) {
        val existing = attendanceDao.getForDate(subjectId, date)
        attendanceDao.upsert(
            existing?.copy(attended = attended)
                ?: AttendanceRecordEntity(subjectId = subjectId, dateEpochDay = date, attended = attended),
        )
    }

    suspend fun saveAssessment(assessment: AssessmentEntity) {
        require(assessment.maxScore > 0 && assessment.score in 0.0..assessment.maxScore) {
            "Enter a score between zero and the maximum score."
        }
        assessmentDao.upsert(assessment)
    }

    suspend fun deleteAssessment(id: Long) {
        assessmentDao.delete(id)
    }

    suspend fun deleteAttendanceRecord(id: Long) {
        attendanceDao.delete(id)
    }

    suspend fun rescheduleReminders(enabled: Boolean) {
        if (!enabled) {
            ReminderScheduler.cancelAll(context)
            return
        }
        taskDao.getPending().forEach { ReminderScheduler.schedule(context, it) }
    }

    private fun String.hostLabel(): String =
        runCatching { Uri.parse(this).host?.removePrefix("www.").orEmpty() }
            .getOrDefault("")
            .ifBlank { "Saved link" }
}
