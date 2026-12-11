package com.minor.app.guardian

import android.content.Context
import android.util.AtomicFile
import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.util.Arrays

/** No-backup verifier. Corrupt or unreadable records fail closed, never reset automatically. */
class GuardianStore(context: Context) {
    private val file = AtomicFile(File(context.noBackupFilesDir, "guardian_pin_v1.json"))
    data class Record(val salt: ByteArray, val hash: ByteArray, val iterations: Int, val failures: Int, val lockUntil: Long)
    enum class Result { OK, WRONG, LOCKED, NOT_CONFIGURED }
    @Synchronized fun configured(): Boolean {
        val base = file.baseFile
        // An interrupted atomic write can leave backup/new files. Do not treat
        // that as first setup and silently overwrite a recoverable verifier.
        return base.exists() || File(base.path + ".bak").exists() || File(base.path + ".new").exists()
    }
    private fun read(): Record {
        val json = JSONObject(file.openRead().bufferedReader(Charsets.UTF_8).use { it.readText() })
        require(json.getInt("version") == 1)
        val salt = Base64.decode(json.getString("salt"), Base64.NO_WRAP)
        val hash = Base64.decode(json.getString("hash"), Base64.NO_WRAP)
        val iter = json.getInt("iterations"); val failures = json.getInt("failures"); val lock = json.getLong("lockUntil")
        require(salt.size == 16 && hash.size == 32 && iter in 100000..1000000 && failures in 0..1000000 && lock >= 0)
        return Record(salt, hash, iter, failures, lock)
    }
    private fun write(r: Record) {
        val o = JSONObject().put("version",1).put("salt",Base64.encodeToString(r.salt, Base64.NO_WRAP))
            .put("hash",Base64.encodeToString(r.hash, Base64.NO_WRAP)).put("iterations",r.iterations)
            .put("failures",r.failures).put("lockUntil",r.lockUntil)
        val stream = file.startWrite()
        try { stream.write(o.toString().toByteArray(Charsets.UTF_8)); file.finishWrite(stream) }
        catch (e: Exception) { file.failWrite(stream); throw e }
    }
    @Synchronized fun create(pin: String) {
        check(!configured()) { "PIN already configured" }
        require(PinCrypto.validPin(pin)) { "Use 6–8 ASCII digits" }
        val salt = PinCrypto.newSalt(); val chars = pin.toCharArray()
        try { write(Record(salt, PinCrypto.derive(chars, salt, PinCrypto.ITERATIONS), PinCrypto.ITERATIONS, 0, 0)) }
        finally { Arrays.fill(chars, '\u0000') }
    }
    @Synchronized fun verify(pin: String, now: Long = System.currentTimeMillis()): Result {
        if (!configured()) return Result.NOT_CONFIGURED
        val r = read()
        if (now < r.lockUntil) return Result.LOCKED
        if (PinCrypto.verify(pin, r.salt, r.hash, r.iterations)) {
            write(r.copy(failures = 0, lockUntil = 0)); return Result.OK
        }
        val failures = (r.failures + 1).coerceAtMost(1000000)
        val delay = if (failures >= 5) 30_000L else 0L
        write(r.copy(failures = failures, lockUntil = (now + delay).coerceAtLeast(0)))
        return Result.WRONG
    }
    @Synchronized fun change(currentPin: String, nextPin: String): Result {
        require(PinCrypto.validPin(nextPin)) { "Use 6–8 ASCII digits" }
        val verified = verify(currentPin)
        if (verified != Result.OK) return verified
        val salt = PinCrypto.newSalt(); val chars = nextPin.toCharArray()
        try { write(Record(salt, PinCrypto.derive(chars, salt, PinCrypto.ITERATIONS), PinCrypto.ITERATIONS, 0, 0)) }
        finally { Arrays.fill(chars, '\u0000') }
        return Result.OK
    }
}
