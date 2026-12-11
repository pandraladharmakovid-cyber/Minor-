package com.minor.app.guardian;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Foreground estimate: per-package union of observed resumed activities while screen interactive. */
public final class UsageAccumulator {
    private final long start, end;
    private long last;
    private boolean interactive = true;
    private final Map<String, Set<String>> active = new HashMap<>();
    private final Map<String, Long> totals = new HashMap<>();
    public UsageAccumulator(long start, long end) {
        if (start < 0 || end < start) throw new IllegalArgumentException("Invalid interval");
        this.start = start; this.end = end; this.last = start;
    }
    private void advance(long time) {
        long t = Math.max(start, Math.min(end, time));
        if (t < last) return;
        if (interactive) for (Map.Entry<String, Set<String>> e : active.entrySet())
            if (!e.getValue().isEmpty()) totals.merge(e.getKey(), t - last, Long::sum);
        last = t;
    }
    public void resume(long time, String pkg, String activity) {
        advance(time);
        if (pkg != null && !pkg.isEmpty()) active.computeIfAbsent(pkg, k -> new HashSet<>()).add(activity == null ? "" : activity);
    }
    public void pause(long time, String pkg, String activity) {
        advance(time);
        Set<String> a = active.get(pkg);
        if (a != null) { a.remove(activity == null ? "" : activity); if (a.isEmpty()) active.remove(pkg); }
    }
    public void screen(long time, boolean on) { advance(time); interactive = on; }
    public Map<String, Long> finish() { advance(end); return Collections.unmodifiableMap(new HashMap<>(totals)); }
}
