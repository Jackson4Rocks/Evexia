package com.jackson4rocks.evexia

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import com.jackson4rocks.evexia.ui.AppScreen
import com.jackson4rocks.evexia.ui.AppViewModel
import com.jackson4rocks.evexia.ui.EvexiaRoot
import com.jackson4rocks.evexia.util.LauncherShortcuts
import kotlinx.coroutines.Job

class MainActivity : FragmentActivity() {
    private lateinit var viewModel: AppViewModel
    private val mainHandler = Handler(Looper.getMainLooper())
    private var launcherIconSync: Runnable? = null
    private var launcherIconJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel = ViewModelProvider(this)[AppViewModel::class.java]
        LauncherShortcuts.ensurePublished(this)
        handleIntent(intent)
        setContent {
            EvexiaRoot(viewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        launcherIconSync?.let(mainHandler::removeCallbacks)
        launcherIconSync = null
        launcherIconJob?.cancel()
        launcherIconJob = null
    }

    override fun onStop() {
        super.onStop()
        launcherIconSync = Runnable {
            if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                launcherIconJob = viewModel.syncLauncherIconWhenBackgrounded()
            }
        }.also { mainHandler.postDelayed(it, LAUNCHER_ICON_SYNC_DELAY_MS) }
    }

    override fun onDestroy() {
        launcherIconSync?.let(mainHandler::removeCallbacks)
        launcherIconJob?.cancel()
        super.onDestroy()
    }

    private fun handleIntent(intent: Intent?) {
        val target = intent ?: return
        when (target.getStringExtra(LauncherShortcuts.EXTRA_ACTION)) {
            LauncherShortcuts.QUICK_TOOLS -> viewModel.navigate(AppScreen.QuickTools)
            LauncherShortcuts.STUDIO -> viewModel.navigate(AppScreen.Converter)
            LauncherShortcuts.SCAN -> viewModel.navigate(AppScreen.Scanner)
            LauncherShortcuts.AI -> viewModel.openRoot(AppScreen.FlowAi)
        }
        target.removeExtra(LauncherShortcuts.EXTRA_ACTION)
        val openTasks = target.getBooleanExtra("open_tasks", false)
        val openTimetable = target.getBooleanExtra("open_timetable", false)
        if (openTasks || openTimetable) {
            viewModel.openFromIntent(openTasks, openTimetable)
            target.removeExtra("open_tasks")
            target.removeExtra("open_timetable")
        }
    }

    private companion object {
        const val LAUNCHER_ICON_SYNC_DELAY_MS = 750L
    }
}
