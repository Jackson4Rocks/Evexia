package com.jackson4rocks.evexia.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.text.font.FontWeight
import com.jackson4rocks.evexia.data.LibraryItemEntity
import com.jackson4rocks.evexia.ui.AppUiState
import com.jackson4rocks.evexia.ui.components.AppTextField
import com.jackson4rocks.evexia.ui.components.BottomContentPadding
import com.jackson4rocks.evexia.ui.components.GlassSurface
import com.jackson4rocks.evexia.ui.components.ScreenHeader
import com.jackson4rocks.evexia.ui.theme.DF

enum class SearchTarget {
    SUBJECT,
    TASK,
    CLASS,
    EXAM,
    NOTE,
    FLASHCARD_SET,
    LIBRARY,
}

data class SearchResult(
    val key: String,
    val target: SearchTarget,
    val id: Long,
    val title: String,
    val detail: String,
)

@Composable
fun SearchScreen(
    state: AppUiState,
    onBack: () -> Unit,
    onOpenResult: (SearchResult) -> Unit,
) {
    val colors = DF.colors
    val type = DF.type
    val keyboard = LocalSoftwareKeyboardController.current
    var query by remember { mutableStateOf("") }
    val results = remember(state, query) { findResults(state, query) }

    Column(
        Modifier
            .fillMaxSize()
            .padding(bottom = BottomContentPadding),
    ) {
        ScreenHeader(title = "Search", onBack = onBack, eyebrow = "Your Evexia")
        Column(Modifier.padding(horizontal = 18.dp)) {
            AppTextField(
                value = query,
                onValueChange = { query = it },
                label = "",
                placeholder = "Search tasks, notes, subjects…",
                leadingIcon = Icons.Outlined.Search,
                imeAction = ImeAction.Search,
                onImeAction = { keyboard?.hide() },
            )
            Spacer(Modifier.height(14.dp))
            when {
                query.isBlank() -> BasicText(
                    "Search subjects, classes, exams, tasks, notes, flashcards and saved files.",
                    style = type.bodySmall.copy(color = colors.textSecondary),
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                results.isEmpty() -> BasicText(
                    "No matches for “${query.trim()}”.",
                    style = type.bodySmall.copy(color = colors.textSecondary),
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(results, key = { it.key }) { result ->
                        GlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onOpenResult(result) },
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 15.dp, vertical = 13.dp),
                        ) {
                            Column {
                                BasicText(
                                    result.target.label,
                                    style = type.label.copy(color = colors.accentInk),
                                )
                                Spacer(Modifier.height(3.dp))
                                BasicText(
                                    result.title,
                                    style = type.body.copy(
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                )
                                if (result.detail.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    BasicText(
                                        result.detail,
                                        style = type.caption.copy(color = colors.textSecondary),
                                        maxLines = 2,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val SearchTarget.label: String
    get() = when (this) {
        SearchTarget.SUBJECT -> "SUBJECT"
        SearchTarget.TASK -> "TASK"
        SearchTarget.CLASS -> "CLASS"
        SearchTarget.EXAM -> "EXAM"
        SearchTarget.NOTE -> "NOTE"
        SearchTarget.FLASHCARD_SET -> "FLASHCARD"
        SearchTarget.LIBRARY -> "LIBRARY"
    }

private fun findResults(state: AppUiState, query: String): List<SearchResult> {
    val term = query.trim()
    if (term.isEmpty()) return emptyList()
    val matches: (String) -> Boolean = { it.contains(term, ignoreCase = true) }
    val results = buildList {
        state.subjects.forEach { subject ->
            if (matches(subject.name)) add(
                SearchResult(
                    "subject:${subject.id}",
                    SearchTarget.SUBJECT,
                    subject.id,
                    subject.name,
                    "Subject",
                ),
            )
        }
        state.tasks.forEach { task ->
            if (matches(task.title) || matches(task.description)) add(
                SearchResult(
                    "task:${task.id}",
                    SearchTarget.TASK,
                    task.id,
                    task.title,
                    state.subjectName(task.subjectId) ?: task.description.take(120),
                ),
            )
        }
        state.timetable.forEach { entry ->
            if (matches(entry.title) || matches(entry.location)) add(
                SearchResult(
                    "class:${entry.id}",
                    SearchTarget.CLASS,
                    entry.id,
                    entry.title,
                    listOfNotNull(state.subjectName(entry.subjectId), entry.location.takeIf(String::isNotBlank))
                        .joinToString(" · "),
                ),
            )
        }
        state.exams.forEach { exam ->
            if (matches(exam.title) || matches(state.subjectName(exam.subjectId).orEmpty())) add(
                SearchResult(
                    "exam:${exam.id}",
                    SearchTarget.EXAM,
                    exam.id,
                    exam.title,
                    state.subjectName(exam.subjectId) ?: "Exam",
                ),
            )
        }
        state.examPortions.forEach { portion ->
            if (matches(portion.title)) {
                val exam = state.exam(portion.examId)
                if (exam != null) add(
                    SearchResult(
                        "exam-portion:${portion.id}",
                        SearchTarget.EXAM,
                        exam.id,
                        portion.title,
                        "Syllabus · ${exam.title}",
                    ),
                )
            }
        }
        state.notes.forEach { note ->
            if (matches(note.title) || matches(note.content)) add(
                SearchResult(
                    "note:${note.id}",
                    SearchTarget.NOTE,
                    note.id,
                    note.title,
                    state.subjectName(note.subjectId) ?: note.content.replace('\n', ' ').take(120),
                ),
            )
        }
        state.flashcardSets.forEach { set ->
            if (matches(set.title) || matches(set.description)) add(
                SearchResult(
                    "flashcard-set:${set.id}",
                    SearchTarget.FLASHCARD_SET,
                    set.id,
                    set.title,
                    state.subjectName(set.subjectId) ?: set.description.take(120),
                ),
            )
        }
        val setsById = state.flashcardSets.associateBy { it.id }
        state.flashcards.forEach { card ->
            val set = setsById[card.setId] ?: return@forEach
            if (matches(card.question) || matches(card.answer)) add(
                SearchResult(
                    "flashcard:${card.id}",
                    SearchTarget.FLASHCARD_SET,
                    set.id,
                    card.question,
                    "Flashcard · ${set.title}",
                ),
            )
        }
        state.library.forEach { item: LibraryItemEntity ->
            if (matches(item.title) || matches(item.location)) add(
                SearchResult(
                    "library:${item.id}",
                    SearchTarget.LIBRARY,
                    item.id,
                    item.title,
                    if (item.kind == LibraryItemEntity.KIND_BOOKMARK) "Saved link" else item.mimeType,
                ),
            )
        }
    }
    return results.take(MAX_SEARCH_RESULTS)
}

private const val MAX_SEARCH_RESULTS = 60
