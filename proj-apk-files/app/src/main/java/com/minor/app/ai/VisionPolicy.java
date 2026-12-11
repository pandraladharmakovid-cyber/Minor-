package com.minor.app.ai;

/** Sensitivity-aware risk policy for on-device MobileNet NSFW probabilities. */
public final class VisionPolicy {
    private VisionPolicy() {}
    public enum Level { UNKNOWN, SAFE, MEDIUM, HIGH, BLOCK }
    public static Level decide(float safe, float unsafe, int sensitivity) {
        if (!Float.isFinite(safe) || !Float.isFinite(unsafe) || safe < 0 || unsafe < 0 ||
                safe > 1.001f || unsafe > 1.001f || safe + unsafe < 0.90f || safe + unsafe > 1.10f)
            return Level.UNKNOWN;
        float probability = unsafe / (safe + unsafe);
        float offset = (Math.max(0, Math.min(100, sensitivity)) - 60) * 0.0025f;
        if (probability >= Math.max(0.48f, Math.min(0.88f, 0.70f - offset))) return Level.BLOCK;
        if (probability >= Math.max(0.24f, Math.min(0.65f, 0.40f - offset))) return Level.HIGH;
        if (probability >= Math.max(0.10f, Math.min(0.38f, 0.22f - offset))) return Level.MEDIUM;
        return Level.SAFE;
    }
}
