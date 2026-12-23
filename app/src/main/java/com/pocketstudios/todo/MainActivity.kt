package com.pocketstudios.todo

import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.view.WindowManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pocketstudios.todo.ui.AppRoot
import com.pocketstudios.todo.ui.LaunchRequest
import com.pocketstudios.todo.ui.MainViewModel
import com.pocketstudios.todo.ui.theme.ThemeMode
import com.pocketstudios.todo.ui.theme.TodoTheme
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_TAB = "tab"
        const val EXTRA_LIST = "listId"
        const val EXTRA_ADD_TASK = "addTask"
    }

    private val launch = mutableStateOf<LaunchRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Read the theme before the first frame so the app never flashes the wrong background.
        val app = application as TodoApp
        val initial = app.startupSettings ?: runBlocking { app.settings.current() }.also { app.startupSettings = it }
        showWallpaper(initial.wallpaper, initial.themeMode)
        if (savedInstanceState == null) handle(intent)
        setContent {
            val vm: MainViewModel = viewModel()
            val s by vm.settings.collectAsStateWithLifecycle()
            LaunchedEffect(s.themeMode) {
                val style = if (s.themeMode == ThemeMode.DARK) SystemBarStyle.dark(Color.TRANSPARENT)
                else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            LaunchedEffect(s.wallpaper, s.themeMode) { showWallpaper(s.wallpaper, s.themeMode) }
            TodoTheme(s.themeMode, s.themeColor, wallpaper = s.wallpaper) { AppRoot(vm, launch) }
        }
    }

    /** Lets the phone's wallpaper show through the window (no permission needed), or restores the plain background. */
    private fun showWallpaper(on: Boolean, mode: ThemeMode) {
        if (on) {
            window.setFormat(PixelFormat.TRANSLUCENT) // an opaque surface would draw black over the wallpaper
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            window.setBackgroundDrawable(ColorDrawable(if (mode == ThemeMode.DARK) 0xFF121212.toInt() else 0xFFFCFCFF.toInt()))
            window.setFormat(PixelFormat.OPAQUE)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(i: Intent) {
        launch.value = LaunchRequest(
            tab = i.getIntExtra(EXTRA_TAB, -1),
            listId = i.getLongExtra(EXTRA_LIST, -1),
            addTask = i.getBooleanExtra(EXTRA_ADD_TASK, false),
            nonce = System.nanoTime(),
        )
    }
}
