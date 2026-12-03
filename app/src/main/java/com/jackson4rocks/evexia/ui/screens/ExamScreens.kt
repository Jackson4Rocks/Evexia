package com.jackson4rocks.evexia.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jackson4rocks.evexia.data.ExamEntity
import com.jackson4rocks.evexia.data.ExamPortionEntity
import com.jackson4rocks.evexia.data.FlashcardSetEntity
import com.jackson4rocks.evexia.data.NoteEntity
import com.jackson4rocks.evexia.ui.AppUiState
import com.jackson4rocks.evexia.ui.components.AccentIconButton
import com.jackson4rocks.evexia.ui.components.AnimatedCheck
import com.jackson4rocks.evexia.ui.components.AppChip
import com.jackson4rocks.evexia.ui.components.AppTextField
import com.jackson4rocks.evexia.ui.components.BottomContentPadding
import com.jackson4rocks.evexia.ui.components.ConfirmDialog
import com.jackson4rocks.evexia.ui.components.DividerLine
import com.jackson4rocks.evexia.ui.components.EmptyState
import com.jackson4rocks.evexia.ui.components.GlassSurface
import com.jackson4rocks.evexia.ui.components.Icon
import com.jackson4rocks.evexia.ui.components.IconButton
import com.jackson4rocks.evexia.ui.components.LinearProgress
import com.jackson4rocks.evexia.ui.components.LiveCountdownText
import com.jackson4rocks.evexia.ui.components.PagePadding
import com.jackson4rocks.evexia.ui.components.PrimaryButton
import com.jackson4rocks.evexia.ui.components.ScreenHeader
import com.jackson4rocks.evexia.ui.components.SecondaryButton
import com.jackson4rocks.evexia.ui.components.StatusPill
import com.jackson4rocks.evexia.ui.components.pressable
import com.jackson4rocks.evexia.ui.components.readableInk
import com.jackson4rocks.evexia.ui.components.rememberLiveCountdown
import com.jackson4rocks.evexia.ui.components.subjectColor
import com.jackson4rocks.evexia.ui.theme.DF
import com.jackson4rocks.evexia.util.DateUtils
import com.jackson4rocks.evexia.util.showDatePicker
import com.jackson4rocks.evexia.util.showTimePicker
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The exact moment an exam begins (epoch millis), counted down from. */
private fun examStartMillis(exam: ExamEntity): Long =
    DateUtils.dueLocalDateTime(exam.examDate, exam.startMinutes)
        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

private fun isHappeningNow(exam: ExamEntity): Boolean {
    if (exam.examDate != LocalDate.now().toEpochDay()) return false
    val nowMinutes = LocalTime.now().hour * 60 + LocalTime.now().minute
    val end = exam.endMinutes ?: exam.startMinutes + 120
    return exam.startMinutes <= nowMinutes && nowMinutes < end
}

private fun longDateLabel(epochDay: Long): String =
    LocalDate.ofEpochDay(epochDay)
        .format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault()))

/**
 * The "Exams" segment of the Events screen: next-exam countdown card,
 * upcoming list, past exams filed away below.
 */
@Composable
internal fun ExamTimetableSection(
    state: AppUiState,
    onAddExam: () -> Unit,
    onOpenExam: (Long) -> Unit,
) {
    val type = DF.type
    val colors = DF.colors
    val today = LocalDate.now().toEpochDay()
    val upcoming = state.exams.filter { it.examDate >= today }
    val past = state.exams.filter { it.examDate < today }
    val next = upcoming.firstOrNull()

    Column(Modifier.fillMaxSize()) {
        if (next != null) {
            NextExamCard(
                exam = next,
                subject = state.subject(next.subjectId),
                portions = state.portionsFor(next.id),
                onOpen = { onOpenExam(next.id) },
            )
            Spacer(Modifier.height(14.dp))
        }
        if (state.exams.isEmpty()) {
            GlassSurface(
                Modifier.fillMaxWidth().padding(horizontal = PagePadding),
                contentPadding = PaddingValues(0.dp),
            ) {
                EmptyState(
                    icon = Icons.Outlined.Schedule,
                    title = "No exams on the horizon",
                    message = "Schedule an exam, list its portions, and watch the clock do its thing.",
                    actionLabel = "Add an exam",
                    onAction = onAddExam,
                )
            }
        } else {
            if (upcoming.isNotEmpty()) {
                GlassSurface(
                    Modifier.fillMaxWidth().padding(horizontal = PagePadding),
                    contentPadding = PaddingValues(vertical = 3.dp),
                ) {
                    Column {
                        upcoming.forEachIndexed { index, exam ->
                            ExamRow(
                                exam = exam,
                                subject = state.subject(exam.subjectId),
                                portions = state.portionsFor(exam.id),
                                past = false,
                                onClick = { onOpenExam(exam.id) },
                            )
                            if (index < upcoming.lastIndex) DividerLine()
                        }
                    }
                }
            }
            if (past.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                BasicText(
                    text = "PAST EXAMS",
                    style = type.label.copy(color = colors.textTertiary),
                    modifier = Modifier.padding(start = PagePadding + 4.dp),
                )
                Spacer(Modifier.height(8.dp))
                GlassSurface(
                    Modifier.fillMaxWidth().padding(horizontal = PagePadding),
                    contentPadding = PaddingValues(vertical = 3.dp),
                    elevated = false,
                ) {
                    Column {
                        past.forEachIndexed { index, exam ->
                            ExamRow(
                                exam = exam,
                                subject = state.subject(exam.subjectId),
                                portions = state.portionsFor(exam.id),
                                past = true,
                                onClick = { onOpenExam(exam.id) },
                            )
                            if (index < past.lastIndex) DividerLine()
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                BasicText(
                    text = "Tap an exam to see its portions and clock",
                    style = type.caption.copy(color = colors.textTertiary, fontSize = 10.sp),
                )
            }
        }
        Spacer(Modifier.height(BottomContentPadding))
    }
}

@Composable
private fun NextExamCard(
    exam: ExamEntity,
    subject: com.jackson4rocks.evexia.data.SubjectEntity?,
    portions: List<ExamPortionEntity>,
    onOpen: () -> Unit,
) {
    val colors = DF.colors
    val type = DF.type
    val targetMillis = examStartMillis(exam)
    val countdown = rememberLiveCountdown(targetMillis)
    val happeningNow = isHappeningNow(exam)

    GlassSurface(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = PagePadding)
            .pressable(onClick = onOpen),
        strong = true,
        contentPadding = PaddingValues(18.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText(
                    text = "EXAM IN",
                    style = type.label.copy(color = colors.accentInk, letterSpacing = 1.4.sp),
                )
                Spacer(Modifier.weight(1f))
                if (happeningNow) {
                    StatusPill("NOW", colors.accent, colors.onAccent)
                } else if (subject != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(subjectColor(subject)),
                        )
                        Spacer(Modifier.width(6.dp))
                        BasicText(
                            text = subject.name,
                            style = type.caption.copy(color = colors.textSecondary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (happeningNow) {
                BasicText(
                    text = "It's happening now",
                    style = type.sectionTitle.copy(color = colors.accentInk),
                )
                Spacer(Modifier.height(4.dp))
                BasicText(
                    text = "Good luck — you wrote the portions down.",
                    style = type.caption.copy(color = colors.textSecondary),
                )
            } else if (countdown.label != null) {
                LiveCountdownText(
                    targetMillis = targetMillis,
                    color = colors.accentInk,
                    style = type.caption.copy(fontSize = 32.sp, lineHeight = 38.sp),
                    bold = true,
                )
            } else {
                BasicText(
                    text = "Home stretch",
                    style = type.sectionTitle.copy(color = colors.accentInk),
                )
                Spacer(Modifier.height(4.dp))
                BasicText(
                    text = "This exam is in progress.",
                    style = type.caption.copy(color = colors.textSecondary),
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText(
                    text = longDateLabel(exam.examDate),
                    style = type.caption.copy(color = colors.textSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (portions.isNotEmpty()) {
                    BasicText(
                        text = " · ${portions.count { it.done }}/${portions.size} portions",
                        style = type.caption.copy(color = colors.textTertiary),
                    )
                }
                Spacer(Modifier.weight(1f))
                Icon(
                    Icons.Filled.ChevronRight,
                    contentDescription = "Open exam",
                    tint = colors.textTertiary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun ExamRow(
    exam: ExamEntity,
    subject: com.jackson4rocks.evexia.data.SubjectEntity?,
    portions: List<ExamPortionEntity>,
    past: Boolean,
    onClick: () -> Unit,
) {
    val colors = DF.colors
    val type = DF.type
    val context = LocalContext.current
    val accent = subjectColor(subject)
    val today = exam.examDate == LocalDate.now().toEpochDay()
    val ink = accent.readableInk()
    Row(
        Modifier
            .fillMaxWidth()
            .pressable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(52.dp)
                .height(56.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(accent),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                BasicText(
                    text = LocalDate.ofEpochDay(exam.examDate)
                        .format(DateTimeFormatter.ofPattern("MMM", Locale.getDefault())).uppercase(),
                    style = type.label.copy(color = ink, fontSize = 7.5.sp, letterSpacing = 1.sp),
                )
                BasicText(
                    text = LocalDate.ofEpochDay(exam.examDate).dayOfMonth.toString(),
                    style = type.cardTitle.copy(color = ink, fontSize = 19.sp, lineHeight = 22.sp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText(
                    text = exam.title,
                    style = type.cardTitle.copy(color = if (past) colors.textTertiary else colors.textPrimary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (today) {
                    Spacer(Modifier.width(6.dp))
                    StatusPill("TODAY", colors.accent, colors.onAccent)
                }
            }
            Spacer(Modifier.height(3.dp))
            BasicText(
                text = buildString {
                    append(DateUtils.timeLabel(context, exam.startMinutes))
                    exam.endMinutes?.let { append(" – ${DateUtils.timeLabel(context, it)}") }
                    if (exam.location.isNotBlank()) append(" · ${exam.location}")
                },
                style = type.caption.copy(color = colors.textSecondary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            BasicText(
                text = when {
                    portions.isEmpty() -> "No portions listed"
                    else -> "${portions.count { it.done }}/${portions.size} portions revised"
                },
                style = type.caption.copy(color = colors.textTertiary, fontSize = 10.sp),
                modifier = Modifier.padding(top = 1.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            if (past) {
                StatusPill("DONE", colors.glassQuiet, colors.textTertiary)
            } else {
                val target = examStartMillis(exam)
                val left = rememberLiveCountdown(target).millisLeft
                LiveCountdownText(
                    targetMillis = target,
                    color = if (left < 3L * 24 * 60 * 60 * 1000) colors.danger else colors.accentInk,
                    style = type.caption.copy(fontSize = 10.5.sp),
                )
            }
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = "Open exam",
                tint = colors.textTertiary,
                modifier = Modifier
                    .size(16.dp)
                    .padding(top = 2.dp),
            )
        }
    }
}

/**
 * One exam, its live clock, and the portion checklist.
 */
@Composable
fun ExamDetailScreen(
    state: AppUiState,
    examId: Long,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onSavePortion: (examId: Long, title: String, onDone: () -> Unit) -> Unit,
    onTogglePortion: (id: Long, done: Boolean) -> Unit,
    onUpdatePortion: (ExamPortionEntity) -> Unit,
    onDeletePortion: (id: Long) -> Unit,
    onClearDonePortions: (examId: Long) -> Unit,
    onCreateStudyTasks: (examId: Long) -> Unit,
) {
    val colors = DF.colors
    val type = DF.type
    val context = LocalContext.current
    val exam = state.exam(examId)
    var confirmDelete by remember { mutableStateOf(false) }
    var newPortion by rememberSaveable(examId) { mutableStateOf("") }

    Column(Modifier.fillMaxSize()) {
        if (exam == null) {
            ScreenHeader(
                title = "Exam",
                onBack = onBack,
                eyebrow = "Events",
            )
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = Icons.Outlined.CalendarMonth,
                    title = "This exam is gone",
                    message = "It was deleted or never made it onto the timetable.",
                    actionLabel = "Back to exams",
                    onAction = onBack,
                )
            }
        } else {
            ScreenHeader(
                title = exam.title,
                onBack = onBack,
                eyebrow = "Exam countdown",
                actions = {
                    IconButton(
                        icon = Icons.Filled.Edit,
                        contentDescription = "Edit exam",
                        onClick = { onEdit(exam.id) },
                        size = 40.dp,
                    )
                    IconButton(
                        icon = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete exam",
                        onClick = { confirmDelete = true },
                        size = 40.dp,
                        tint = colors.danger,
                    )
                },
            )
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = PagePadding),
            ) {
                CountdownHero(exam = exam, subject = state.subject(exam.subjectId))
                Spacer(Modifier.height(14.dp))
                GlassSurface(
                    Modifier.fillMaxWidth().padding(horizontal = 0.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                ) {
                    Column {
                        DetailMetaRow(
                            icon = Icons.Outlined.CalendarMonth,
                            label = "Date",
                            value = longDateLabel(exam.examDate),
                        )
                        DividerLine()
                        DetailMetaRow(
                            icon = Icons.Outlined.Schedule,
                            label = "Time",
                            value = buildString {
                                append(DateUtils.timeLabel(context, exam.startMinutes))
                                exam.endMinutes?.let { append(" – ${DateUtils.timeLabel(context, it)}") }
                            },
                        )
                        if (exam.location.isNotBlank()) {
                            DividerLine()
                            DetailMetaRow(
                                icon = Icons.Outlined.LocationOn,
                                label = "Room",
                                value = exam.location,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                PortionSection(
                    exam = exam,
                    subject = state.subject(exam.subjectId),
                    portions = state.portionsFor(exam.id),
                    notes = state.notes,
                    flashcardSets = state.flashcardSets,
                    newPortion = newPortion,
                    onNewPortionChange = { newPortion = it },
                    onAddPortion = {
                        val text = newPortion
                        newPortion = ""
                        onSavePortion(exam.id, text) { }
                    },
                    onTogglePortion = onTogglePortion,
                    onUpdatePortion = onUpdatePortion,
                    onDeletePortion = onDeletePortion,
                    onClearDone = { onClearDonePortions(exam.id) },
                )
                if (state.portionsFor(exam.id).any { it.status != "COMPLETED" } &&
                    exam.examDate >= LocalDate.now().toEpochDay()
                ) {
                    Spacer(Modifier.height(12.dp))
                    SecondaryButton(
                        label = "Create study tasks",
                        onClick = { onCreateStudyTasks(exam.id) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(20.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    BasicText(
                        text = "Tick a portion as you revise it — every small pass counts.",
                        style = type.caption.copy(color = colors.textTertiary, fontSize = 10.sp),
                    )
                }
                Spacer(Modifier.height(BottomContentPadding))
            }
        }
    }

    if (confirmDelete && exam != null) {
        ConfirmDialog(
            title = "Remove this exam?",
            message = "\"${exam.title}\" and its portions will disappear from your exams. Tasks and notes are untouched.",
            confirmLabel = "Remove exam",
            onConfirm = {
                confirmDelete = false
                onDelete(exam.id)
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun CountdownHero(exam: ExamEntity, subject: com.jackson4rocks.evexia.data.SubjectEntity?) {
    val colors = DF.colors
    val type = DF.type
    val targetMillis = examStartMillis(exam)
    val countdown = rememberLiveCountdown(targetMillis)
    val happeningNow = isHappeningNow(exam)

    GlassSurface(
        Modifier.fillMaxWidth(),
        strong = true,
        contentPadding = PaddingValues(18.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText(
                    text = "COUNTDOWN",
                    style = type.label.copy(color = colors.accentInk, letterSpacing = 1.4.sp),
                )
                Spacer(Modifier.weight(1f))
                subject?.let {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(subjectColor(it)),
                        )
                        Spacer(Modifier.width(6.dp))
                        BasicText(
                            text = it.name,
                            style = type.caption.copy(color = colors.textSecondary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            when {
                happeningNow -> {
                    BasicText(
                        text = "It's happening now",
                        style = type.sectionTitle.copy(color = colors.accentInk),
                    )
                    Spacer(Modifier.height(4.dp))
                    BasicText(
                        text = "Good luck — you wrote the portions down.",
                        style = type.caption.copy(color = colors.textSecondary),
                    )
                }
                countdown.label != null -> {
                    LiveCountdownText(
                        targetMillis = targetMillis,
                        color = colors.accentInk,
                        style = type.caption.copy(fontSize = 34.sp, lineHeight = 40.sp),
                        bold = true,
                    )
                    Spacer(Modifier.height(6.dp))
                    BasicText(
                        text = "until ${longDateLabel(exam.examDate)} · ${DateUtils.timeLabel(
                            LocalContext.current,
                            exam.startMinutes,
                        )}",
                        style = type.caption.copy(color = colors.textSecondary),
                    )
                }
                else -> {
                    BasicText(
                        text = "This exam has passed",
                        style = type.sectionTitle.copy(color = colors.textPrimary),
                    )
                    Spacer(Modifier.height(4.dp))
                    BasicText(
                        text = "Whatever happened, you showed up for it.",
                        style = type.caption.copy(color = colors.textSecondary),
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailMetaRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String) {
    val colors = DF.colors
    val type = DF.type
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.glassQuiet),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = colors.textSecondary, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            BasicText(label, style = type.caption.copy(color = colors.textTertiary, fontSize = 10.sp))
            BasicText(value, style = type.cardTitle.copy(color = colors.textPrimary))
        }
    }
}

@Composable
private fun PortionSection(
    exam: ExamEntity,
    subject: com.jackson4rocks.evexia.data.SubjectEntity?,
    portions: List<ExamPortionEntity>,
    notes: List<NoteEntity>,
    flashcardSets: List<FlashcardSetEntity>,
    newPortion: String,
    onNewPortionChange: (String) -> Unit,
    onAddPortion: () -> Unit,
    onTogglePortion: (id: Long, done: Boolean) -> Unit,
    onUpdatePortion: (ExamPortionEntity) -> Unit,
    onDeletePortion: (id: Long) -> Unit,
    onClearDone: () -> Unit,
) {
    val colors = DF.colors
    val type = DF.type
    val done = portions.count { it.status == "COMPLETED" }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText(
                text = "PORTIONS",
                style = type.label.copy(color = colors.accentInk, letterSpacing = 1.4.sp),
            )
            Spacer(Modifier.weight(1f))
            BasicText(
                text = "$done of ${portions.size} revised",
                style = type.caption.copy(color = colors.textSecondary),
            )
        }
        Spacer(Modifier.height(8.dp))
        LinearProgress(
            progress = if (portions.isEmpty()) 0f else done.toFloat() / portions.size,
            color = subjectColor(subject),
        )
        Spacer(Modifier.height(10.dp))
        if (portions.isNotEmpty()) {
            GlassSurface(
                Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 3.dp),
            ) {
                Column {
                    portions.forEachIndexed { index, portion ->
                        PortionRow(
                            portion = portion,
                            notes = notes,
                            flashcardSets = flashcardSets,
                            onToggle = { onTogglePortion(portion.id, !portion.done) },
                            onUpdate = onUpdatePortion,
                            onDelete = { onDeletePortion(portion.id) },
                        )
                        if (index < portions.lastIndex) DividerLine()
                    }
                }
            }
            if (done > 0) {
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    BasicText(
                        text = "Clear finished",
                        style = type.caption.copy(color = colors.accentInk, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier
                            .clip(CircleShape)
                            .pressable(onClick = onClearDone)
                            .padding(8.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            AppTextField(
                value = newPortion,
                onValueChange = onNewPortionChange,
                label = "Add a portion",
                placeholder = "e.g. Chapters 1–3, past papers",
                modifier = Modifier.weight(1f),
                imeAction = androidx.compose.ui.text.input.ImeAction.Done,
                onImeAction = { if (newPortion.isNotBlank()) onAddPortion() },
                supporting = "${newPortion.length}/80",
            )
            AccentIconButton(
                icon = Icons.Filled.Add,
                contentDescription = "Add portion",
                onClick = { if (newPortion.isNotBlank()) onAddPortion() },
                size = 42.dp,
            )
        }
    }
}

@Composable
private fun PortionRow(
    portion: ExamPortionEntity,
    notes: List<NoteEntity>,
    flashcardSets: List<FlashcardSetEntity>,
    onToggle: () -> Unit,
    onUpdate: (ExamPortionEntity) -> Unit,
    onDelete: () -> Unit,
) {
    val colors = DF.colors
    val type = DF.type
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AnimatedCheck(checked = portion.status == "COMPLETED", onToggle = onToggle, size = 22.dp)
            Spacer(Modifier.width(11.dp))
            BasicText(
                text = portion.title,
                style = type.cardTitle.copy(
                    color = if (portion.status == "COMPLETED") colors.textTertiary else colors.textPrimary,
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                icon = Icons.Filled.Close,
                contentDescription = "Remove portion",
                onClick = onDelete,
                size = 30.dp,
                glass = false,
                tint = colors.textTertiary,
            )
        }
        Spacer(Modifier.height(7.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(SyllabusStatuses, key = { it.first }) { (status, label) ->
                AppChip(
                    label = label,
                    selected = portion.status == status,
                    onClick = { onUpdate(portion.copy(status = status)) },
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(SyllabusImportance, key = { it.first }) { (importance, label) ->
                AppChip(
                    label = label,
                    selected = portion.importance == importance,
                    onClick = { onUpdate(portion.copy(importance = importance)) },
                )
            }
        }
        if (notes.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    AppChip(
                        label = "No note",
                        selected = portion.noteId == null,
                        onClick = { onUpdate(portion.copy(noteId = null)) },
                    )
                }
                items(notes, key = { it.id }) { note ->
                    AppChip(
                        label = note.title,
                        selected = portion.noteId == note.id,
                        onClick = { onUpdate(portion.copy(noteId = note.id)) },
                    )
                }
            }
        }
        if (flashcardSets.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    AppChip(
                        label = "No deck",
                        selected = portion.flashcardSetId == null,
                        onClick = { onUpdate(portion.copy(flashcardSetId = null)) },
                    )
                }
                items(flashcardSets, key = { it.id }) { set ->
                    AppChip(
                        label = set.title,
                        selected = portion.flashcardSetId == set.id,
                        onClick = { onUpdate(portion.copy(flashcardSetId = set.id)) },
                    )
                }
            }
        }
    }
}

private val SyllabusStatuses = listOf(
    "NOT_STARTED" to "Not started",
    "LEARNING" to "Learning",
    "COMPLETED" to "Completed",
)

private val SyllabusImportance = listOf(
    1 to "Normal",
    2 to "Important",
    3 to "High priority",
)

@Composable
fun ExamEditorScreen(
    state: AppUiState,
    examId: Long?,
    onBack: () -> Unit,
    onSave: (ExamEntity, List<String>) -> Unit,
    onDelete: (Long) -> Unit,
) {
    val colors = DF.colors
    val type = DF.type
    val context = LocalContext.current
    val existing = examId?.let { id -> state.exams.firstOrNull { it.id == id } }
    var title by rememberSaveable(examId) { mutableStateOf(existing?.title.orEmpty()) }
    var subjectId by rememberSaveable(examId) { mutableStateOf(existing?.subjectId) }
    var examDate by rememberSaveable(examId) {
        mutableStateOf(existing?.examDate ?: LocalDate.now().toEpochDay())
    }
    var start by rememberSaveable(examId) { mutableIntStateOf(existing?.startMinutes ?: 9 * 60) }
    var end by rememberSaveable(examId) { mutableStateOf(existing?.endMinutes) }
    var location by rememberSaveable(examId) { mutableStateOf(existing?.location.orEmpty()) }
    var portionsText by rememberSaveable(examId) { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = if (existing == null) "New exam" else "Edit exam",
            onBack = onBack,
            eyebrow = "Exam timetable",
            actions = {
                if (existing != null) {
                    IconButton(
                        icon = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete exam",
                        onClick = { confirmDelete = true },
                        size = 40.dp,
                        tint = colors.danger,
                    )
                }
            },
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PagePadding),
        ) {
            AppTextField(
                value = title,
                onValueChange = {
                    if (it.length <= 70) title = it
                    error = null
                },
                label = "Exam",
                placeholder = "e.g. Linear Algebra Final",
                error = error,
                supporting = "${title.length}/70",
                imeAction = androidx.compose.ui.text.input.ImeAction.Next,
            )
            Spacer(Modifier.height(14.dp))
            AppTextField(
                value = location,
                onValueChange = { if (it.length <= 70) location = it },
                label = "Room or hall (optional)",
                placeholder = "e.g. Main Hall, Block B",
                leadingIcon = Icons.Outlined.LocationOn,
                imeAction = androidx.compose.ui.text.input.ImeAction.Done,
            )
            Spacer(Modifier.height(20.dp))
            FieldLabelExam("Subject")
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                item { AppChip("No subject", subjectId == null, onClick = { subjectId = null }) }
                items(state.subjects, key = { it.id }) { subject ->
                    AppChip(
                        label = subject.name,
                        selected = subjectId == subject.id,
                        onClick = { subjectId = subject.id },
                        dotColor = subjectColor(subject),
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            FieldLabelExam("Date")
            Spacer(Modifier.height(8.dp))
            SecondaryButton(
                label = longDateLabel(examDate),
                onClick = {
                    showDatePicker(context, LocalDate.ofEpochDay(examDate)) { examDate = it.toEpochDay() }
                },
                icon = Icons.Outlined.CalendarMonth,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(20.dp))
            FieldLabelExam("Time")
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(
                    label = DateUtils.timeLabel(context, start),
                    onClick = { showTimePicker(context, start) { start = it; error = null } },
                    icon = Icons.Outlined.Schedule,
                    modifier = Modifier.weight(1f),
                )
                SecondaryButton(
                    label = end?.let { DateUtils.timeLabel(context, it) } ?: "Add an end",
                    onClick = { showTimePicker(context, end ?: start + 120) { end = it; error = null } },
                    icon = Icons.Outlined.Schedule,
                    modifier = Modifier.weight(1f),
                )
                if (end != null) {
                    IconButton(
                        icon = Icons.Filled.Close,
                        contentDescription = "Clear end time",
                        onClick = { end = null },
                        size = 50.dp,
                        glass = false,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            BasicText(
                text = if (end == null || end!! > start) {
                    val until = end ?: start + 120
                    val duration = until - start
                    "Lasts ${duration / 60}h${if (duration % 60 == 0) "" else " ${duration % 60}m"}" +
                        (if (end == null) " (assumed)" else "")
                } else "End time must be after the start time",
                style = type.caption.copy(
                    color = if (end == null || end!! > start) colors.textTertiary else colors.danger,
                    fontSize = 10.sp,
                ),
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            if (existing == null) {
                Spacer(Modifier.height(22.dp))
                FieldLabelExam("Portions (optional)")
                Spacer(Modifier.height(8.dp))
                AppTextField(
                    value = portionsText,
                    onValueChange = { if (it.length <= 2000) portionsText = it },
                    label = "One topic per line",
                    placeholder = "Chapters 1–3\nDerivatives review\nPast papers",
                    singleLine = false,
                    minLines = 3,
                    maxLines = 7,
                    imeAction = androidx.compose.ui.text.input.ImeAction.Done,
                )
                Spacer(Modifier.height(6.dp))
                BasicText(
                    "Each line becomes a checkable portion you can tick off later.",
                    style = type.caption.copy(color = colors.textTertiary, fontSize = 10.sp),
                    modifier = Modifier.padding(start = 4.dp),
                )
            } else {
                Spacer(Modifier.height(20.dp))
                BasicText(
                    text = "Portions live on the exam's page — open the exam to add and tick them.",
                    style = type.caption.copy(color = colors.textTertiary, fontSize = 10.sp),
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
            Spacer(Modifier.height(28.dp))
        }
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = PagePadding, vertical = 12.dp)
                .navigationBarsPadding(),
        ) {
            PrimaryButton(
                label = if (existing == null) "Add exam" else "Save exam",
                onClick = {
                    val clean = title.trim()
                    if (clean.isBlank()) {
                        error = "Give this exam a name."
                    } else if (end != null && end!! <= start) {
                        error = "Choose an end time after the start."
                    } else {
                        error = null
                        val initialPortions = if (existing == null) {
                            portionsText.split('\n').map { it.trim() }.filter { it.isNotBlank() }
                        } else {
                            emptyList()
                        }
                        onSave(
                            ExamEntity(
                                id = existing?.id ?: 0L,
                                title = clean,
                                subjectId = subjectId,
                                examDate = examDate,
                                startMinutes = start,
                                endMinutes = end,
                                location = location.trim(),
                                createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                            ),
                            initialPortions,
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (confirmDelete && existing != null) {
        ConfirmDialog(
            title = "Remove this exam?",
            message = "\"${existing.title}\" and its portions will disappear from your exams.",
            confirmLabel = "Remove exam",
            onConfirm = {
                confirmDelete = false
                onDelete(existing.id)
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun FieldLabelExam(text: String) {
    BasicText(
        text = text,
        style = DF.type.caption.copy(color = DF.colors.textSecondary, fontWeight = FontWeight.Medium),
        modifier = Modifier.padding(start = 4.dp),
    )
}
