package com.minor.app.filter;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.IDN;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;
import java.util.TreeSet;

/**
 * Immutable, label-boundary suffix rules over a sorted domain set.
 * Supports both compact SSTable-style packed UTF-8 byte blocks (for 950k+ crawled domains with minimal RAM)
 * and standard String[] sets for guardian custom rules.
 */
public final class DomainRules {
    public static final int MAX_RULES = 5_000_000;
    public static final int MAX_INPUT_CHARS = 120_000_000;
    private static final int BLOCK_STRIDE = 64;

    private final String[] blocked;       // sorted custom rules
    private final byte[] packedData;      // newline-delimited sorted ASCII domains
    private final int[] blockOffsets;     // start byte offset of every 64th domain in packedData
    private final int packedCount;

    private DomainRules(String[] blocked, byte[] packedData, int[] blockOffsets, int packedCount) {
        this.blocked = blocked != null ? blocked : new String[0];
        this.packedData = packedData;
        this.blockOffsets = blockOffsets;
        this.packedCount = packedCount;
    }

    private static boolean isFastCleanAscii(String s) {
        int len = s.length();
        if (len == 0 || len > 253) return false;
        boolean hasDot = false;
        boolean hasLetter = false;
        int labelLen = 0;
        for (int i = 0; i < len; i++) {
            char c = s.charAt(i);
            if (c == '.') {
                if (labelLen == 0 || labelLen > 63 || s.charAt(i - 1) == '-') return false;
                hasDot = true;
                labelLen = 0;
            } else if (c >= 'a' && c <= 'z') {
                hasLetter = true;
                labelLen++;
            } else if ((c >= '0' && c <= '9') || c == '-') {
                if (c == '-' && labelLen == 0) return false;
                labelLen++;
            } else {
                return false;
            }
        }
        return hasDot && hasLetter && labelLen > 0 && labelLen <= 63 && s.charAt(len - 1) != '-';
    }

    public static String normalize(String input) {
        if (input == null) throw new IllegalArgumentException("Domain is missing");
        String v = input.trim();
        if (v.endsWith(".")) v = v.substring(0, v.length() - 1);
        if (isFastCleanAscii(v)) return v;
        String lower = v.toLowerCase(Locale.ROOT);
        if (isFastCleanAscii(lower)) return lower;
        if (v.isEmpty() || v.length() > 253 || v.indexOf('/') >= 0 || v.indexOf(':') >= 0 || v.indexOf('*') >= 0)
            throw new IllegalArgumentException("Use a domain only, without a URL, port, or wildcard");
        final String ascii;
        try { ascii = IDN.toASCII(v, IDN.USE_STD3_ASCII_RULES).toLowerCase(Locale.ROOT); }
        catch (IllegalArgumentException e) { throw new IllegalArgumentException("Invalid domain"); }
        if (ascii.length() > 253 || ascii.indexOf('.') < 1) throw new IllegalArgumentException("Enter a complete domain");
        String[] labels = ascii.split("\\.", -1);
        boolean allNumeric = true;
        for (String label : labels) {
            if (label.isEmpty() || label.length() > 63 || label.startsWith("-") || label.endsWith("-"))
                throw new IllegalArgumentException("Invalid domain label");
            for (int i = 0; i < label.length(); i++) {
                char c = label.charAt(i);
                if (c < '0' || c > '9') allNumeric = false;
            }
        }
        if (allNumeric) throw new IllegalArgumentException("IP addresses are not domain rules");
        return ascii;
    }

    public static DomainRules parse(String text) {
        if (text == null || text.length() > MAX_INPUT_CHARS) throw new IllegalArgumentException("Rule list is too large");
        TreeSet<String> set = new TreeSet<>();
        String[] lines = text.split("\\r?\\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            try { set.add(normalize(line)); }
            catch (IllegalArgumentException e) { throw new IllegalArgumentException("Line " + (i + 1) + ": " + e.getMessage()); }
            if (set.size() > MAX_RULES) throw new IllegalArgumentException("Too many domains (maximum " + MAX_RULES + ")");
        }
        return new DomainRules(set.toArray(new String[0]), null, null, 0);
    }

    /**
     * Loads a pre-sorted, newline-delimited lowercase ASCII domain stream into a compact indexed byte buffer
     * and merges it with parsed custom rules.
     */
    public static DomainRules loadPreSorted(InputStream sortedAsciiStream, String customText) throws IOException {
        DomainRules custom = (customText == null || customText.trim().isEmpty())
            ? new DomainRules(new String[0], null, null, 0)
            : parse(customText);
        ByteArrayOutputStream bos = new ByteArrayOutputStream(16 * 1024 * 1024);
        int[] offsets = new int[16384];
        int blockIdx = 0;
        int count = 0;
        BufferedReader reader = new BufferedReader(new InputStreamReader(sortedAsciiStream, StandardCharsets.UTF_8), 65536);
        String line;
        while ((line = reader.readLine()) != null) {
            int len = line.length();
            if (len == 0 || line.charAt(0) == '#') continue;
            if ((count & (BLOCK_STRIDE - 1)) == 0) {
                if (blockIdx == offsets.length) offsets = Arrays.copyOf(offsets, offsets.length * 2);
                offsets[blockIdx++] = bos.size();
            }
            for (int i = 0; i < len; i++) bos.write(line.charAt(i) & 0x7F);
            bos.write('\n');
            count++;
        }
        return new DomainRules(custom.blocked, bos.toByteArray(), Arrays.copyOf(offsets, blockIdx), count);
    }

    public DomainRules withCustom(String customText) {
        DomainRules custom = (customText == null || customText.trim().isEmpty())
            ? new DomainRules(new String[0], null, null, 0)
            : parse(customText);
        return new DomainRules(custom.blocked, this.packedData, this.blockOffsets, this.packedCount);
    }

    private int compareAt(int offset, String target) {
        byte[] data = this.packedData;
        int dataLen = data.length;
        int tLen = target.length();
        int i = 0;
        while (offset + i < dataLen) {
            byte b = data[offset + i];
            if (b == '\n') return i == tLen ? 0 : -1;
            if (i == tLen) return 1;
            int diff = (b & 0xFF) - target.charAt(i);
            if (diff != 0) return diff;
            i++;
        }
        return i == tLen ? 0 : -1;
    }

    private boolean packedContains(String target) {
        if (packedData == null || blockOffsets == null || blockOffsets.length == 0) return false;
        int lo = 0, hi = blockOffsets.length - 1;
        int block = -1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            int cmp = compareAt(blockOffsets[mid], target);
            if (cmp == 0) return true;
            if (cmp < 0) { block = mid; lo = mid + 1; }
            else { hi = mid - 1; }
        }
        if (block < 0) return false;
        int pos = blockOffsets[block];
        int end = (block + 1 < blockOffsets.length) ? blockOffsets[block + 1] : packedData.length;
        while (pos < end) {
            int cmp = compareAt(pos, target);
            if (cmp == 0) return true;
            if (cmp > 0) return false;
            while (pos < end && packedData[pos] != '\n') pos++;
            pos++;
        }
        return false;
    }

    public boolean blocks(String domain) {
        if (domain == null || domain.length() > 253) return false;
        String suffix = domain.trim();
        if (suffix.endsWith(".")) suffix = suffix.substring(0, suffix.length() - 1);
        while (!suffix.isEmpty()) {
            try {
                String norm = normalize(suffix);
                if (blocked.length > 0 && Arrays.binarySearch(blocked, norm) >= 0) return true;
                if (packedContains(norm)) return true;
            } catch (IllegalArgumentException ignored) { /* try next parent */ }
            int dot = suffix.indexOf('.');
            if (dot < 0) return false;
            suffix = suffix.substring(dot + 1);
        }
        return false;
    }

    public int size() { return blocked.length + packedCount; }
}
