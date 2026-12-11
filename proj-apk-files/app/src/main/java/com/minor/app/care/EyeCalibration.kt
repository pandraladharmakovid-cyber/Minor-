package com.minor.app.care

import android.content.Context
import android.util.AtomicFile
import java.io.File

/** A single normalized face-size reference; kept outside Android Auto Backup. */
data class Calibration(val fraction: Float, val rotation: Int, val referenceCm: Int)
object EyeCalibration {
    private fun file(context: Context) = AtomicFile(File(context.noBackupFilesDir, "minor_eye_calibration_v1.txt"))
    @Synchronized fun load(context: Context): Calibration? {
        return try {
        val fields = file(context).openRead().bufferedReader(Charsets.UTF_8).use { it.readText() }.trim().split(',')
        if (fields.size != 3) return null
        val fraction = fields[0].toFloat(); val rotation = fields[1].toInt(); val cm = fields[2].toInt()
        if (fraction.isFinite() && fraction in 0.02f..0.95f && rotation in listOf(0,90,180,270) && cm in 20..70)
            Calibration(fraction, rotation, cm) else null
        } catch (_: Exception) { null }
    }
    @Synchronized fun save(context: Context, fraction: Float, rotation: Int, cm: Int) {
        require(fraction.isFinite() && fraction in 0.02f..0.95f && rotation in listOf(0,90,180,270) && cm in 20..70)
        val f = file(context); val stream = f.startWrite()
        try { stream.write("$fraction,$rotation,$cm".toByteArray(Charsets.UTF_8)); f.finishWrite(stream) }
        catch (e: Exception) { f.failWrite(stream); throw e }
    }
    @Synchronized fun clear(context: Context) { file(context).delete() }
}
