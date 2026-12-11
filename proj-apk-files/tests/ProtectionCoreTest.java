package com.minor.app.ai;

import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** Standalone deterministic tests. Test strings are dummy terms, not real user data. */
public class ProtectionCoreTest {
    static int checks = 0;
    static void check(boolean ok, String why) { checks++; if (!ok) throw new AssertionError(why); }
    public static void main(String[] args) {
        List<TextMatcher.Entry> dict = Arrays.asList(
            new TextMatcher.Entry("badd", "en", 4),
            new TextMatcher.Entry("rude phrase", "en", 3),
            new TextMatcher.Entry("xxx", "en", 3),
            new TextMatcher.Entry("कुत्ता", "hi", 2),
            new TextMatcher.Entry("వెధవ", "te", 2));
        TextMatcher m = new TextMatcher(dict);
        check(m.scan("BADD").get(0).severity == 4, "severity & case");
        check(!m.scan("baaaaadd").isEmpty(), "stretched word");
        check(!m.scan("b.4.d.d").isEmpty(), "separated leet");
        check(!m.scan("rude phrase").isEmpty(), "multiword entry");
        check(m.scan("nice badd తెలుగు").get(0).severity == 4, "mixed scripts");
        check(m.scan("తెలుగు వెధవ").get(0).severity == 2, "Telugu combining marks");
        check(m.scan("test कुत्ता").get(0).severity == 2, "Hindi combining marks");
        check(m.scan("x").isEmpty(), "short entry does not match single letter");
        check(m.scan("xxx").size()==1, "short exact entry");
        check(m.scan("notbaddness").isEmpty(), "word boundary");
        check(m.scan(null).isEmpty(), "null");
        check(VisionPolicy.decide(.99f,.01f,60)==VisionPolicy.Level.SAFE,"low");
        check(VisionPolicy.decide(.70f,.30f,60)==VisionPolicy.Level.MEDIUM,"medium");
        check(VisionPolicy.decide(.40f,.60f,60)==VisionPolicy.Level.HIGH,"high");
        check(VisionPolicy.decide(.1f,.9f,60)==VisionPolicy.Level.BLOCK,"block");
        check(VisionPolicy.decide(.5f,.5f,100)==VisionPolicy.Level.HIGH,"sensitivity changes threshold");
        check(VisionPolicy.decide(.5f,.5f,0)==VisionPolicy.Level.MEDIUM,"lower sensitivity");
        check(VisionPolicy.decide(Float.NaN,0.5f,60)==VisionPolicy.Level.UNKNOWN,"NaN");
        check(VisionPolicy.decide(Float.POSITIVE_INFINITY,0.5f,60)==VisionPolicy.Level.UNKNOWN,"infinity");
        check(VisionPolicy.decide(0,0,60)==VisionPolicy.Level.UNKNOWN,"zero sum");
        check(VisionPolicy.decide(-1,2,60)==VisionPolicy.Level.UNKNOWN,"invalid values");
        check(VisionPolicy.decide(.1f,.1f,60)==VisionPolicy.Level.UNKNOWN,"non-probability output");
        Random r = new Random(43);
        for(int i=0;i<10000;i++) {
            int n=r.nextInt(100); StringBuilder b=new StringBuilder();
            for (int j=0;j<n;j++) b.append((char)r.nextInt(65536));
            m.scan(b.toString()); checks++;
        }
        System.out.println("PASS: " + checks + " assertions (offline matcher, vision policy, deterministic fuzz)");
    }
}
