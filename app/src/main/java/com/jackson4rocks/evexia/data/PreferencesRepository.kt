package com.jackson4rocks.evexia.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.json.JSONObject

private val Context.docFlowDataStore: DataStore<Preferences> by preferencesDataStore(name = "docflow_preferences")

enum class IdentityField {
    NAME,
    SCHOOL,
    ID_NUMBER,
    PROGRAM,
    YEAR,
    BLOOD_GROUP,
    EMERGENCY_CONTACT,
    SCHOOL_EMAIL,
}

data class AppPreferences(
    val onboardingComplete: Boolean = true,
    val displayName: String = "Student",
    val schoolName: String = "",
    val identityNumber: String = "",
    val program: String = "",
    val year: String = "",
    val bloodGroup: String = "",
    val emergencyContact: String = "",
    val schoolEmail: String = "",
    val profileImagePath: String? = null,
    val schoolLogoPath: String? = null,
    val themeMode: String = "SYSTEM",
    val accent: String = "MINT",
    val launcherIcon: String = "AUTO",
    val privacyLock: Boolean = false,
    val reduceMotion: Boolean = false,
    val weekStartsMonday: Boolean = true,
    val showWeekends: Boolean = false,
    val remindersEnabled: Boolean = true,
    val reminderLead: Int = 30,
    val pdfPageSize: String = "A4",
    val scanFilter: String = "ENHANCE",
    val printMonochrome: Boolean = false,
    val showCompletedTasks: Boolean = false,
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val onboarded = booleanPreferencesKey("onboarding_complete")
        val displayName = stringPreferencesKey("display_name")
        val school = stringPreferencesKey("school")
        val idNumber = stringPreferencesKey("id_number")
        val program = stringPreferencesKey("program")
        val year = stringPreferencesKey("year")
        val bloodGroup = stringPreferencesKey("blood_group")
        val emergency = stringPreferencesKey("emergency")
        val schoolEmail = stringPreferencesKey("school_email")
        val profilePath = stringPreferencesKey("profile_path")
        val logoPath = stringPreferencesKey("logo_path")
        val theme = stringPreferencesKey("theme")
        val accent = stringPreferencesKey("accent")
        val launcherIcon = stringPreferencesKey("launcher_icon")
        val privacyLock = booleanPreferencesKey("privacy_lock")
        val reduceMotion = booleanPreferencesKey("reduce_motion")
        val weekMonday = booleanPreferencesKey("week_monday")
        val showWeekends = booleanPreferencesKey("show_weekends")
        val reminders = booleanPreferencesKey("reminders")
        val reminderLead = intPreferencesKey("reminder_lead")
        val pageSize = stringPreferencesKey("page_size")
        val scanFilter = stringPreferencesKey("scan_filter")
        val printMonochrome = booleanPreferencesKey("print_monochrome")
        val showCompleted = booleanPreferencesKey("show_completed")
    }

    init {
        // One-time migration for installs that predate the onboarding flow:
        // stored data present + no explicit flag yet → mark onboarded so the
        // welcome flow never ambushes them later. Explicit from here on —
        // nothing mid-flow secretly flips the gate, and process recreations
        // during onboarding (e.g. returning from the photo picker) are harmless.
        runBlocking { seedOnboardingFlag() }
    }

    /** Returns true only when it actually wrote the flag. */
    private suspend fun seedOnboardingFlag(): Boolean {
        var wrote = false
        context.docFlowDataStore.edit { prefs ->
            val flagged = Keys.onboarded in prefs
            val hasHistory = prefs.asMap().isNotEmpty()
            if (!flagged && hasHistory) {
                prefs[Keys.onboarded] = true
                wrote = true
            }
        }
        return wrote
    }

    val preferences: Flow<AppPreferences> = context.docFlowDataStore.data.map { p ->
        AppPreferences(
            // Explicit only: set at the end of the farewell splash, or seeded
            // once above for install-era migrations.
            onboardingComplete = p[Keys.onboarded] == true,
            displayName = p[Keys.displayName] ?: "Student",
            schoolName = p[Keys.school] ?: "",
            identityNumber = p[Keys.idNumber] ?: "",
            program = p[Keys.program] ?: "",
            year = p[Keys.year] ?: "",
            bloodGroup = p[Keys.bloodGroup] ?: "",
            emergencyContact = p[Keys.emergency] ?: "",
            schoolEmail = p[Keys.schoolEmail] ?: "",
            profileImagePath = p[Keys.profilePath],
            schoolLogoPath = p[Keys.logoPath],
            themeMode = p[Keys.theme] ?: "SYSTEM",
            accent = p[Keys.accent] ?: "MINT",
            launcherIcon = p[Keys.launcherIcon] ?: "AUTO",
            privacyLock = p[Keys.privacyLock] ?: false,
            reduceMotion = p[Keys.reduceMotion] ?: false,
            weekStartsMonday = p[Keys.weekMonday] ?: true,
            showWeekends = p[Keys.showWeekends] ?: false,
            remindersEnabled = p[Keys.reminders] ?: true,
            reminderLead = p[Keys.reminderLead] ?: 30,
            pdfPageSize = p[Keys.pageSize] ?: "A4",
            scanFilter = p[Keys.scanFilter] ?: "ENHANCE",
            printMonochrome = p[Keys.printMonochrome] ?: false,
            showCompletedTasks = p[Keys.showCompleted] ?: false,
        )
    }

    suspend fun setIdentity(field: IdentityField, value: String) {
        val key = when (field) {
            IdentityField.NAME -> Keys.displayName
            IdentityField.SCHOOL -> Keys.school
            IdentityField.ID_NUMBER -> Keys.idNumber
            IdentityField.PROGRAM -> Keys.program
            IdentityField.YEAR -> Keys.year
            IdentityField.BLOOD_GROUP -> Keys.bloodGroup
            IdentityField.EMERGENCY_CONTACT -> Keys.emergency
            IdentityField.SCHOOL_EMAIL -> Keys.schoolEmail
        }
        context.docFlowDataStore.edit { it[key] = value }
    }

    suspend fun setTheme(mode: String) = context.docFlowDataStore.edit { it[Keys.theme] = mode }
    suspend fun setAccent(accent: String) = context.docFlowDataStore.edit { it[Keys.accent] = accent }
    suspend fun setLauncherIcon(icon: String) = context.docFlowDataStore.edit { it[Keys.launcherIcon] = icon }
    suspend fun setPrivacyLock(enabled: Boolean) =
        context.docFlowDataStore.edit { it[Keys.privacyLock] = enabled }
    suspend fun setOnboardingComplete(value: Boolean) =
        context.docFlowDataStore.edit { it[Keys.onboarded] = value }
    suspend fun setReduceMotion(value: Boolean) = context.docFlowDataStore.edit { it[Keys.reduceMotion] = value }
    suspend fun setWeekStartsMonday(value: Boolean) = context.docFlowDataStore.edit { it[Keys.weekMonday] = value }
    suspend fun setShowWeekends(value: Boolean) = context.docFlowDataStore.edit { it[Keys.showWeekends] = value }
    suspend fun setRemindersEnabled(value: Boolean) = context.docFlowDataStore.edit { it[Keys.reminders] = value }
    suspend fun setReminderLead(value: Int) = context.docFlowDataStore.edit { it[Keys.reminderLead] = value }
    suspend fun setPageSize(value: String) = context.docFlowDataStore.edit { it[Keys.pageSize] = value }
    suspend fun setScanFilter(value: String) = context.docFlowDataStore.edit { it[Keys.scanFilter] = value }
    suspend fun setPrintMonochrome(value: Boolean) = context.docFlowDataStore.edit { it[Keys.printMonochrome] = value }
    suspend fun setShowCompletedTasks(value: Boolean) = context.docFlowDataStore.edit { it[Keys.showCompleted] = value }

    /** Removes secrets left behind by the old bring-your-own-Gemini build. */
    suspend fun clearLegacyFlowAiSecrets() = context.docFlowDataStore.edit { preferences ->
        val key = stringPreferencesKey("flow_ai_api_key")
        val model = stringPreferencesKey("flow_ai_model")
        if (key in preferences || model in preferences) {
            preferences.remove(key)
            preferences.remove(model)
        }
    }

    suspend fun exportBackupJson(): String {
        val preferences = context.docFlowDataStore.data.first()
        return JSONObject().apply {
            preferences.asMap().forEach { (key, value) ->
                if (key.name != "flow_ai_api_key" && key.name != "flow_ai_model") {
                    put(key.name, value)
                }
            }
        }.toString()
    }

    suspend fun importBackupJson(raw: String, previousFilesPath: String?) {
        val json = JSONObject(raw)
        validateBackupJson(json)
        val stringKeys = setOf(
            "display_name", "school", "id_number", "program", "year", "blood_group",
            "emergency", "school_email", "profile_path", "logo_path", "theme", "accent",
            "launcher_icon", "page_size", "scan_filter",
        )
        val booleanKeys = setOf(
            "onboarding_complete", "privacy_lock", "reduce_motion", "week_monday", "show_weekends",
            "reminders", "print_monochrome", "show_completed",
        )
        val integerKeys = setOf("reminder_lead")
        val names = json.keys().asSequence().toSet()
        val currentFilesPath = context.filesDir.absolutePath
        context.docFlowDataStore.edit { preferences ->
            preferences.clear()
            names.forEach { name ->
                when (name) {
                    in stringKeys -> {
                        var value = json.getString(name)
                        if (name == "profile_path" || name == "logo_path") {
                            value = value.rebaseFilesPath(previousFilesPath, currentFilesPath)
                        }
                        preferences[stringPreferencesKey(name)] = value
                    }
                    in booleanKeys -> preferences[booleanPreferencesKey(name)] = json.getBoolean(name)
                    in integerKeys -> preferences[intPreferencesKey(name)] = json.getInt(name)
                }
            }
        }
    }

    fun validateBackupJson(raw: String) {
        validateBackupJson(JSONObject(raw))
    }

    private fun validateBackupJson(json: JSONObject) {
        val stringKeys = setOf(
            "display_name", "school", "id_number", "program", "year", "blood_group",
            "emergency", "school_email", "profile_path", "logo_path", "theme", "accent",
            "launcher_icon", "page_size", "scan_filter",
        )
        val booleanKeys = setOf(
            "onboarding_complete", "privacy_lock", "reduce_motion", "week_monday", "show_weekends",
            "reminders", "print_monochrome", "show_completed",
        )
        val integerKeys = setOf("reminder_lead")
        val allowedKeys = stringKeys + booleanKeys + integerKeys
        val names = json.keys().asSequence().toSet()
        require(names.all { it in allowedKeys }) { "This backup contains unknown settings." }
        names.forEach { name ->
            when (name) {
                in stringKeys -> {
                    val value = json.getString(name)
                    when (name) {
                        "theme" -> require(value in setOf("SYSTEM", "LIGHT", "DARK", "AMOLED")) {
                            "This backup contains an unsupported theme."
                        }
                        "accent" -> require(value in setOf("LIME", "SKY", "PEACH", "LILAC", "MINT", "MONOCHROME")) {
                            "This backup contains an unsupported accent."
                        }
                        "launcher_icon" -> require(
                            value in setOf("AUTO", "LIME", "SKY", "PEACH", "LILAC", "MINT", "MONOCHROME"),
                        ) {
                            "This backup contains an unsupported app icon."
                        }
                    }
                }
                in booleanKeys -> json.getBoolean(name)
                in integerKeys -> json.getInt(name)
            }
        }
    }

    private fun String.rebaseFilesPath(previousRoot: String?, currentRoot: String): String {
        val destination = File(currentRoot).canonicalFile
        val source = File(previousRoot ?: currentRoot).canonicalFile
        val sourceFile = File(this).canonicalFile
        require(sourceFile.toPath().startsWith(source.toPath())) {
            "The backup contains a profile image outside Evexia's private storage."
        }
        val relative = sourceFile.relativeTo(source)
        require(relative.invariantSeparatorsPath.substringBefore('/') == "profile") {
            "The backup contains a profile image outside Evexia's profile storage."
        }
        val restored = File(destination, relative.path).canonicalFile
        require(restored.toPath().startsWith(destination.toPath())) {
            "The backup contains an unsafe profile image path."
        }
        return restored.absolutePath
    }

    suspend fun setProfileImage(path: String?) = context.docFlowDataStore.edit {
        if (path == null) it.remove(Keys.profilePath) else it[Keys.profilePath] = path
    }
    suspend fun setSchoolLogo(path: String?) = context.docFlowDataStore.edit {
        if (path == null) it.remove(Keys.logoPath) else it[Keys.logoPath] = path
    }
}
