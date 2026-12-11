package com.minor.app.guardian;

import java.util.Arrays;
import java.util.Map;
import java.util.Random;

/** Standalone unit checks only; does not exercise Android storage or UI. */
public class GuardianCoreTest {
    static int checks;
    static void check(boolean v, String why) { checks++; if (!v) throw new AssertionError(why); }
    static String hex(byte[] data) { StringBuilder b = new StringBuilder(); for (byte v : data) b.append(String.format("%02x", v & 255)); return b.toString(); }
    public static void main(String[] args) throws Exception {
        check(PinCrypto.validPin("123456"), "valid 6");
        check(PinCrypto.validPin("12345678"), "valid 8");
        check(!PinCrypto.validPin("12345") && !PinCrypto.validPin("１２３４５６"), "ASCII length");
        check(!PinCrypto.validPin(null), "null");
        byte[] salt = new byte[16]; for (int i=0;i<salt.length;i++) salt[i]=(byte)i;
        byte[] expected = PinCrypto.derive("123456".toCharArray(),salt,210000);
        check(hex(expected).equals("f7ceaac6731b326cee1f24b730af45ee0cf811722e84c8c0b9b525c0b1691d3a"), "PBKDF2 known vector");
        check(PinCrypto.verify("123456",salt,expected,210000), "PIN matches");
        check(!PinCrypto.verify("654321",salt,expected,210000), "wrong PIN rejected");
        check(!PinCrypto.verify("123456",salt,new byte[3],210000), "wrong hash length rejected");
        check(!Arrays.equals(PinCrypto.newSalt(),PinCrypto.newSalt()), "independent random salts");
        UsageAccumulator u = new UsageAccumulator(0, 10000);
        u.resume(1000,"a","A"); u.resume(2000,"a","B"); u.pause(3000,"a","A");
        u.screen(4000,false); u.screen(7000,true); u.pause(8000,"a","B");
        Map<String,Long> totals = u.finish();
        check(totals.get("a") == 4000L, "union and screen off");
        u = new UsageAccumulator(1000, 5000); u.resume(1500,"a","A"); u.resume(2500,"b","B");
        u.pause(4000,"a","A"); totals=u.finish();
        check(totals.get("a")==2500L && totals.get("b")==2500L, "multi-window package union");
        u = new UsageAccumulator(0, 5000); u.resume(100,"a","A"); u.pause(200,"a","A"); u.pause(300,"a","A");
        check(u.finish().get("a")==100L,"duplicate pause doesn't double count");
        u = new UsageAccumulator(0,5000); u.resume(1000,"a","A"); u.resume(1000,"a","A"); u.pause(2000,"a","A");
        check(u.finish().get("a")==1000L,"duplicate resume same class");
        Random r = new Random(55); u = new UsageAccumulator(0, 100000);
        for (int i=0;i<10000;i++) { long tm=i*10L; if(r.nextBoolean()) u.resume(tm,"x","A"); else u.pause(tm,"x","A"); checks++; }
        for (long total : u.finish().values()) check(total >= 0 && total <= 100000,"bounded total");
        System.out.println("PASS: " + checks + " assertions (PIN crypto, usage union and deterministic fuzz)");
    }
}
