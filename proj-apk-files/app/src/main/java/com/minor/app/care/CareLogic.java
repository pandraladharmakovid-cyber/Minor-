package com.minor.app.care;

/** Distance-aware warning logic. Warns when the estimated distance stays below a threshold. */
public final class CareLogic {
    private final long requiredNearMs, cooldownMs, maxGapMs;
    private final float warnCm;
    private long nearSince = -1, lastSample = -1, lastWarning = -1;

    public CareLogic(long requiredNearMs, long cooldownMs, long maxGapMs, float warnCm) {
        if (requiredNearMs < 0 || cooldownMs < 0 || maxGapMs <= 0 || warnCm <= 0)
            throw new IllegalArgumentException("Invalid timing");
        this.requiredNearMs = requiredNearMs;
        this.cooldownMs = cooldownMs;
        this.maxGapMs = maxGapMs;
        this.warnCm = warnCm;
    }

    /**
     * @param now        monotonic time (ms)
     * @param distanceCm estimated distance to the screen in centimetres; only meaningful when usable
     * @param usable     true when a single upright face is detectable
     * @return true at most once per cooldown when the device has been too close long enough
     */
    public synchronized boolean sample(long now, float distanceCm, boolean usable) {
        if (now < 0 || (lastSample >= 0 && now < lastSample)) { nearSince = -1; lastSample = now; return false; }
        if (lastSample >= 0 && now - lastSample > maxGapMs) nearSince = -1;
        lastSample = now;
        if (!usable || !Float.isFinite(distanceCm) || distanceCm <= 0f || distanceCm > 250f) {
            nearSince = -1; return false;
        }
        if (distanceCm >= warnCm) { nearSince = -1; return false; } // far enough, no warning
        if (nearSince < 0) nearSince = now;
        if (now - nearSince < requiredNearMs) return false;
        if (lastWarning >= 0 && now - lastWarning < cooldownMs) return false;
        lastWarning = now; nearSince = -1; return true;
    }

    public synchronized void reset() { nearSince = -1; lastSample = -1; lastWarning = -1; }
}
