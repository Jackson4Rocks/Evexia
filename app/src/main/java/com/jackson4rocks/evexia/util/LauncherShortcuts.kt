package com.jackson4rocks.evexia.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import com.jackson4rocks.evexia.MainActivity
import com.jackson4rocks.evexia.R

object LauncherShortcuts {
    const val EXTRA_ACTION = "launcher_action"
    const val QUICK_TOOLS = "quick_tools"
    const val STUDIO = "studio"
    const val SCAN = "scan"
    const val AI = "ai"

    fun ensurePublished(context: Context) {
        val manager = context.getSystemService(ShortcutManager::class.java) ?: return
        val shortcuts = listOf(
            shortcut(context, "quick-tools", "Quick tools", "Open every Evexia tool", QUICK_TOOLS, 0),
            shortcut(context, "studio", "Studio", "Open PDF Studio", STUDIO, 1),
            shortcut(context, "scan", "Scan", "Scan a paper to PDF", SCAN, 2),
            shortcut(context, "evexia-ai", "Evexia AI", "Open Evexia AI", AI, 3),
        )
        val existingIds = manager.dynamicShortcuts.mapTo(mutableSetOf()) { it.id }
        val availableSlots = (manager.maxShortcutCountPerActivity - existingIds.size).coerceAtLeast(0)
        val newShortcuts = shortcuts.filterNot { it.id in existingIds }.take(availableSlots)
        if (newShortcuts.isNotEmpty()) manager.addDynamicShortcuts(newShortcuts)
    }

    private fun shortcut(
        context: Context,
        id: String,
        shortLabel: String,
        longLabel: String,
        action: String,
        rank: Int,
    ): ShortcutInfo = ShortcutInfo.Builder(context, id)
        .setActivity(ComponentName(context, MainActivity::class.java))
        .setShortLabel(shortLabel)
        .setLongLabel(longLabel)
        .setRank(rank)
        .setIcon(Icon.createWithResource(context, R.mipmap.ic_launcher))
        .setIntent(
            Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_VIEW)
                .putExtra(EXTRA_ACTION, action)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
        .build()
}
