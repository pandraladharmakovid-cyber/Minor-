package com.minor.app.care;

/** Approximate time with media reported active and volume above a user-chosen level. */
public final class ListeningTimer {
    private long last = -1, elapsedMs = 0;
    private boolean previouslyQualifying = false;
    public synchronized long tick(long now, boolean active, boolean aboveThreshold) {
        if (now < 0) return elapsedMs;
        if (last >= 0 && now >= last && previouslyQualifying && active && aboveThreshold) {
            // Avoid counting a long unobserved gap as verified playback.
            elapsedMs += Math.min(2500L, now - last);
        }
        last = now;
        previouslyQualifying = active && aboveThreshold;
        return elapsedMs;
    }
    public synchronized void reset() { last = -1; elapsedMs = 0; previouslyQualifying = false; }
}
