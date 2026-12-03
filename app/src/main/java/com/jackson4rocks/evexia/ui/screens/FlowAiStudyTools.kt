package com.jackson4rocks.evexia.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jackson4rocks.evexia.data.LibraryItemEntity
import com.jackson4rocks.evexia.data.NoteEntity
import com.jackson4rocks.evexia.ui.AppUiState
import com.jackson4rocks.evexia.ui.GeneratedStudyMaterial
import com.jackson4rocks.evexia.ui.GeneratedFlashcard
import com.jackson4rocks.evexia.ui.StudyGenerationKind
import com.jackson4rocks.evexia.ui.components.AppChip
import com.jackson4rocks.evexia.ui.components.AppTextField
import com.jackson4rocks.evexia.ui.components.DividerLine
import com.jackson4rocks.evexia.ui.components.GlassSheet
import com.jackson4rocks.evexia.ui.components.GlassSurface
import com.jackson4rocks.evexia.ui.components.Icon
import com.jackson4rocks.evexia.ui.components.IconButton
import com.jackson4rocks.evexia.ui.components.PrimaryButton
import com.jackson4rocks.evexia.ui.components.SecondaryButton
import com.jackson4rocks.evexia.ui.theme.DF
import com.jackson4rocks.evexia.util.FlowAiDocuments

@Composable
fun StudyToolsPickerSheet(
    state: AppUiState,
    generating: Boolean,
    onDismiss: () -> Unit,
    onGenerateNote: (NoteEntity, StudyGenerationKind) -> Unit,
    onGenerateItem: (LibraryItemEntity, StudyGenerationKind) -> Unit,
) {
    val colors = DF.colors
    val type = DF.type
    var kind by rememberSaveable { mutableStateOf(StudyGenerationKind.FLASHCARDS) }
    val notes = state.notes.sortedByDescending { it.updatedAt }
    val files = state.library
        .filter { it.kind == LibraryItemEntity.KIND_FILE && FlowAiDocuments.supports(it) }
        .sortedByDescending { it.addedAt }

    GlassSheet(
        title = "AI study tools",
        subtitle = "Turn a note or document into editable study material.",
        onDismiss = onDismiss,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.AutoAwesome, null, tint = colors.accentInk)
            Spacer(Modifier.height(1.dp))
            BasicText(
                "The selected source is sent to Puter and its AI provider. Avoid confidential material.",
                style = type.caption.copy(color = colors.textSecondary),
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            items(StudyGenerationKind.entries, key = { it.name }) { option ->
                AppChip(
                    label = option.label,
                    selected = kind == option,
                    onClick = { kind = option },
                )
            }
        }
        if (generating) {
            Spacer(Modifier.height(12.dp))
            BasicText(
                "Generating study material…",
                style = type.caption.copy(color = colors.accentInk),
            )
        }
        if (notes.isEmpty() && files.isEmpty()) {
            Spacer(Modifier.height(12.dp))
            BasicText(
                "Add a note or a supported PDF, text file, or image to get started.",
                style = type.bodySmall.copy(color = colors.textSecondary),
            )
        }
        if (notes.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            BasicText("NOTES", style = type.label.copy(color = colors.textTertiary))
            Spacer(Modifier.height(6.dp))
            notes.forEachIndexed { index, note ->
                StudySourceRow(
                    title = note.title.ifBlank { "Untitled note" },
                    subtitle = state.subjectName(note.subjectId) ?: "Note",
                    onClick = { onGenerateNote(note, kind) },
                )
                if (index < notes.lastIndex) DividerLine()
            }
        }
        if (files.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            BasicText("LIBRARY", style = type.label.copy(color = colors.textTertiary))
            Spacer(Modifier.height(6.dp))
            files.forEachIndexed { index, item ->
                StudySourceRow(
                    title = item.title,
                    subtitle = listOfNotNull(FlowAiDocuments.kindLabel(item), state.subjectName(item.subjectId))
                        .joinToString(" · "),
                    onClick = { onGenerateItem(item, kind) },
                )
                if (index < files.lastIndex) DividerLine()
            }
        }
    }
}

@Composable
private fun StudySourceRow(title: String, subtitle: String, onClick: () -> Unit) {
    val colors = DF.colors
    val type = DF.type
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            BasicText(title, style = type.bodySmall.copy(color = colors.textPrimary, fontWeight = FontWeight.Medium))
            BasicText(subtitle, style = type.caption.copy(color = colors.textTertiary))
        }
        SecondaryButton(label = "Use", onClick = onClick, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
fun GeneratedStudyMaterialSheet(
    material: GeneratedStudyMaterial,
    onDismiss: () -> Unit,
    onSaveNote: (title: String, content: String, subjectId: Long?) -> Unit,
    onSaveFlashcards: (title: String, subjectId: Long?, cards: List<Pair<String, String>>) -> Unit,
) {
    val colors = DF.colors
    val type = DF.type
    val materialKey = material.hashCode()
    var title by rememberSaveable(materialKey) {
        mutableStateOf(defaultStudyTitle(material))
    }
    var text by remember(material) { mutableStateOf(material.text) }
    var cards by remember(material) { mutableStateOf(material.flashcards) }
    var questionIndex by rememberSaveable(materialKey) { mutableIntStateOf(0) }
    var selectedOption by rememberSaveable(materialKey) { mutableIntStateOf(-1) }
    var answerShown by rememberSaveable(materialKey) { mutableStateOf(false) }
    var correctCount by rememberSaveable(materialKey) { mutableIntStateOf(0) }
    var mistakes by remember(material) { mutableStateOf(emptyList<String>()) }

    GlassSheet(
        title = material.kind.label,
        subtitle = "Generated from ${material.sourceTitle} · edit before saving",
        onDismiss = onDismiss,
    ) {
        if (material.kind == StudyGenerationKind.FLASHCARDS) {
            AppTextField(
                value = title,
                onValueChange = { title = it.take(70) },
                label = "Deck name",
                placeholder = "Study deck",
            )
            Spacer(Modifier.height(10.dp))
            cards.forEachIndexed { index, card ->
                BasicText(
                    "CARD ${index + 1}",
                    style = type.label.copy(color = colors.accentInk),
                )
                Spacer(Modifier.height(5.dp))
                AppTextField(
                    value = card.question,
                    onValueChange = { value ->
                        cards = cards.toMutableList().also { it[index] = card.copy(question = value.take(500)) }
                    },
                    label = "Question",
                    singleLine = false,
                    minLines = 2,
                    maxLines = 4,
                )
                Spacer(Modifier.height(7.dp))
                AppTextField(
                    value = card.answer,
                    onValueChange = { value ->
                        cards = cards.toMutableList().also { it[index] = card.copy(answer = value.take(1_000)) }
                    },
                    label = "Answer",
                    singleLine = false,
                    minLines = 2,
                    maxLines = 5,
                )
                Spacer(Modifier.height(12.dp))
            }
            SecondaryButton(
                label = "Add a card",
                onClick = { cards = cards + GeneratedFlashcard("", "") },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            PrimaryButton(
                label = "Save flashcard deck",
                onClick = {
                    onSaveFlashcards(
                        title,
                        material.subjectId,
                        cards.map { it.question.trim() to it.answer.trim() }
                            .filter { (question, answer) -> question.isNotBlank() && answer.isNotBlank() },
                    )
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = cards.any { it.question.isNotBlank() && it.answer.isNotBlank() },
            )
        } else if (material.kind == StudyGenerationKind.QUIZ) {
            if (questionIndex >= material.questions.size) {
                BasicText(
                    "You got $correctCount of ${material.questions.size} right.",
                    style = type.sectionTitle.copy(color = colors.textPrimary),
                )
                Spacer(Modifier.height(8.dp))
                BasicText(
                    if (mistakes.isEmpty()) "Great work — no missed answers to review." else
                        "${mistakes.size} question${if (mistakes.size == 1) "" else "s"} saved for review.",
                    style = type.bodySmall.copy(color = colors.textSecondary),
                )
                if (mistakes.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton(
                        label = "Save mistakes as a note",
                        onClick = {
                            onSaveNote(
                                "${material.sourceTitle} · Quiz review".take(70),
                                mistakes.joinToString("\n\n"),
                                material.subjectId,
                            )
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(8.dp))
                SecondaryButton(label = "Done", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
            } else {
                val question = material.questions[questionIndex]
                BasicText(
                    "QUESTION ${questionIndex + 1} OF ${material.questions.size}",
                    style = type.label.copy(color = colors.accentInk),
                )
                Spacer(Modifier.height(8.dp))
                BasicText(question.question, style = type.cardTitle.copy(color = colors.textPrimary))
                Spacer(Modifier.height(10.dp))
                question.options.forEachIndexed { index, option ->
                    val selected = selectedOption == index
                    val correct = answerShown && question.correctIndex == index
                    val wrong = answerShown && selected && !correct
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        accentTint = selected || correct,
                        contentPadding = PaddingValues(12.dp),
                        onClick = if (answerShown) null else { { selectedOption = index } },
                    ) {
                        BasicText(
                            option,
                            style = type.bodySmall.copy(
                                color = if (wrong) colors.danger else colors.textPrimary,
                            ),
                        )
                    }
                }
                if (answerShown) {
                    Spacer(Modifier.height(8.dp))
                    BasicText(
                        if (selectedOption == question.correctIndex) "Correct" else "Not quite. ${question.explanation}",
                        style = type.caption.copy(
                            color = if (selectedOption == question.correctIndex) colors.accentInk else colors.danger,
                        ),
                    )
                }
                Spacer(Modifier.height(12.dp))
                PrimaryButton(
                    label = if (answerShown) "Next question" else "Check answer",
                    onClick = {
                        if (!answerShown) {
                            answerShown = true
                            if (selectedOption == question.correctIndex) {
                                correctCount++
                            } else {
                                mistakes = mistakes + buildString {
                                    append(question.question)
                                    append("\nYour answer: ")
                                    append(question.options.getOrNull(selectedOption) ?: "No answer")
                                    append("\nCorrect answer: ")
                                    append(question.options[question.correctIndex])
                                    if (question.explanation.isNotBlank()) {
                                        append("\n")
                                        append(question.explanation)
                                    }
                                }
                            }
                        } else {
                            questionIndex++
                            selectedOption = -1
                            answerShown = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = answerShown || selectedOption >= 0,
                )
            }
        } else {
            AppTextField(
                value = title,
                onValueChange = { title = it.take(70) },
                label = "Note title",
            )
            Spacer(Modifier.height(9.dp))
            AppTextField(
                value = text,
                onValueChange = { text = it },
                label = "Generated content",
                singleLine = false,
                minLines = 8,
                maxLines = 24,
            )
            Spacer(Modifier.height(10.dp))
            PrimaryButton(
                label = "Save as note",
                icon = Icons.Outlined.AutoAwesome,
                onClick = {
                    onSaveNote(title, text, material.subjectId)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = title.isNotBlank() && text.isNotBlank(),
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

private fun defaultStudyTitle(material: GeneratedStudyMaterial): String = when (material.kind) {
    StudyGenerationKind.FLASHCARDS -> "${material.sourceTitle} · Flashcards".take(70)
    StudyGenerationKind.QUIZ -> "${material.sourceTitle} · Quiz".take(70)
    StudyGenerationKind.REVISION_NOTES -> "${material.sourceTitle} · Revision notes".take(70)
    StudyGenerationKind.EXPLANATION -> "${material.sourceTitle} · Explanation".take(70)
    StudyGenerationKind.KEY_POINTS -> "${material.sourceTitle} · Key points".take(70)
}
