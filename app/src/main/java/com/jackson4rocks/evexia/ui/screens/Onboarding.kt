package com.jackson4rocks.evexia.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jackson4rocks.evexia.data.IdentityField
import com.jackson4rocks.evexia.ui.AppUiState
import com.jackson4rocks.evexia.ui.components.AccentIconButton
import com.jackson4rocks.evexia.ui.components.AppTextField
import com.jackson4rocks.evexia.ui.components.BrandMark
import com.jackson4rocks.evexia.ui.components.ConfirmDialog
import com.jackson4rocks.evexia.ui.components.Icon
import com.jackson4rocks.evexia.ui.components.PagePadding
import com.jackson4rocks.evexia.ui.components.PersonAvatar
import com.jackson4rocks.evexia.ui.components.PrimaryButton
import com.jackson4rocks.evexia.ui.components.ScreenHeader
import com.jackson4rocks.evexia.ui.components.SegmentedControl
import com.jackson4rocks.evexia.ui.components.SecondaryButton
import com.jackson4rocks.evexia.ui.components.StudentIdCard
import com.jackson4rocks.evexia.ui.components.pressable
import com.jackson4rocks.evexia.ui.components.readableInk
import com.jackson4rocks.evexia.ui.theme.AccentChoices
import com.jackson4rocks.evexia.ui.theme.DF
import com.jackson4rocks.evexia.ui.theme.LocalReduceMotion
import com.jackson4rocks.evexia.util.EvexiaBackup
import com.jackson4rocks.evexia.util.FileStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * First-launch flow: welcome → student card → theming → typed farewell,
 * after which the dashboard opens for good.
 */
@Composable
fun OnboardingFlow(
    state: AppUiState,
    onSetTheme: (String) -> Unit,
    onSetAccent: (String) -> Unit,
    onImportBackup: (Uri) -> Unit,
    onSaveIdentityFields: (Map<IdentityField, String>) -> Unit,
    onSaveProfileImage: (String?) -> Unit,
    onSaveSchoolLogo: (String?) -> Unit,
    onComplete: () -> Unit,
) {
    val reduceMotion = LocalReduceMotion.current
    var step by rememberSaveable { mutableStateOf(0) }

    BackHandler(enabled = step in 1..2) { step -= 1 }

    AnimatedContent(
        targetState = step,
        transitionSpec = {
            if (reduceMotion) {
                fadeIn(tween(90)).togetherWith(fadeOut(tween(90)))
            } else {
                val forward = targetState > 0
                (
                    fadeIn(tween(240)) + slideInHorizontally(tween(280)) { full ->
                        if (forward) full / 14 else -full / 14
                    }
                    ).togetherWith(
                    fadeOut(tween(150)) + slideOutHorizontally(tween(220)) { full ->
                        if (forward) -full / 20 else full / 20
                    },
                )
            }
        },
        label = "onboarding",
    ) { current ->
        when (current) {
            0 -> WelcomeStep(onNext = { step = 1 })
            1 -> StudentIdStep(
                state = state,
                onBack = { step = 0 },
                onSaveIdentityFields = onSaveIdentityFields,
                onSaveProfileImage = onSaveProfileImage,
                onSaveSchoolLogo = onSaveSchoolLogo,
                onContinue = { step = 2 },
            )
            2 -> ThemeStep(
                state = state,
                onBack = { step = 1 },
                onSetTheme = onSetTheme,
                onSetAccent = onSetAccent,
                onImportBackup = onImportBackup,
                onContinue = { step = 3 },
            )
            else -> FarewellStep(onComplete = onComplete)
        }
    }
}

/* ---------- Step 1 · Welcome ---------- */

@Composable
private fun WelcomeStep(onNext: () -> Unit) {
    val colors = DF.colors
    val type = DF.type
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        BrandMark(size = 96.dp)
        Spacer(Modifier.height(24.dp))
        BasicText(
            text = "Welcome to Evexia!",
            style = type.sectionTitle.copy(color = colors.textPrimary, fontSize = 26.sp, lineHeight = 32.sp),
        )
        Spacer(Modifier.height(8.dp))
        BasicText(
            text = "An app for managing studies!",
            style = type.serifItalic.copy(color = colors.textSecondary, fontSize = 16.sp, lineHeight = 22.sp),
        )
        Spacer(Modifier.height(64.dp))
        AccentIconButton(
            icon = Icons.Filled.ArrowForward,
            contentDescription = "Continue",
            onClick = onNext,
            size = 56.dp,
        )
        Spacer(Modifier.height(12.dp))
        BasicText(
            text = "Timetable · Tasks · Notes · Exams · AI",
            style = type.caption.copy(color = colors.textTertiary, fontSize = 10.5.sp),
        )
        Spacer(Modifier.weight(1f))
        BasicText(
            text = "3 QUICK STEPS · UNDER A MINUTE",
            style = type.label.copy(color = colors.textTertiary, fontSize = 8.sp),
            modifier = Modifier.padding(bottom = 22.dp),
        )
    }
}

/* ---------- Step 2 · Student card ---------- */

@Composable
private fun StudentIdStep(
    state: AppUiState,
    onBack: () -> Unit,
    onSaveIdentityFields: (Map<IdentityField, String>) -> Unit,
    onSaveProfileImage: (String?) -> Unit,
    onSaveSchoolLogo: (String?) -> Unit,
    onContinue: () -> Unit,
) {
    val colors = DF.colors
    val type = DF.type
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = state.preferences
    var name by rememberSaveable { mutableStateOf(prefs.displayName) }
    var school by rememberSaveable { mutableStateOf(prefs.schoolName) }
    var idNumber by rememberSaveable { mutableStateOf(prefs.identityNumber) }
    var program by rememberSaveable { mutableStateOf(prefs.program) }
    var year by rememberSaveable { mutableStateOf(prefs.year) }
    var email by rememberSaveable { mutableStateOf(prefs.schoolEmail) }
    var blood by rememberSaveable { mutableStateOf(prefs.bloodGroup) }
    var emergency by rememberSaveable { mutableStateOf(prefs.emergencyContact) }
    var profilePath by rememberSaveable { mutableStateOf(prefs.profileImagePath) }
    var logoPath by rememberSaveable { mutableStateOf(prefs.schoolLogoPath) }

    val profilePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = FileStore.copyProfileImage(context, uri, "student")
                if (saved != null) {
                    profilePath = saved.absolutePath
                    onSaveProfileImage(saved.absolutePath)
                }
            }
        }
    }
    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = FileStore.copyProfileImage(context, uri, "school")
                if (saved != null) {
                    logoPath = saved.absolutePath
                    onSaveSchoolLogo(saved.absolutePath)
                }
            }
        }
    }

    val values = buildMap<IdentityField, String> {
        if (name.isNotBlank()) put(IdentityField.NAME, name.trim())
        if (school.isNotBlank()) put(IdentityField.SCHOOL, school.trim())
        if (idNumber.isNotBlank()) put(IdentityField.ID_NUMBER, idNumber.trim())
        if (program.isNotBlank()) put(IdentityField.PROGRAM, program.trim())
        if (year.isNotBlank()) put(IdentityField.YEAR, year.trim())
        if (email.isNotBlank()) put(IdentityField.SCHOOL_EMAIL, email.trim())
        if (blood.isNotBlank()) put(IdentityField.BLOOD_GROUP, blood.trim())
        if (emergency.isNotBlank()) put(IdentityField.EMERGENCY_CONTACT, emergency.trim())
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(title = "Your student card", onBack = onBack, eyebrow = "Setup · step 1 of 3")
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PagePadding),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PersonAvatar(
                    name = name.ifBlank { "Your name" },
                    path = profilePath,
                    size = 54.dp,
                    fill = colors.accent,
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    BasicText("Your photo", style = type.cardTitle.copy(color = colors.textPrimary))
                    BasicText(
                        text = if (profilePath == null) "Shown proudly on the card" else "Looking good",
                        style = type.caption.copy(color = colors.textSecondary),
                    )
                }
                Spacer(Modifier.width(4.dp))
                SecondaryButton(
                    label = if (profilePath == null) "Add" else "Change",
                    onClick = { profilePicker.launch("image/*") },
                    modifier = Modifier.width(86.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            BasicText(
                text = "LIVE PREVIEW · UPDATES AS YOU TYPE",
                style = type.label.copy(color = colors.textTertiary, fontSize = 7.5.sp, letterSpacing = 1.2.sp),
                modifier = Modifier.padding(start = 4.dp),
            )
            Spacer(Modifier.height(8.dp))
            StudentIdCard(
                preferences = prefs.copy(
                    displayName = name,
                    schoolName = school,
                    identityNumber = idNumber,
                    program = program,
                    year = year,
                    schoolEmail = email,
                    profileImagePath = profilePath,
                    schoolLogoPath = logoPath,
                    bloodGroup = blood,
                    emergencyContact = emergency,
                ),
            )
            Spacer(Modifier.height(24.dp))
            AppTextField(
                value = name,
                onValueChange = { if (it.length <= 60) name = it },
                label = "Display name",
                placeholder = "Your name",
                imeAction = ImeAction.Next,
            )
            Spacer(Modifier.height(12.dp))
            AppTextField(
                value = school,
                onValueChange = { if (it.length <= 80) school = it },
                label = "School",
                placeholder = "School or university",
                imeAction = ImeAction.Next,
            )
            Spacer(Modifier.height(12.dp))
            AppTextField(
                value = idNumber,
                onValueChange = { if (it.length <= 40) idNumber = it },
                label = "Student number",
                placeholder = "e.g. 2026-00142",
                imeAction = ImeAction.Next,
            )
            Spacer(Modifier.height(12.dp))
            AppTextField(
                value = program,
                onValueChange = { if (it.length <= 80) program = it },
                label = "Favourite subjects",
                placeholder = "e.g. Mathematics, Physics",
                imeAction = ImeAction.Next,
            )
            Spacer(Modifier.height(12.dp))
            AppTextField(
                value = year,
                onValueChange = { if (it.length <= 30) year = it },
                label = "Year / level",
                placeholder = "e.g. Year 2",
                imeAction = ImeAction.Next,
            )
            Spacer(Modifier.height(12.dp))
            AppTextField(
                value = email,
                onValueChange = { if (it.length <= 100) email = it },
                label = "School email",
                placeholder = "you@school.edu",
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Done,
            )
            Spacer(Modifier.height(10.dp))
            BasicText("Blood group (optional)", style = type.caption.copy(color = colors.textSecondary, fontSize = 8.sp))
            Spacer(Modifier.width(10.dp))
            AppTextField(
                value = blood,
                onValueChange = { if (it.length <= 8) blood = it },
                label = "Blood group (optional)",
                placeholder = "e.g. O+",
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Next,
            )
            Spacer(Modifier.height(10.dp))
            AppTextField(
                value = emergency,
                onValueChange = { if (it.length <= 40) emergency = it },
                label = "Emergency contact (optional)",
                placeholder = "Name and number",
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Next,
            )
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                PersonAvatar(
                    name = school.ifBlank { "S" },
                    path = logoPath,
                    size = 38.dp,
                    fill = colors.accentSoft,
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    BasicText("School logo", style = type.cardTitle.copy(color = colors.textPrimary))
                    BasicText(
                        text = if (logoPath == null) {
                            "Optional · shown on your student card"
                        } else {
                            "Logo added to your student card"
                        },
                        style = type.caption.copy(color = colors.textSecondary),
                    )
                }
                if (logoPath != null) {
                    SecondaryButton(
                        label = "Remove",
                        onClick = {
                            logoPath = null
                            onSaveSchoolLogo(null)
                        },
                        modifier = Modifier.width(80.dp),
                        danger = true,
                    )
                    Spacer(Modifier.width(6.dp))
                }
                SecondaryButton(
                    label = if (logoPath == null) "Add" else "Change",
                    onClick = { logoPicker.launch("image/*") },
                    modifier = Modifier.width(80.dp),
                )
            }
            Spacer(Modifier.height(24.dp))
        }
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = PagePadding, vertical = 12.dp)
                .navigationBarsPadding(),
        ) {
            PrimaryButton(
                label = "Save and continue",
                onClick = {
                    if (values.isNotEmpty()) onSaveIdentityFields(values)
                    onContinue()
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/* ---------- Step 3 · Theming ---------- */

@Composable
private fun ThemeStep(
    state: AppUiState,
    onBack: () -> Unit,
    onSetTheme: (String) -> Unit,
    onSetAccent: (String) -> Unit,
    onImportBackup: (Uri) -> Unit,
    onContinue: () -> Unit,
) {
    val colors = DF.colors
    val type = DF.type
    val prefs = state.preferences
    var pendingBackupImport by remember { mutableStateOf<Uri?>(null) }
    val importBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
        onResult = { uri -> pendingBackupImport = uri },
    )

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(title = "Make it yours", onBack = onBack, eyebrow = "Setup · step 2 of 3")
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PagePadding),
        ) {
            BasicText(
                text = "Theme",
                style = type.caption.copy(color = colors.textSecondary, fontWeight = FontWeight.Medium),
                modifier = Modifier.padding(start = 4.dp),
            )
            Spacer(Modifier.height(8.dp))
            SegmentedControl(
                items = listOf("System", "Light", "Dark", "AMOLED"),
                selectedIndex = when (prefs.themeMode) {
                    "LIGHT" -> 1
                    "DARK" -> 2
                    "AMOLED" -> 3
                    else -> 0
                },
                onSelected = { onSetTheme(listOf("SYSTEM", "LIGHT", "DARK", "AMOLED")[it]) },
            )
            Spacer(Modifier.height(22.dp))
            BasicText(
                text = "Accent",
                style = type.caption.copy(color = colors.textSecondary, fontWeight = FontWeight.Medium),
                modifier = Modifier.padding(start = 4.dp),
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                AccentChoices.forEach { choice ->
                    val selected = prefs.accent == choice.id
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(choice.fill)
                            .border(
                                if (selected) 2.dp else 1.dp,
                                if (selected) colors.textPrimary else colors.border,
                                CircleShape,
                            )
                            .pressable { onSetAccent(choice.id) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = choice.label,
                                tint = choice.fill.readableInk(),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            BasicText(
                text = "Already have an Evexia backup?",
                style = type.caption.copy(color = colors.textSecondary, fontWeight = FontWeight.Medium),
                modifier = Modifier.padding(start = 4.dp),
            )
            BasicText(
                text = "Restore your saved data and settings from a backup file.",
                style = type.caption.copy(color = colors.textTertiary),
                modifier = Modifier.padding(start = 4.dp, top = 2.dp, bottom = 9.dp),
            )
            SecondaryButton(
                label = "Restore backup",
                onClick = {
                    importBackup.launch(arrayOf(EvexiaBackup.MIME_TYPE, "application/zip", "*/*"))
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(22.dp))
            BasicText(
                text = "Timetables, tasks, notes, flashcards, exams and Evexia AI — tuned to live quietly on your phone.",
                style = type.caption.copy(color = colors.textTertiary),
                modifier = Modifier.padding(start = 4.dp),
            )
            Spacer(Modifier.height(28.dp))
        }
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = PagePadding, vertical = 12.dp)
                .navigationBarsPadding(),
        ) {
            PrimaryButton(label = "Continue", onClick = onContinue, modifier = Modifier.fillMaxWidth())
        }
    }
    pendingBackupImport?.let { uri ->
        ConfirmDialog(
            title = "Restore this backup?",
            message = "Your current Evexia records and settings will be replaced by the selected backup.",
            confirmLabel = "Restore backup",
            onConfirm = {
                pendingBackupImport = null
                onImportBackup(uri)
            },
            onDismiss = { pendingBackupImport = null },
        )
    }
}

/* ---------- Step 4 · Typed thank-you splash ---------- */

private val FAREWELL_TEXT = "Thank you for choosing us :)"

@Composable
private fun FarewellStep(onComplete: () -> Unit) {
    val colors = DF.colors
    val type = DF.type
    var typed by rememberSaveable { mutableStateOf("") }
    var caretOn by rememberSaveable { mutableStateOf(true) }
    var finished by rememberSaveable { mutableStateOf(false) }
    // Type out the text character by character
    LaunchedEffect(Unit) {
        // Phase 1: type characters
        for (i in FAREWELL_TEXT.indices) {
            typed = FAREWELL_TEXT.take(i + 1)
            delay(45)
        }
        // Phase 2: blink caret 3 times
        for (i in 1..3) {
            caretOn = false
            delay(150)
            caretOn = true
            delay(150)
        }
        // Phase 3: small pause then complete
        delay(200)
        finished = true
        onComplete()
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        BrandMark(size = 64.dp)
        Spacer(Modifier.height(30.dp))
        BasicText(
            text = typed + if (!finished || caretOn) "▌" else "",
            style = type.serifItalic.copy(color = colors.textPrimary, fontSize = 21.sp, lineHeight = 30.sp),
        )
        if (finished) {
            Spacer(Modifier.height(18.dp))
            BasicText(
                text = "Opening your dashboard…",
                style = type.caption.copy(color = colors.textTertiary, fontSize = 11.sp),
            )
        }
        Spacer(Modifier.weight(1f))
    }
}
