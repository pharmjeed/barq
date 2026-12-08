package com.pharmjeed.barq

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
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
        drawUnderCutout()
        hideSystemBars()
        model = AppModel(applicationContext)
        // CI routes (spec §9) only in the CI screenshot build; any other build ignores barq:// links
        val request = if (BuildConfig.CI_ROUTES) RouteRequest.from(intent?.data) else null
        setContent {
            BarqRoot(model = model, request = request)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val data = intent.data
        if (BuildConfig.CI_ROUTES && data != null) model.openLink(data)
    }

    override fun onResume() {
        super.onResume()
        model.foreground = true
        hideSystemBars()
    }

    override fun onPause() {
        model.foreground = false
        model.flush(wait = true)
        model.speech.stop()
        super.onPause()
    }

    override fun onDestroy() {
        model.release()
        super.onDestroy()
    }

    /**
     * Landscape phones: the window also covers the camera cutout edge (otherwise Android 9–14 leave a black band
     * there); the root keeps the content itself clear of the cutout (safeDrawing insets).
     */
    private fun drawUnderCutout() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val attrs = window.attributes
            attrs.layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            window.attributes = attrs
        }
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
