package com.jackson4rocks.evexia.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import java.util.Locale

object LauncherIconManager {
    private val aliases = linkedMapOf(
        "LIME" to "MainActivityLime",
        "SKY" to "MainActivitySky",
        "PEACH" to "MainActivityPeach",
        "LILAC" to "MainActivityLilac",
        "MINT" to "MainActivityMint",
        "MONOCHROME" to "MainActivityMonochrome",
    )

    fun apply(context: Context, accent: String, iconChoice: String = "AUTO") {
        val packageManager = context.packageManager
        val normalizedAccent = accent.uppercase(Locale.ROOT)
        val selectedAccent = if (normalizedAccent in aliases) normalizedAccent else "LIME"
        val normalizedChoice = iconChoice.uppercase(Locale.ROOT)
        val selectedIcon = when {
            normalizedChoice == "AUTO" -> selectedAccent
            normalizedChoice in aliases -> normalizedChoice
            else -> selectedAccent
        }
        val components = aliases.mapValues { (_, className) ->
            ComponentName(context, "${context.packageName}.$className")
        }

        components.filterKeys { it != selectedIcon }
            .forEach { (accentName, component) ->
                if (isEnabled(packageManager, component, accentName == "LIME")) {
                    packageManager.setComponentEnabledSetting(
                        component,
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP,
                    )
                }
            }

        val selectedComponent = components.getValue(selectedIcon)
        if (!isEnabled(packageManager, selectedComponent, selectedIcon == "LIME")) {
            packageManager.setComponentEnabledSetting(
                selectedComponent,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }

    private fun isEnabled(
        packageManager: PackageManager,
        component: ComponentName,
        manifestDefault: Boolean,
    ): Boolean = when (packageManager.getComponentEnabledSetting(component)) {
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
        PackageManager.COMPONENT_ENABLED_STATE_DISABLED -> false
        else -> manifestDefault
    }
}
