package com.minor.app.ai;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Fast, indexed offline dictionary & phrase matcher for multilingual child-safety text scanning. */
public final class TextMatcher {
    public static final int MAX_INPUT = 6000;
    public static final int MAX_ENTRIES = 25000;
    private static final Pattern TOKENS = Pattern.compile("[\\p{L}\\p{M}\\p{N}@$]+");
    private static final Pattern SEPARATED = Pattern.compile("(?i)(?<![\\p{L}\\p{N}])(?:[a-z0-9@$][.\\-_]){2,}[a-z0-9@$](?![\\p{L}\\p{N}])");

    private final List<Entry> entries;
    private final Map<String, List<Entry>> exactFirstIndex;
    private final Map<String, List<Entry>> foldedFirstIndex;
    private final Map<String, List<Entry>> singleTokenIndex;

    public static final class Entry {
        final List<String> exactTokens;
        final List<String> foldedTokens;
        public final String language;
        public final int severity;
        public Entry(String word, String language, int severity) {
            if (word == null || word.trim().isEmpty() || word.length() > 100)
                throw new IllegalArgumentException("Invalid dictionary entry");
            this.language = language == null ? "unknown" : language;
            this.severity = Math.max(1, Math.min(5, severity));
            this.exactTokens = tokens(word, false);
            this.foldedTokens = tokens(word, true);
            if (exactTokens.isEmpty() || exactTokens.size() > 6)
                throw new IllegalArgumentException("Invalid dictionary entry");
        }
    }

    public static final class Hit {
        public final String matched;
        public final String language;
        public final int severity;
        public final int position;
        Hit(String matched, String language, int severity, int position) {
            this.matched = matched; this.language = language; this.severity = severity; this.position = position;
        }
    }

    public TextMatcher(List<Entry> entries) {
        if (entries == null || entries.size() > MAX_ENTRIES)
            throw new IllegalArgumentException("Invalid dictionary size");
        this.entries = Collections.unmodifiableList(new ArrayList<>(entries));
        this.exactFirstIndex = new HashMap<>(entries.size() * 2 + 16);
        this.foldedFirstIndex = new HashMap<>(entries.size() * 2 + 16);
        this.singleTokenIndex = new HashMap<>(entries.size() * 2 + 16);
        for (Entry e : this.entries) {
            String ef = e.exactTokens.get(0);
            exactFirstIndex.computeIfAbsent(ef, k -> new ArrayList<>(2)).add(e);
            String ff = e.foldedTokens.get(0);
            foldedFirstIndex.computeIfAbsent(ff, k -> new ArrayList<>(2)).add(e);
            if (e.exactTokens.size() == 1) {
                singleTokenIndex.computeIfAbsent(ef, k -> new ArrayList<>(2)).add(e);
                if (!ff.equals(ef)) singleTokenIndex.computeIfAbsent(ff, k -> new ArrayList<>(2)).add(e);
            }
        }
    }

    private static String normalizeToken(String token, boolean foldRepeats) {
        String value = Normalizer.normalize(token, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
        StringBuilder b = new StringBuilder(value.length());
        boolean allAsciiLower = true;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '4': c = 'a'; break;
                case '3': c = 'e'; break;
                case '1': c = 'i'; break;
                case '0': c = 'o'; break;
                case '5': case '$': c = 's'; break;
                case '@': c = 'a'; break;
                case '7': c = 't'; break;
                default: break;
            }
            if (c < 'a' || c > 'z') allAsciiLower = false;
            b.append(c);
        }
        if (!foldRepeats || b.length() < 4 || !allAsciiLower) return b.toString();
        StringBuilder result = new StringBuilder(b.length());
        char prev = 0;
        for (int i = 0; i < b.length(); i++) {
            char c = b.charAt(i);
            if (c != prev) result.append(c);
            prev = c;
        }
        return result.toString();
    }

    private static List<String> tokens(String text, boolean fold) {
        List<String> out = new ArrayList<>();
        Matcher matcher = TOKENS.matcher(Normalizer.normalize(text, Normalizer.Form.NFC));
        while (matcher.find()) out.add(normalizeToken(matcher.group(), fold));
        return out;
    }

    private static boolean matchesAt(List<String> words, int start, List<String> pattern) {
        if (start + pattern.size() > words.size()) return false;
        for (int i = 0; i < pattern.size(); i++) {
            if (!words.get(start + i).equals(pattern.get(i))) return false;
        }
        return true;
    }

    public List<Hit> scan(String raw) {
        if (raw == null || raw.trim().isEmpty()) return Collections.emptyList();
        String text = Normalizer.normalize(raw.substring(0, Math.min(MAX_INPUT, raw.length())), Normalizer.Form.NFC);
        Matcher m = TOKENS.matcher(text);
        List<String> exact = new ArrayList<>(), folded = new ArrayList<>(), originals = new ArrayList<>();
        List<Integer> starts = new ArrayList<>();
        while (m.find()) {
            String token = m.group();
            originals.add(token);
            starts.add(m.start());
            exact.add(normalizeToken(token, false));
            folded.add(normalizeToken(token, true));
        }

        Set<Entry> matchedEntries = Collections.newSetFromMap(new IdentityHashMap<>());
        List<Hit> hits = new ArrayList<>();
        for (int i = 0; i < exact.size(); i++) {
            List<Entry> cands1 = exactFirstIndex.get(exact.get(i));
            if (cands1 != null) {
                for (Entry entry : cands1) {
                    if (!matchedEntries.contains(entry) && matchesAt(exact, i, entry.exactTokens)) {
                        matchedEntries.add(entry);
                        hits.add(new Hit(originals.get(i), entry.language, entry.severity, starts.get(i)));
                    }
                }
            }
            // Folded (repeat-collapsed) matching is ONLY for stretched spellings such as
            // "baaaaadd" -> "badd". It must never fire for a normal word: otherwise a
            // dictionary word like "butt" (folded "but") or "aand" (folded "and") would
            // block every caption containing the everyday words "but" / "and".
            if (!folded.get(i).equals(exact.get(i))) {
                List<Entry> cands2 = foldedFirstIndex.get(folded.get(i));
                if (cands2 != null) {
                    for (Entry entry : cands2) {
                        if (!matchedEntries.contains(entry) && matchesAt(folded, i, entry.foldedTokens)) {
                            matchedEntries.add(entry);
                            hits.add(new Hit(originals.get(i), entry.language, entry.severity, starts.get(i)));
                        }
                    }
                }
            }
        }

        Matcher separated = SEPARATED.matcher(text);
        while (separated.find()) {
            String word = separated.group().replaceAll("[.\\-_]", "");
            String e = normalizeToken(word, false), f = normalizeToken(word, true);
            List<Entry> ce = singleTokenIndex.get(e);
            if (ce != null) {
                for (Entry entry : ce) {
                    // Only an exact-form hit counts here; a folded-form hit is allowed
                    // solely when the separated word itself was stretched (f != e).
                    if (entry.exactTokens.get(0).equals(e) ||
                            (!f.equals(e) && entry.foldedTokens.get(0).equals(f)))
                        hits.add(new Hit(separated.group(), entry.language, entry.severity, separated.start()));
                }
            }
        }
        hits.sort(Comparator.comparingInt((Hit h) -> h.severity).reversed());
        return hits;
    }
}
