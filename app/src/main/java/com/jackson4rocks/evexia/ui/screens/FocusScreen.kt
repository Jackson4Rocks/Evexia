package com.jackson4rocks.evexia.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jackson4rocks.evexia.data.FocusSessionEntity
import com.jackson4rocks.evexia.ui.AppUiState
import com.jackson4rocks.evexia.ui.components.AppChip
import com.jackson4rocks.evexia.ui.components.AppTextField
import com.jackson4rocks.evexia.ui.components.BottomContentPadding
import com.jackson4rocks.evexia.ui.components.DividerLine
import com.jackson4rocks.evexia.ui.components.GlassSurface
import com.jackson4rocks.evexia.ui.components.LinearProgress
import com.jackson4rocks.evexia.ui.components.PrimaryButton
import com.jackson4rocks.evexia.ui.components.ScreenHeader
import com.jackson4rocks.evexia.ui.components.SecondaryButton
import com.jackson4rocks.evexia.ui.theme.DF
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun FocusScreen(
    state: AppUiState,
    onBack: () -> Unit,
    onStart: (plannedMinutes: Int, breakMinutes: Int, subjectId: Long?, taskId: Long?) -> Unit,
    onFinish: (Long) -> Unit,
) {
    val colors = DF.colors
    val type = DF.type
    val active = remember(state.focusSessions) {
        state.focusSessions.firstOrNull { it.endedAt == null }
    }
    var selectedMinutes by rememberSaveable { mutableIntStateOf(25) }
    var selectedBreak by rememberSaveable { mutableIntStateOf(5) }
    var customMinutes by rememberSaveable { mutableStateOf("") }
    var selectedSubjectId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedTaskId by rememberSaveable { mutableStateOf<Long?>(null) }
    var now by remember(active?.id) { mutableLongStateOf(System.currentTimeMillis()) }
    val activeDeadline = active?.let { it.startedAt + it.plannedMinutes * 60_000L }
    val remaining = activeDeadline?.let { (it - now).coerceAtLeast(0L) } ?: 0L

    LaunchedEffect(active?.id) {
        if (active == null) return@LaunchedEffect
        while (true) {
            now = System.currentTimeMillis()
            val deadline = active.startedAt + active.plannedMinutes * 60_000L
            if (now >= deadline) {
                onFinish(active.id)
                break
            }
            delay(1_000)
        }
    }

    val finishedSessions = remember(state.focusSessions) {
        state.focusSessions.filter { it.endedAt != null }
    }
    val zone = ZoneId.systemDefault()
    val todayStart = LocalDate.now().atStartOfDay(zone).toInstant().toEpochMilli()
    val weekStart = LocalDate.now().with(DayOfWeek.MONDAY).atStartOfDay(zone).toInstant().toEpochMilli()
    val todayMinutes = finishedSessions
        .filter { it.endedAt!! >= todayStart }
        .sumOf { ((it.endedAt!! - it.startedAt).coerceAtLeast(0) / 60_000L).toInt() }
    val weekMinutes = finishedSessions
        .filter { it.endedAt!! >= weekStart }
        .sumOf { ((it.endedAt!! - it.startedAt).coerceAtLeast(0) / 60_000L).toInt() }

    Column(Modifier.fillMaxSize().padding(bottom = BottomContentPadding)) {
        ScreenHeader(title = "Focus mode", onBack = onBack, eyebrow = "Time well spent")
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            if (active != null) {
                val progress = 1f - remaining.toFloat() / (active.plannedMinutes * 60_000L)
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    strong = true,
                    contentPadding = PaddingValues(22.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        BasicText(
                            text = "FOCUS SESSION",
                            style = type.label.copy(color = colors.accentInk, letterSpacing = 1.2.sp),
                        )
                        Spacer(Modifier.height(14.dp))
                        BasicText(
                            text = remaining.toTimerLabel(),
                            style = type.numeric.copy(color = colors.textPrimary, fontSize = 58.sp, lineHeight = 62.sp),
                        )
                        Spacer(Modifier.height(10.dp))
                        LinearProgress(progress = progress, color = colors.accent)
                        Spacer(Modifier.height(11.dp))
                        val task = active.taskId?.let { id -> state.tasks.firstOrNull { it.id == id } }
                        BasicText(
                            text = task?.title ?: state.subjectName(active.subjectId) ?: "A quiet focus block",
                            style = type.body.copy(color = colors.textSecondary, fontWeight = FontWeight.Medium),
                        )
                        Spacer(Modifier.height(18.dp))
                        SecondaryButton(
                            label = "End session",
                            onClick = { onFinish(active.id) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(6.dp))
                        BasicText(
                            text = "A ${active.breakMinutes}-minute break is ready when you finish.",
                            style = type.caption.copy(color = colors.textTertiary),
                        )
                    }
                }
            } else {
                BasicText("Choose a session", style = type.cardTitle.copy(color = colors.textPrimary))
                Spacer(Modifier.height(9.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(listOf(25 to "25 min", 50 to "50 min")) { (minutes, label) ->
                        AppChip(
                            label = label,
                            selected = selectedMinutes == minutes && customMinutes.isBlank(),
                            onClick = {
                                selectedMinutes = minutes
                                customMinutes = ""
                            },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                AppTextField(
                    value = customMinutes,
                    onValueChange = { value ->
                        if (value.length <= 3 && value.all(Char::isDigit)) customMinutes = value
                    },
                    label = "Custom focus length",
                    placeholder = "Minutes · 1–240",
                    keyboardType = KeyboardType.Number,
                )
                Spacer(Modifier.height(14.dp))
                BasicText("Break", style = type.caption.copy(color = colors.textSecondary))
                Spacer(Modifier.height(7.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(listOf(0 to "No break", 5 to "5 min", 10 to "10 min", 15 to "15 min")) { (minutes, label) ->
                        AppChip(label = label, selected = selectedBreak == minutes, onClick = { selectedBreak = minutes })
                    }
                }
                Spacer(Modifier.height(16.dp))
                BasicText("Link this session", style = type.cardTitle.copy(color = colors.textPrimary))
                Spacer(Modifier.height(7.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    item {
                        AppChip(
                            label = "No task",
                            selected = selectedTaskId == null,
                            onClick = { selectedTaskId = null },
                        )
                    }
                    items(state.tasks.filterNot { it.completed }, key = { it.id }) { task ->
                        AppChip(
                            label = task.title,
                            selected = selectedTaskId == task.id,
                            onClick = {
                                selectedTaskId = task.id
                                selectedSubjectId = task.subjectId
                            },
                        )
                    }
                }
                Spacer(Modifier.height(7.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    item {
                        AppChip(
                            label = "No subject",
                            selected = selectedSubjectId == null,
                            onClick = { selectedSubjectId = null },
                        )
                    }
                    items(state.subjects, key = { it.id }) { subject ->
                        AppChip(
                            label = subject.name,
                            selected = selectedSubjectId == subject.id,
                            onClick = { selectedSubjectId = subject.id },
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                val minutes = customMinutes.toIntOrNull() ?: selectedMinutes
                PrimaryButton(
                    label = "Start focus",
                    icon = Icons.Outlined.Timer,
                    onClick = {
                        onStart(
                            minutes.coerceIn(1, 240),
                            selectedBreak,
                            selectedSubjectId,
                            selectedTaskId,
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = minutes in 1..240,
                )
            }

            Spacer(Modifier.height(22.dp))
            BasicText("Focus history", style = type.cardTitle.copy(color = colors.textPrimary))
            Spacer(Modifier.height(8.dp))
            GlassSurface(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        BasicText("Today", style = type.caption.copy(color = colors.textTertiary))
                        BasicText(todayMinutes.toDurationLabel(), style = type.cardTitle.copy(color = colors.textPrimary))
                    }
                    Column(Modifier.weight(1f)) {
                        BasicText("This week", style = type.caption.copy(color = colors.textTertiary))
                        BasicText(weekMinutes.toDurationLabel(), style = type.cardTitle.copy(color = colors.textPrimary))
                    }
                }
                if (finishedSessions.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    DividerLine()
                    finishedSessions.take(5).forEach { session ->
                        val linkedTask = session.taskId?.let { id -> state.tasks.firstOrNull { it.id == id } }
                        val title = linkedTask?.title ?: state.subjectName(session.subjectId) ?: "Focus session"
                        BasicText(
                            text = "$title · ${((session.endedAt!! - session.startedAt) / 60_000L).toInt().toDurationLabel()}",
                            style = type.caption.copy(color = colors.textSecondary),
                            modifier = Modifier.padding(vertical = 5.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

private fun Long.toTimerLabel(): String {
    val totalSeconds = (this / 1_000L).coerceAtLeast(0L)
    return "%02d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

private fun Int.toDurationLabel(): String =
    if (this < 60) "$this min" else "${this / 60}h ${this % 60}m"
