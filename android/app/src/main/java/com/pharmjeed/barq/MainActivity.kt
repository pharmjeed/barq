package com.pharmjeed.barq

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.pharmjeed.barq.ui.BarqRoot

class MainActivity : ComponentActivity() {
    private lateinit var model: AppModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemBars()
        model = AppModel(applicationContext)
        val request = RouteRequest.from(intent?.data)
        setContent {
            BarqRoot(model = model, request = request)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val data = intent.data
        if (data != null) model.openLink(data)
    }

    override fun onResume() {
        super.onResume()
        model.foreground = true
        hideSystemBars()
    }

    override fun onPause() {
        model.foreground = false
        model.flush()
        model.speech.stop()
        super.onPause()
    }

    override fun onDestroy() {
        model.release()
        super.onDestroy()
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
