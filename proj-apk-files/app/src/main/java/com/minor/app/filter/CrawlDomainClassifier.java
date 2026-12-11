package com.minor.app.filter;

import android.content.Context;
import android.util.Log;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * On-device Naive Bayes character n-gram & subword classifier trained on 950k+ crawled adult domains
 * vs clean safe domains. Catches brand-new / zero-day adult mirror domains not yet in static lists.
 */
public final class CrawlDomainClassifier {
    private static final String ASSET = "models/crawl_domain_nb.json";
    private static volatile CrawlDomainClassifier instance;

    private final double threshold;
    private final Set<String> allowlist;
    private final String[] adultSubstrings;
    private final Map<String, Double> weights;

    private CrawlDomainClassifier(double threshold, Set<String> allowlist, String[] adultSubstrings, Map<String, Double> weights) {
        this.threshold = threshold;
        this.allowlist = allowlist;
        this.adultSubstrings = adultSubstrings;
        this.weights = weights;
    }

    public static CrawlDomainClassifier get(Context context) {
        CrawlDomainClassifier cur = instance;
        if (cur != null) return cur;
        synchronized (CrawlDomainClassifier.class) {
            if (instance == null) instance = load(context.getApplicationContext());
            return instance;
        }
    }

    private static CrawlDomainClassifier load(Context context) {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                context.getAssets().open(ASSET), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder(70_000);
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            JSONObject obj = new JSONObject(sb.toString());
            double threshold = obj.optDouble("threshold", 12.73);
            Set<String> allow = new HashSet<>();
            JSONArray allowArr = obj.optJSONArray("allowlist");
            if (allowArr != null) {
                for (int i = 0; i < allowArr.length(); i++) allow.add(allowArr.getString(i).toLowerCase(Locale.ROOT));
            }
            JSONArray subArr = obj.optJSONArray("adult_substrings");
            String[] subs = new String[subArr != null ? subArr.length() : 0];
            if (subArr != null) {
                for (int i = 0; i < subArr.length(); i++) subs[i] = subArr.getString(i).toLowerCase(Locale.ROOT);
            }
            Map<String, Double> w = new HashMap<>(6000);
            JSONObject wObj = obj.getJSONObject("weights");
            Iterator<String> keys = wObj.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                w.put(k, wObj.getDouble(k));
            }
            return new CrawlDomainClassifier(threshold, allow, subs, w);
        } catch (Exception e) {
            Log.w("MinorDomainML", "Could not load crawl domain model", e);
            return new CrawlDomainClassifier(999.0, new HashSet<>(), new String[0], new HashMap<>());
        }
    }

    public boolean isAvailable() { return !weights.isEmpty(); }

    public boolean isAllowlisted(String domain) {
        if (domain == null || domain.isEmpty()) return false;
        String suffix = domain.toLowerCase(Locale.ROOT);
        if (suffix.endsWith(".")) suffix = suffix.substring(0, suffix.length() - 1);
        while (!suffix.isEmpty()) {
            if (allowlist.contains(suffix)) return true;
            int dot = suffix.indexOf('.');
            if (dot < 0) break;
            suffix = suffix.substring(dot + 1);
        }
        return false;
    }

    public boolean isAdultDomain(String rawDomain) {
        if (rawDomain == null || weights.isEmpty()) return false;
        String d;
        try { d = DomainRules.normalize(rawDomain); }
        catch (IllegalArgumentException e) { return false; }
        if (isAllowlisted(d)) return false;

        String[] parts = d.split("\\.");
        if (parts.length < 2) return false;
        String sld;
        String tld;
        String secondLast = parts[parts.length - 2];
        String last = parts[parts.length - 1];
        if (parts.length >= 3 && last.length() == 2 &&
                ("co".equals(secondLast) || "com".equals(secondLast) || "org".equals(secondLast) ||
                 "net".equals(secondLast) || "gov".equals(secondLast) || "ac".equals(secondLast) || "edu".equals(secondLast))) {
            sld = parts[parts.length - 3];
            tld = secondLast + "." + last;
        } else {
            sld = secondLast;
            tld = last;
        }

        // Fast substring match for explicit adult brands & mirrors
        for (String sub : adultSubstrings) {
            if (d.contains(sub)) return true;
        }

        Set<String> feats = new HashSet<>();
        feats.add("tld:" + tld);
        StringBuilder clean = new StringBuilder(sld.length() + 2);
        clean.append('^');
        for (int i = 0; i < sld.length(); i++) {
            char c = sld.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) clean.append(c);
        }
        clean.append('$');
        String padded = clean.toString();
        for (int n = 4; n <= 5; n++) {
            for (int i = 0; i <= padded.length() - n; i++) {
                feats.add(padded.substring(i, i + n));
            }
        }
        for (String tok : sld.split("[-0-9]+")) {
            if (tok.length() >= 3) feats.add("w:" + tok);
        }

        double score = 0.0;
        for (String f : feats) {
            Double v = weights.get(f);
            if (v != null) score += v;
        }
        return score >= threshold;
    }
}
