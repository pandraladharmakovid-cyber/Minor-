package com.minor.app.services

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** Full-screen opaque child-safety shield displayed immediately when unsafe content or app limits trigger. */
object OverlayManager {
    private const val TAG = "MinorOverlay"
    private val handler = Handler(Looper.getMainLooper())
    @Volatile private var showing: Boolean = false
    private var currentView: LinearLayout? = null
    private var currentWindowManager: WindowManager? = null
    private var hideTask: Runnable? = null

    fun showBlocked(context: Context, title: String, subtitle: String, autoHideMs: Long = 7000) {
        onMain {
            hideOnMain()
            val type = when {
                Settings.canDrawOverlays(context) -> WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                context is AccessibilityService -> WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
                else -> {
                    Log.w(TAG, "Cannot display shield: overlay permission is missing")
                    return@onMain
                }
            }
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val layout = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundColor(Color.rgb(14, 18, 42))
                setPadding(64, 64, 64, 64)
                isClickable = true

                addView(TextView(context).apply {
                    text = "🛡️"
                    textSize = 48f
                    gravity = Gravity.CENTER
                })
                addView(TextView(context).apply {
                    text = title
                    textSize = 26f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(Color.WHITE)
                    gravity = Gravity.CENTER
                    setPadding(0, 20, 0, 0)
                })
                addView(TextView(context).apply {
                    text = subtitle
                    textSize = 15f
                    setTextColor(Color.parseColor("#B8C4E0"))
                    gravity = Gravity.CENTER
                    setPadding(0, 20, 0, 36)
                })
                addView(Button(context).apply {
                    text = "Go to Safe Home Screen"
                    setTextColor(Color.rgb(14, 18, 42))
                    textSize = 15f
                    typeface = Typeface.DEFAULT_BOLD
                    background = GradientDrawable().apply {
                        cornerRadius = 36f
                        setColor(Color.parseColor("#00E5CC"))
                    }
                    setPadding(48, 24, 48, 24)
                    setOnClickListener {
                        hideOnMain()
                        runCatching {
                            if (context is AccessibilityService) {
                                context.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
                            } else {
                                context.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        }
                    }
                })
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.OPAQUE
            ).apply { gravity = Gravity.CENTER }
            try {
                wm.addView(layout, params)
                currentView = layout
                showing = true
                currentWindowManager = wm
                val task = Runnable { hideOnMain() }
                hideTask = task
                handler.postDelayed(task, autoHideMs.coerceAtLeast(1500L))
            } catch (e: Exception) {
                Log.e(TAG, "Could not display shield", e)
            }
        }
    }

    fun isShowing(): Boolean = showing

    fun hide() = onMain { hideOnMain() }

    private fun hideOnMain() {
        hideTask?.let(handler::removeCallbacks)
        hideTask = null
        val view = currentView
        val wm = currentWindowManager
        currentView = null
        currentWindowManager = null
        showing = false
        if (view != null && wm != null) {
            try { wm.removeView(view) }
            catch (e: Exception) { Log.w(TAG, "Could not remove shield", e) }
        }
    }

    private fun onMain(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) action()
        else handler.post { action() }
    }
}
