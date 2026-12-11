package com.minor.app.care

import android.Manifest
import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.minor.app.MainActivity
import com.minor.app.core.Constants
import com.minor.app.di.AppContainer
import com.minor.app.domain.model.ContentCategory
import com.minor.app.domain.model.EventType
import com.minor.app.domain.model.RiskLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Real-time front-camera eye-distance monitor.
 * Works immediately without calibration using camera focal/FOV optics + ML Kit face geometry,
 * and also honors optional guardian ruler calibration when saved.
 */
class EyeCareService : LifecycleService() {
    private val main = Handler(Looper.getMainLooper())
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var running = false
    private var cameraProvider: ProcessCameraProvider? = null
    private var analysis: ImageAnalysis? = null
    private var detector: FaceDetector? = null
    private var executor: ExecutorService? = null
    private var receiverRegistered = false
    private var lastAnalyzed = 0L
    private var lastFrame = 0L
    private var verticalFovDeg = 60f
    private val near = CareLogic(1000L, 5500L, 2500L, Constants.EYE_DISTANCE_WARN_CM)

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) stopSession("Screen turned off; tap Start in MINOR when ready")
        }
    }

    private val watchdog = object : Runnable {
        override fun run() {
            if (!running) return
            if (lastFrame > 0 && SystemClock.elapsedRealtime() - lastFrame > 6000L) {
                near.reset()
                EyeSessionState.update { it.copy(phase = "Paused (camera in use)", fraction = 0f,
                    detail = "Another app is using the camera; monitoring resumes when free.") }
            }
            main.postDelayed(this, 2000L)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        AppContainer.init(applicationContext)
        if (intent?.action == ACTION_STOP) { stopSession("Stopped by guardian"); return START_NOT_STICKY }
        if (intent?.action != ACTION_START) { stopSession("Ready to start from MINOR"); return START_NOT_STICKY }
        if (running) return START_NOT_STICKY
        try {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED)
                throw SecurityException("Camera permission is missing")
            createChannels()
            startForeground(ONGOING_ID, ongoingNotification())
            running = true
            EyeSessionState.set(EyeSnapshot(phase = "Starting", detail = "Opening front camera", active = true))
            detector = FaceDetection.getClient(FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setMinFaceSize(0.10f).build())
            executor = Executors.newSingleThreadExecutor()
            val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(screenOff, filter, Context.RECEIVER_NOT_EXPORTED)
            else registerReceiver(screenOff, filter)
            receiverRegistered = true
            lastFrame = SystemClock.elapsedRealtime()
            main.postDelayed(watchdog, 2000L)
            openCamera()
        } catch (e: Exception) {
            Log.e(TAG, "Could not start eye-care session", e)
            EyeSessionState.set(EyeSnapshot(phase = "Error", detail = "Grant Camera permission and tap Start"))
            running = false; stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    private fun readFrontCameraFov() {
        try {
            val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val frontId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) ==
                    CameraCharacteristics.LENS_FACING_FRONT
            } ?: return
            val chars = cm.getCameraCharacteristics(frontId)
            val sensorSize = chars.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
            val focalLengths = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
            if (sensorSize != null && focalLengths != null && focalLengths.isNotEmpty() && focalLengths[0] > 0f && sensorSize.width > 0f) {
                val diagMm = sqrt((sensorSize.width * sensorSize.width + sensorSize.height * sensorSize.height).toDouble())
                val diagFovDeg = Math.toDegrees(2.0 * atan(diagMm / (2.0 * focalLengths[0]))).toFloat()
                // Portrait long-axis FOV is ~0.82 of sensor diagonal FOV; clamp to sane selfie camera bounds
                verticalFovDeg = (diagFovDeg * 0.80f).coerceIn(48f, 76f)
            }
        } catch (_: Exception) { verticalFovDeg = 60f }
    }

    private fun openCamera() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            if (!running) return@addListener
            try {
                val provider = future.get()
                check(provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) { "No front camera" }
                readFrontCameraFov()
                val useCase = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                useCase.setAnalyzer(checkNotNull(executor)) { proxy -> analyze(proxy) }
                cameraProvider = provider; analysis = useCase
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_FRONT_CAMERA, useCase)
                EyeSessionState.update { it.copy(phase = "Active", detail = "Monitoring viewing distance (< 30 cm triggers alert)") }
            } catch (e: Exception) {
                Log.e(TAG, "Front camera unavailable", e)
                EyeSessionState.update { it.copy(phase = "Error", active = false, detail = "Front camera busy; close other camera apps and retry") }
                running = false; stopSelf()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    @SuppressLint("UnsafeOptInUsageError")
    private fun analyze(proxy: ImageProxy) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastAnalyzed < 400L) { proxy.close(); return }
        lastAnalyzed = now
        val image = proxy.image
        val d = detector
        if (image == null || d == null) { proxy.close(); return }
        val rotation = proxy.imageInfo.rotationDegrees
        val frameWidth = if (rotation == 90 || rotation == 270) proxy.height else proxy.width
        val frameHeight = if (rotation == 90 || rotation == 270) proxy.width else proxy.height
        try {
            d.process(InputImage.fromMediaImage(image, rotation))
                .addOnSuccessListener(ContextCompat.getMainExecutor(this)) { faces ->
                    if (!running) return@addOnSuccessListener
                    lastFrame = SystemClock.elapsedRealtime()
                    // Pick closest (largest bounding box) face if visible
                    val face: Face? = faces.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }
                    val upright = face != null && abs(face.headEulerAngleY) <= 32f && abs(face.headEulerAngleZ) <= 32f
                    val fraction = if (face != null && frameWidth > 0) face.boundingBox.width().toFloat() / frameWidth else 0f
                    val faceHeightPx = if (face != null) face.boundingBox.height().toFloat() else 0f
                    processFace(face, fraction, faceHeightPx, frameHeight, rotation, upright)
                }
                .addOnFailureListener(ContextCompat.getMainExecutor(this)) {
                    near.sample(SystemClock.elapsedRealtime(), 0f, false)
                }
                .addOnCompleteListener { proxy.close() }
        } catch (e: Exception) {
            proxy.close()
            Log.w(TAG, "Could not process camera frame", e)
        }
    }

    private fun processFace(face: Face?, fraction: Float, faceHeightPx: Float, frameHeight: Int, rotation: Int, upright: Boolean) {
        val now = SystemClock.elapsedRealtime()
        val lock = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        val power = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (!power.isInteractive || lock.isKeyguardLocked) { stopSession("Screen locked or off"); return }
        val valid = upright && face != null && fraction.isFinite() && fraction in 0.03f..0.98f && faceHeightPx > 0f && frameHeight > 0
        if (!valid) {
            near.sample(now, 0f, false)
            EyeSessionState.update { it.copy(phase = "Active (waiting for face)", fraction = 0f, rotation = rotation,
                detail = "Monitoring — face the screen in normal light") }
            return
        }

        // 1. Automatic camera-optics distance estimate (works out of the box with zero setup)
        val vFovRad = Math.toRadians(verticalFovDeg.toDouble())
        val focalPx = (frameHeight / 2.0) / tan(vFovRad / 2.0)
        val opticsCm = ((ASSUMED_FACE_HEIGHT_MM * focalPx) / faceHeightPx / 10.0).toFloat()
        // Horizontal face-width ratio backup (~14 cm child face width across horizontal ~48 deg FOV)
        val widthCm = (15.5f / fraction.coerceAtLeast(0.05f))
        var distanceCm = minOf(opticsCm, widthCm)

        // 2. If guardian saved an optional ruler calibration for this orientation, blend/apply it
        val cal = EyeCalibration.load(this)
        if (cal != null && cal.rotation == rotation && cal.fraction > 0.02f) {
            distanceCm = (cal.referenceCm.toFloat() * (cal.fraction / fraction)).coerceIn(8f, 200f)
        }

        val statusText = if (distanceCm < Constants.EYE_DISTANCE_WARN_CM) {
            "⚠️ Too close (~${distanceCm.toInt()} cm) — hold >= ${Constants.EYE_DISTANCE_WARN_CM.toInt()} cm away"
        } else {
            "✅ Safe distance (~${distanceCm.toInt()} cm)"
        }
        EyeSessionState.update { it.copy(phase = "Monitoring", fraction = fraction, rotation = rotation,
            lastFaceAt = now, detail = statusText) }
        if (near.sample(now, distanceCm, true)) showWarning(distanceCm.toInt())
    }

    private fun showWarning(estCm: Int) {
        if (!running) return
        // Gentle haptic nudge so child notices immediately even while watching full-screen video
        runCatching {
            @Suppress("DEPRECATION")
            val vib = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (vib != null && vib.hasVibrator()) {
                vib.vibrate(VibrationEffect.createOneShot(180L, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
        val msg = "👀 Too Close (~$estCm cm)! Move the phone farther from your eyes."
        val overlayShown = EyeWarningOverlay.show(this, msg)
        var notificationPosted = false
        if (!overlayShown && NotificationManagerCompat.from(this).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)) {
            try {
                NotificationManagerCompat.from(this).notify(WARNING_ID, NotificationCompat.Builder(this, WARN_CHANNEL)
                    .setSmallIcon(android.R.drawable.ic_dialog_alert)
                    .setContentTitle("Phone Held Too Close (~$estCm cm)")
                    .setContentText("Hold your phone at least 30 cm away to protect your eyes.")
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true).build())
                notificationPosted = true
            } catch (e: SecurityException) { Log.w(TAG, "Reminder notification not allowed", e) }
        }
        ioScope.launch {
            runCatching {
                AppContainer.get().protectionRepo.record(
                    "eye.care", EventType.EYE_WARNING, ContentCategory.SAFE,
                    "Phone held too close (~$estCm cm)", RiskLevel.MEDIUM
                )
            }
        }
        EyeSessionState.update { it.copy(warnings = it.warnings + 1, detail = when {
            overlayShown -> "⚠️ Too close (~$estCm cm) — warning banner shown"
            notificationPosted -> "⚠️ Too close (~$estCm cm) — alert notification sent"
            else -> "⚠️ Too close (~$estCm cm) — grant Overlay permission for on-screen banners"
        }) }
    }

    private fun stopSession(reason: String) {
        running = false
        EyeSessionState.update { it.copy(active = false, phase = "Stopped", detail = reason, fraction = 0f) }
        stopSelf()
    }

    override fun onDestroy() {
        running = false; main.removeCallbacks(watchdog)
        EyeWarningOverlay.hide()
        ioScope.cancel()
        if (receiverRegistered) { runCatching { unregisterReceiver(screenOff) }; receiverRegistered = false }
        analysis?.clearAnalyzer()
        analysis?.let { use -> runCatching { cameraProvider?.unbind(use) } }
        analysis = null; cameraProvider = null
        runCatching { detector?.close() }; detector = null
        executor?.shutdown(); executor = null
        EyeSessionState.update { if (it.active) it.copy(active = false, phase = "Stopped", detail = "Eye-care session ended", fraction = 0f) else it }
        super.onDestroy()
    }

    private fun createChannels() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(ONGOING_CHANNEL, "MINOR Eye Care", NotificationManager.IMPORTANCE_LOW))
        nm.createNotificationChannel(NotificationChannel(WARN_CHANNEL, "MINOR Eye-Distance Alerts", NotificationManager.IMPORTANCE_HIGH))
    }

    private fun ongoingNotification(): Notification {
        val open = PendingIntent.getActivity(this, 21, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 22, Intent(this, EyeCareService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, ONGOING_CHANNEL).setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle("MINOR Eye Care Active")
            .setContentText("Monitoring safe viewing distance (>= 30 cm)")
            .setContentIntent(open).addAction(0, "Stop", stop).setOngoing(true).build()
    }

    companion object {
        const val ACTION_START = "com.minor.app.care.START"
        const val ACTION_STOP = "com.minor.app.care.STOP"
        private const val TAG = "MinorEye"
        private const val ONGOING_CHANNEL = "minor_eye_session"
        private const val WARN_CHANNEL = "minor_eye_warnings"
        private const val ONGOING_ID = 7411
        private const val WARNING_ID = 7412
        private const val ASSUMED_FACE_HEIGHT_MM = 180f
    }
}
