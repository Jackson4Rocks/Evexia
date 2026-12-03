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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jackson4rocks.evexia.data.AssessmentEntity
import com.jackson4rocks.evexia.ui.AppUiState
import com.jackson4rocks.evexia.ui.components.AppChip
import com.jackson4rocks.evexia.ui.components.AppTextField
import com.jackson4rocks.evexia.ui.components.BottomContentPadding
import com.jackson4rocks.evexia.ui.components.GlassSurface
import com.jackson4rocks.evexia.ui.components.IconButton
import com.jackson4rocks.evexia.ui.components.PrimaryButton
import com.jackson4rocks.evexia.ui.components.ScreenHeader
import com.jackson4rocks.evexia.ui.components.SecondaryButton
import com.jackson4rocks.evexia.ui.theme.DF
import com.jackson4rocks.evexia.util.DateUtils
import com.jackson4rocks.evexia.util.showDatePicker
import java.time.LocalDate

@Composable
fun AcademicRecordsScreen(
    state: AppUiState,
    initialSubjectId: Long?,
    onBack: () -> Unit,
    onRecordAttendance: (subjectId: Long, date: Long, attended: Boolean) -> Unit,
    onSaveAssessment: (AssessmentEntity) -> Unit,
    onDeleteAssessment: (Long) -> Unit,
    onDeleteAttendance: (Long) -> Unit,
) {
    val colors = DF.colors
    val type = DF.type
    val context = androidx.compose.ui.platform.LocalContext.current
    var subjectId by rememberSaveable(initialSubjectId) {
        mutableStateOf(initialSubjectId ?: state.subjects.firstOrNull()?.id)
    }
    val subject = state.subject(subjectId)
    val attendance = state.attendanceRecords.filter { it.subjectId == subjectId }
    val assessments = state.assessments.filter { it.subjectId == subjectId }
    val today = LocalDate.now()
    val todayAttendance = attendance.firstOrNull { it.dateEpochDay == today.toEpochDay() }
    val attendancePercent = if (attendance.isEmpty()) 0 else
        (attendance.count { it.attended } * 100 / attendance.size)
    var title by rememberSaveable(subjectId) { mutableStateOf("") }
    var score by rememberSaveable(subjectId) { mutableStateOf("") }
    var maxScore by rememberSaveable(subjectId) { mutableStateOf("100") }
    var assessmentDate by rememberSaveable(subjectId) { mutableLongStateOf(today.toEpochDay()) }
    val parsedScore = score.toDoubleOrNull()
    val parsedMax = maxScore.toDoubleOrNull()
    val validScore = title.isNotBlank() && parsedScore != null && parsedMax != null &&
        parsedMax > 0 && parsedScore in 0.0..parsedMax

    Column(Modifier.fillMaxSize().padding(bottom = BottomContentPadding)) {
        ScreenHeader(title = "Academic records", onBack = onBack, eyebrow = "Attendance & progress")
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            if (state.subjects.isEmpty()) {
                BasicText(
                    "Create a subject first to start tracking attendance and assessments.",
                    style = type.bodySmall.copy(color = colors.textSecondary),
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(state.subjects, key = { it.id }) { item ->
                        AppChip(
                            label = item.name,
                            selected = subjectId == item.id,
                            onClick = { subjectId = item.id },
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                subject?.let { selected ->
                    GlassSurface(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                BasicText(
                                    "ATTENDANCE",
                                    style = type.label.copy(color = colors.textTertiary, letterSpacing = 1.sp),
                                )
                                BasicText(
                                    "$attendancePercent%",
                                    style = type.numeric.copy(color = colors.textPrimary, fontSize = 34.sp),
                                )
                                BasicText(
                                    "${attendance.count { it.attended }} of ${attendance.size} days present",
                                    style = type.caption.copy(color = colors.textSecondary),
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                BasicText(
                                    todayAttendance?.let { if (it.attended) "Present today" else "Absent today" }
                                        ?: "Mark today",
                                    style = type.caption.copy(color = colors.textSecondary),
                                )
                                Spacer(Modifier.height(7.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    AppChip(
                                        label = "Present",
                                        selected = todayAttendance?.attended == true,
                                        onClick = { onRecordAttendance(selected.id, today.toEpochDay(), true) },
                                    )
                                    AppChip(
                                        label = "Absent",
                                        selected = todayAttendance?.attended == false,
                                        onClick = { onRecordAttendance(selected.id, today.toEpochDay(), false) },
                                    )
                                }
                            }
                        }
                    }
                    if (attendance.isNotEmpty()) {
                        Spacer(Modifier.height(9.dp))
                        BasicText(
                            "Recent attendance · one record per subject per day",
                            style = type.caption.copy(color = colors.textTertiary),
                        )
                        Spacer(Modifier.height(6.dp))
                        GlassSurface(Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 3.dp)) {
                            Column {
                                attendance.take(10).forEach { record ->
                                    Row(
                                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        BasicText(
                                            DateUtils.shortDate(LocalDate.ofEpochDay(record.dateEpochDay)),
                                            style = type.bodySmall.copy(color = colors.textPrimary),
                                            modifier = Modifier.weight(1f),
                                        )
                                        BasicText(
                                            if (record.attended) "Present" else "Absent",
                                            style = type.caption.copy(
                                                color = if (record.attended) colors.accentInk else colors.danger,
                                            ),
                                        )
                                        IconButton(
                                            icon = Icons.Filled.DeleteOutline,
                                            contentDescription = "Delete attendance record",
                                            onClick = { onDeleteAttendance(record.id) },
                                            size = 30.dp,
                                            glass = false,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(20.dp))
                    BasicText("Assessments", style = type.cardTitle.copy(color = colors.textPrimary))
                    Spacer(Modifier.height(8.dp))
                    AppTextField(
                        value = title,
                        onValueChange = { title = it.take(80) },
                        label = "Assessment name",
                        placeholder = "e.g. Biology midterm",
                    )
                    Spacer(Modifier.height(9.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppTextField(
                            value = score,
                            onValueChange = { score = it.take(8) },
                            label = "Score",
                            placeholder = "0",
                            modifier = Modifier.weight(1f),
                            keyboardType = KeyboardType.Decimal,
                        )
                        AppTextField(
                            value = maxScore,
                            onValueChange = { maxScore = it.take(8) },
                            label = "Out of",
                            placeholder = "100",
                            modifier = Modifier.weight(1f),
                            keyboardType = KeyboardType.Decimal,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    SecondaryButton(
                        label = "Date · ${DateUtils.shortDate(LocalDate.ofEpochDay(assessmentDate))}",
                        onClick = {
                            showDatePicker(context, LocalDate.ofEpochDay(assessmentDate)) {
                                assessmentDate = it.toEpochDay()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    PrimaryButton(
                        label = "Save assessment",
                        icon = Icons.Outlined.Assessment,
                        onClick = {
                            onSaveAssessment(
                                AssessmentEntity(
                                    subjectId = selected.id,
                                    title = title.trim(),
                                    assessmentDate = assessmentDate,
                                    score = parsedScore ?: 0.0,
                                    maxScore = parsedMax ?: 0.0,
                                ),
                            )
                            title = ""
                            score = ""
                            maxScore = "100"
                            assessmentDate = today.toEpochDay()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = validScore,
                    )
                    if (assessments.isNotEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        BasicText("RESULTS", style = type.label.copy(color = colors.textTertiary))
                        Spacer(Modifier.height(7.dp))
                        GlassSurface(Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 3.dp)) {
                            Column {
                                assessments.take(20).forEach { result ->
                                    Row(
                                        Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            BasicText(
                                                result.title,
                                                style = type.bodySmall.copy(
                                                    color = colors.textPrimary,
                                                    fontWeight = FontWeight.Medium,
                                                ),
                                            )
                                            BasicText(
                                                DateUtils.shortDate(LocalDate.ofEpochDay(result.assessmentDate)),
                                                style = type.caption.copy(color = colors.textTertiary),
                                            )
                                        }
                                        BasicText(
                                            "${result.score}/${result.maxScore} · ${(result.score / result.maxScore * 100).toInt()}%",
                                            style = type.caption.copy(color = colors.accentInk),
                                        )
                                        IconButton(
                                            icon = Icons.Filled.DeleteOutline,
                                            contentDescription = "Delete assessment",
                                            onClick = { onDeleteAssessment(result.id) },
                                            size = 30.dp,
                                            glass = false,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}
