package com.minor.app.care

import android.content.Context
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
import android.widget.TextView

/** High-visibility top banner shown over any app when Eye Care or Ear Care triggers a health alert. */
object EyeWarningOverlay {
    private val handler = Handler(Looper.getMainLooper())
    private var view: TextView? = null
    private var manager: WindowManager? = null
    private var removal: Runnable? = null

    fun show(
        context: Context,
        message: String = "👀 Phone Too Close! Hold your phone at least 30 cm from your eyes."
    ): Boolean {
        check(Looper.myLooper() == Looper.getMainLooper())
        hide()
        if (!Settings.canDrawOverlays(context)) return false
        return try {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val banner = TextView(context).apply {
                text = message
                textSize = 16.5f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                background = GradientDrawable().apply {
                    setColor(Color.rgb(185, 28, 58))
                    cornerRadius = 28f
                }
                setPadding(36, 32, 36, 32)
                importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_YES
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP
                y = 48
            }
            wm.addView(banner, params)
            view = banner; manager = wm
            val task = Runnable { hide() }
            removal = task
            handler.postDelayed(task, 4800L)
            true
        } catch (e: Exception) { Log.w("MinorEye", "Warning banner unavailable", e); false }
    }

    fun hide() {
        check(Looper.myLooper() == Looper.getMainLooper())
        removal?.let(handler::removeCallbacks); removal = null
        val v = view; val wm = manager; view = null; manager = null
        if (v != null && wm != null) try { wm.removeView(v) } catch (e: Exception) { Log.w("MinorEye", "Banner removal failed", e) }
    }
}
