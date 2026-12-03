package com.jackson4rocks.evexia.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jackson4rocks.evexia.data.AppDatabase
import com.jackson4rocks.evexia.data.AppPreferences
import com.jackson4rocks.evexia.data.AssessmentEntity
import com.jackson4rocks.evexia.data.AttendanceRecordEntity
import com.jackson4rocks.evexia.data.EvexiaRepository
import com.jackson4rocks.evexia.data.ExamEntity
import com.jackson4rocks.evexia.data.ExamPortionEntity
import com.jackson4rocks.evexia.data.FlashcardEntity
import com.jackson4rocks.evexia.data.FlashcardSetEntity
import com.jackson4rocks.evexia.data.FocusSessionEntity
import com.jackson4rocks.evexia.data.IdentityField
import com.jackson4rocks.evexia.data.LibraryItemEntity
import com.jackson4rocks.evexia.data.NoteEntity
import com.jackson4rocks.evexia.data.PreferencesRepository
import com.jackson4rocks.evexia.data.SubjectEntity
import com.jackson4rocks.evexia.data.TaskEntity
import com.jackson4rocks.evexia.data.TimetableEntity
import com.jackson4rocks.evexia.util.DocumentTools
import com.jackson4rocks.evexia.util.EvexiaBackup
import com.jackson4rocks.evexia.util.LauncherIconManager
import com.jackson4rocks.evexia.ui.FlowAiHistoryStore
import com.jackson4rocks.evexia.util.PdfCreationResult
import com.jackson4rocks.evexia.util.PdfPageSize
import com.jackson4rocks.evexia.util.ReviewRating
import com.jackson4rocks.evexia.util.ScanFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class AppUiState(
    val subjects: List<SubjectEntity> = emptyList(),
    val tasks: List<TaskEntity> = emptyList(),
    val timetable: List<TimetableEntity> = emptyList(),
    val exams: List<ExamEntity> = emptyList(),
    val examPortions: List<ExamPortionEntity> = emptyList(),
    val notes: List<NoteEntity> = emptyList(),
    val flashcardSets: List<FlashcardSetEntity> = emptyList(),
    val flashcards: List<FlashcardEntity> = emptyList(),
    val library: List<LibraryItemEntity> = emptyList(),
    val recentLibrary: List<LibraryItemEntity> = emptyList(),
    val focusSessions: List<FocusSessionEntity> = emptyList(),
    val attendanceRecords: List<AttendanceRecordEntity> = emptyList(),
    val assessments: List<AssessmentEntity> = emptyList(),
    val preferences: AppPreferences = AppPreferences(),
    val loading: Boolean = true,
) {
    fun subjectName(id: Long?): String? = subjects.firstOrNull { it.id == id }?.name
    fun subject(id: Long?): SubjectEntity? = subjects.firstOrNull { it.id == id }
    fun cardsFor(setId: Long): List<FlashcardEntity> = flashcards.filter { it.setId == setId }
    fun exam(id: Long?): ExamEntity? = exams.firstOrNull { it.id == id }
    fun portionsFor(examId: Long?): List<ExamPortionEntity> = examPortions.filter { it.examId == examId }
}

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.get(application)
    private val repository = EvexiaRepository(application, database)
    private val preferencesRepository = PreferencesRepository(application)
    private val aiHistoryStore = FlowAiHistoryStore(application)

    init {
        viewModelScope.launch { preferencesRepository.clearLegacyFlowAiSecrets() }
    }

    fun syncLauncherIconWhenBackgrounded(): Job = viewModelScope.launch {
        val preferences = preferencesRepository.preferences.first()
        LauncherIconManager.apply(getApplication(), preferences.accent, preferences.launcherIcon)
    }

    private data class CollectionData(
        val subjects: List<SubjectEntity>,
        val tasks: List<TaskEntity>,
        val timetable: List<TimetableEntity>,
        val notes: List<NoteEntity>,
        val sets: List<FlashcardSetEntity>,
    )

    private data class PersonalData(
        val cards: List<FlashcardEntity>,
        val library: List<LibraryItemEntity>,
        val recent: List<LibraryItemEntity>,
        val preferences: AppPreferences,
    )

    private data class ExamData(
        val exams: List<ExamEntity>,
        val portions: List<ExamPortionEntity>,
    )

    private data class ProductivityData(
        val focusSessions: List<FocusSessionEntity>,
        val attendance: List<AttendanceRecordEntity>,
        val assessments: List<AssessmentEntity>,
    )

    private val collectionFlow = combine(
        repository.subjects,
        repository.tasks,
        repository.timetable,
        repository.notes,
        repository.flashcardSets,
    ) { subjects, tasks, timetable, notes, sets ->
        CollectionData(subjects, tasks, timetable, notes, sets)
    }

    private val personalFlow = combine(
        repository.flashcards,
        repository.library,
        repository.recentLibrary,
        preferencesRepository.preferences,
    ) { cards, library, recent, preferences ->
        PersonalData(cards, library, recent, preferences)
    }

    private val examFlow = combine(
        repository.exams,
        repository.examPortions,
    ) { exams, portions ->
        ExamData(exams, portions)
    }

    private val productivityFlow = combine(
        repository.focusSessions,
        repository.attendanceRecords,
        repository.assessments,
    ) { focus, attendance, assessments ->
        ProductivityData(focus, attendance, assessments)
    }

    val state: StateFlow<AppUiState> = combine(
        collectionFlow,
        personalFlow,
        examFlow,
        productivityFlow,
    ) { collection, personal, exam, productivity ->
        AppUiState(
            subjects = collection.subjects,
            tasks = collection.tasks,
            timetable = collection.timetable,
            notes = collection.notes,
            flashcardSets = collection.sets,
            flashcards = personal.cards,
            library = personal.library,
            recentLibrary = personal.recent,
            preferences = personal.preferences,
            exams = exam.exams,
            examPortions = exam.portions,
            focusSessions = productivity.focusSessions,
            attendanceRecords = productivity.attendance,
            assessments = productivity.assessments,
            loading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppUiState())

    private val _nav = MutableStateFlow(NavState())
    val nav: StateFlow<NavState> = _nav

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 12)
    val messages = _messages.asSharedFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy

    fun notify(message: String) {
        _messages.tryEmit(message)
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    EvexiaBackup.export(
                        getApplication(),
                        uri,
                        database,
                        preferencesRepository,
                        aiHistoryStore,
                    )
                }
                notify("Evexia backup exported")
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (error: Exception) {
                notify(error.message ?: "Couldn't export the Evexia backup")
            }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    EvexiaBackup.import(
                        getApplication(),
                        uri,
                        database,
                        preferencesRepository,
                        aiHistoryStore,
                    )
                }
                notify("Evexia backup restored")
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (error: Exception) {
                notify(error.message ?: "Couldn't restore the Evexia backup")
            }
        }
    }

    fun navigate(screen: AppScreen) {
        _nav.update { current ->
            if (current.current == screen) current
            else current.copy(current = screen, stack = current.stack + current.current)
        }
    }

    fun goBack() {
        _nav.update { current ->
            if (current.stack.isEmpty()) {
                current.copy(current = AppScreen.Home, selectedRoot = AppScreen.Home)
            } else {
                current.copy(current = current.stack.last(), stack = current.stack.dropLast(1))
            }
        }
    }

    fun openRoot(screen: AppScreen) {
        if (!screen.isRoot) return
        _nav.update { NavState(current = screen, stack = emptyList(), selectedRoot = screen) }
    }

    fun openFromIntent(openTasks: Boolean, openTimetable: Boolean) {
        when {
            openTasks -> openRoot(AppScreen.Tasks)
            openTimetable -> openRoot(AppScreen.Timetable)
        }
    }

    private fun action(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (t: Throwable) {
                notify(t.message ?: "Something went wrong. Please try again.")
            }
        }
    }

    fun saveSubject(subject: SubjectEntity, onSaved: (Long) -> Unit = {}) = action {
        val id = repository.saveSubject(subject)
        onSaved(id)
        notify(if (subject.id == 0L) "Subject created" else "Subject updated")
    }

    fun deleteSubject(subjectId: Long, onDeleted: () -> Unit = {}) = action {
        repository.deleteSubject(subjectId)
        onDeleted()
        notify("Subject moved to the archive")
    }

    fun saveTask(task: TaskEntity, onSaved: (Long) -> Unit = {}) = action {
        val id = repository.saveTask(task)
        onSaved(id)
        notify(if (task.id == 0L) "Task added" else "Task updated")
    }

    fun setTaskCompleted(taskId: Long, completed: Boolean) = action {
        repository.setTaskCompleted(taskId, completed)
        if (completed) notify("Nicely done. One less thing.")
    }

    fun deleteTask(taskId: Long) = action {
        repository.deleteTask(taskId)
        notify("Task deleted")
    }

    fun saveTimetable(entry: TimetableEntity, onSaved: () -> Unit = {}) = action {
        repository.saveTimetable(entry)
        onSaved()
        notify(if (entry.id == 0L) "Class added to your week" else "Class updated")
    }

    fun deleteTimetable(id: Long) = action {
        repository.deleteTimetable(id)
        notify("Class removed")
    }

    fun saveExam(exam: ExamEntity, initialPortions: List<String> = emptyList(), onSaved: (Long) -> Unit = {}) = action {
        val id = repository.saveExam(exam, initialPortions)
        onSaved(id)
        notify(if (exam.id == 0L) "Exam scheduled" else "Exam updated")
    }

    fun deleteExam(id: Long) = action {
        repository.deleteExam(id)
        notify("Exam removed")
    }

    fun savePortion(examId: Long, title: String, onDone: () -> Unit = {}) = action {
        val clean = title.trim()
        if (clean.isNotBlank()) {
            repository.savePortion(ExamPortionEntity(examId = examId, title = clean))
            onDone()
        }
    }

    fun togglePortion(id: Long, done: Boolean) = action {
        repository.setPortionDone(id, done)
    }

    fun updatePortion(portion: ExamPortionEntity) = action {
        repository.updatePortion(portion)
    }

    fun setPortionStatus(id: Long, status: String) = action {
        repository.setPortionStatus(id, status)
    }

    fun createStudyTasksForExam(examId: Long) = action {
        val created = repository.createStudyTasksForExam(examId)
        notify(
            if (created > 0) "$created study ${if (created == 1) "task" else "tasks"} added"
            else "No new study tasks were needed",
        )
    }

    fun startFocusSession(
        plannedMinutes: Int,
        breakMinutes: Int,
        subjectId: Long?,
        taskId: Long?,
    ) = action {
        repository.startFocusSession(plannedMinutes, breakMinutes, subjectId, taskId)
    }

    fun finishFocusSession(id: Long) = action {
        val completed = repository.finishFocusSession(id)
        val breakMinutes = state.value.focusSessions.firstOrNull { it.id == id }?.breakMinutes ?: 0
        notify(
            when {
                completed && breakMinutes > 0 -> "Focus complete — take a $breakMinutes minute break."
                completed -> "Focus session complete"
                else -> "Focus session saved"
            },
        )
    }

    fun recordAttendance(subjectId: Long, date: Long, attended: Boolean) = action {
        repository.recordAttendance(subjectId, date, attended)
    }

    fun saveAssessment(assessment: AssessmentEntity, onSaved: () -> Unit = {}) = action {
        repository.saveAssessment(assessment)
        onSaved()
        notify("Assessment saved")
    }

    fun deleteAssessment(id: Long) = action { repository.deleteAssessment(id) }

    fun deleteAttendanceRecord(id: Long) = action { repository.deleteAttendanceRecord(id) }

    fun deletePortion(id: Long) = action {
        repository.deletePortion(id)
    }

    fun clearDonePortions(examId: Long) = action {
        repository.clearDonePortions(examId)
        notify("Finished portions cleared")
    }

    fun saveNote(note: NoteEntity, onSaved: (Long) -> Unit = {}) = action {
        val id = repository.saveNote(note)
        onSaved(id)
        notify(if (note.id == 0L) "Note saved" else "Note updated")
    }

    fun deleteNote(id: Long) = action {
        repository.deleteNote(id)
        notify("Note deleted")
    }

    fun saveFlashcardSet(set: FlashcardSetEntity, onSaved: (Long) -> Unit = {}) = action {
        val id = repository.saveFlashcardSet(set)
        onSaved(id)
    }

    fun saveGeneratedFlashcards(
        title: String,
        subjectId: Long?,
        cards: List<Pair<String, String>>,
        onSaved: (Long) -> Unit = {},
    ) = action {
        val id = repository.saveGeneratedFlashcardSet(title, subjectId, cards)
        onSaved(id)
        notify("Flashcard deck saved")
    }

    fun deleteFlashcardSet(id: Long, onDeleted: () -> Unit = {}) = action {
        repository.deleteFlashcardSet(id)
        onDeleted()
        notify("Study set deleted")
    }

    fun saveFlashcard(card: FlashcardEntity, onSaved: () -> Unit = {}) = action {
        repository.saveFlashcard(card)
        onSaved()
        notify(if (card.id == 0L) "Card added" else "Card updated")
    }

    fun deleteFlashcard(id: Long) = action {
        repository.deleteFlashcard(id)
        notify("Card removed")
    }

    fun reviewFlashcard(id: Long, rating: ReviewRating) = action {
        repository.reviewFlashcard(id, rating)
    }

    fun importFiles(uris: List<Uri>, subjectId: Long? = null, onDone: () -> Unit = {}) {
        if (uris.isEmpty()) return
        action {
            var imported = 0
            uris.forEach { uri ->
                if (repository.importLibraryFile(uri, subjectId) != null) imported++
            }
            onDone()
            if (imported == 0) notify("Couldn't import those files")
            else notify(if (imported == 1) "File added to your library" else "$imported files added to your library")
        }
    }

    fun addBookmark(title: String, url: String, subjectId: Long?, onDone: () -> Unit = {}) = action {
        repository.addBookmark(title, url, subjectId)
        onDone()
        notify("Link saved")
    }

    fun touchLibrary(id: Long) = action { repository.touchLibrary(id) }

    fun moveLibraryItem(id: Long, subjectId: Long?) = action {
        repository.moveLibraryItem(id, subjectId)
        notify(if (subjectId == null) "Moved out of subject" else "Moved to subject")
    }

    fun deleteLibraryItem(id: Long) = action {
        repository.deleteLibraryItem(id)
        notify("Removed from library")
    }

    fun clearRecent() = action {
        repository.clearRecentlyOpened()
        notify("Recent history cleared")
    }

    fun clearCompletedTasks() = action {
        repository.clearCompletedTasks()
        notify("Completed tasks cleared")
    }

    fun saveIdentity(field: IdentityField, value: String) = action {
        preferencesRepository.setIdentity(field, value)
    }

    fun saveIdentityFields(values: Map<IdentityField, String>) = action {
        values.forEach { (field, value) -> preferencesRepository.setIdentity(field, value) }
        notify("Student card updated")
    }

    fun saveProfileImage(path: String?) = action {
        preferencesRepository.setProfileImage(path)
        notify(if (path == null) "Profile photo removed" else "Profile photo updated")
    }

    fun saveSchoolLogo(path: String?) = action {
        preferencesRepository.setSchoolLogo(path)
        notify(if (path == null) "School logo removed" else "School logo updated")
    }

    fun setTheme(mode: String) = action { preferencesRepository.setTheme(mode) }
    fun setAccent(accent: String) = action { preferencesRepository.setAccent(accent) }
    fun setLauncherIcon(icon: String) = action { preferencesRepository.setLauncherIcon(icon) }
    fun setPrivacyLock(enabled: Boolean) = action { preferencesRepository.setPrivacyLock(enabled) }
    fun completeOnboarding() = action { preferencesRepository.setOnboardingComplete(true) }
    fun setReduceMotion(value: Boolean) = action { preferencesRepository.setReduceMotion(value) }
    fun setWeekStartsMonday(value: Boolean) = action { preferencesRepository.setWeekStartsMonday(value) }
    fun setShowWeekends(value: Boolean) = action { preferencesRepository.setShowWeekends(value) }
    fun setShowCompletedTasks(value: Boolean) = action { preferencesRepository.setShowCompletedTasks(value) }
    fun setPageSize(value: String) = action { preferencesRepository.setPageSize(value) }
    fun setScanFilter(value: String) = action { preferencesRepository.setScanFilter(value) }
    fun setPrintMonochrome(value: Boolean) = action { preferencesRepository.setPrintMonochrome(value) }

    fun setRemindersEnabled(value: Boolean) = action {
        preferencesRepository.setRemindersEnabled(value)
        repository.rescheduleReminders(value)
        if (!value) notify("Reminders paused")
    }

    fun setReminderLead(value: Int) = action {
        preferencesRepository.setReminderLead(value)
        repository.rescheduleReminders(true)
    }

    fun createPdfFromImages(
        images: List<File>,
        name: String,
        pageSize: PdfPageSize,
        filter: ScanFilter,
        subjectId: Long?,
        onComplete: (Result<PdfCreationResult>) -> Unit,
    ) {
        viewModelScope.launch {
            _busy.value = true
            val result = runCatching {
                val created = DocumentTools.imagesToPdf(
                    context = getApplication(),
                    images = images,
                    baseName = name,
                    pageSize = pageSize,
                    filter = filter,
                )
                repository.addGeneratedPdf(created.file, subjectId, name.ifBlank { created.file.name })
                created
            }
            _busy.value = false
            result.onSuccess {
                _messages.tryEmit("PDF ready · ${it.pageCount} ${if (it.pageCount == 1) "page" else "pages"}")
            }.onFailure {
                _messages.tryEmit(it.message ?: "Couldn't create the PDF")
            }
            onComplete(result)
        }
    }

    fun createPdfFromText(
        title: String,
        body: String,
        name: String,
        pageSize: PdfPageSize,
        subjectId: Long?,
        onComplete: (Result<PdfCreationResult>) -> Unit,
    ) {
        viewModelScope.launch {
            _busy.value = true
            val result = runCatching {
                val created = DocumentTools.textToPdf(
                    context = getApplication(),
                    documentTitle = title,
                    body = body,
                    baseName = name,
                    pageSize = pageSize,
                )
                repository.addGeneratedPdf(created.file, subjectId, name.ifBlank { created.file.name })
                created
            }
            _busy.value = false
            result.onSuccess {
                _messages.tryEmit("PDF ready · ${it.pageCount} ${if (it.pageCount == 1) "page" else "pages"}")
            }.onFailure {
                _messages.tryEmit(it.message ?: "Couldn't export the PDF")
            }
            onComplete(result)
        }
    }

    fun mergePdfs(
        pdfs: List<File>,
        name: String,
        subjectId: Long?,
        onComplete: (Result<PdfCreationResult>) -> Unit,
    ) {
        viewModelScope.launch {
            _busy.value = true
            val result = runCatching {
                val created = DocumentTools.mergePdfs(getApplication(), pdfs, name)
                repository.addGeneratedPdf(created.file, subjectId, name.ifBlank { created.file.name })
                created
            }
            _busy.value = false
            result.onSuccess {
                _messages.tryEmit("Merged PDF ready · ${it.pageCount} pages")
            }.onFailure {
                _messages.tryEmit(it.message ?: "Couldn't merge those PDFs")
            }
            onComplete(result)
        }
    }

    fun pdfToImages(
        pdf: File,
        name: String,
        onComplete: (Result<List<File>>) -> Unit,
    ) {
        viewModelScope.launch {
            _busy.value = true
            val result = runCatching {
                withContext(Dispatchers.IO) { DocumentTools.pdfToImages(getApplication(), pdf, name) }
            }
            _busy.value = false
            result.onSuccess {
                _messages.tryEmit("${it.size} page images exported")
            }.onFailure {
                _messages.tryEmit(it.message ?: "Couldn't export the pages")
            }
            onComplete(result)
        }
    }
}
