package com.minor.app.filter;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.io.ByteArrayOutputStream;

/** Standalone test: no Android SDK, test libraries or network required. */
public class FilterCoreTest {
    private static int assertions = 0;
    private static void check(boolean b, String why) {
        assertions++;
        if (!b) throw new AssertionError(why);
    }
    private static void invalid(String input) {
        boolean failed = false;
        try { DomainRules.parse(input); } catch (IllegalArgumentException expected) { failed = true; }
        check(failed, "Expected invalid rule: " + input);
    }
    private static byte[] query(String name) {
        ByteArrayOutputStream dns = new ByteArrayOutputStream();
        byte[] head = {0x12,0x34,1,0,0,1,0,0,0,0,0,0};
        dns.write(head,0,head.length);
        for (String label : name.split("\\.")) {
            byte[] v = label.getBytes(StandardCharsets.US_ASCII);
            dns.write(v.length); dns.write(v,0,v.length);
        }
        dns.write(0); dns.write(0); dns.write(1); dns.write(0); dns.write(1);
        byte[] d = dns.toByteArray(), p = new byte[d.length + 28];
        p[0]=0x45; p[2]=(byte)(p.length >>> 8); p[3]=(byte)p.length; p[8]=64; p[9]=17;
        p[12]=10; p[15]=1; p[16]=10; p[18]=0; p[19]=2;
        p[20]=0x30; p[21]=0x39; p[22]=0; p[23]=53;
        int udp = d.length + 8; p[24]=(byte)(udp >>> 8); p[25]=(byte)udp;
        System.arraycopy(d,0,p,28,d.length); return p;
    }
    public static void main(String[] args) {
        DomainRules rules = DomainRules.parse("#comment\nExample.COM.\nEXAMPLE.com\nbücher.example\nblocked.minor.test\n");
        check(rules.size()==3,"dedup");
        check(rules.blocks("example.com"),"exact");
        check(rules.blocks("WWW.Example.com."),"subdomain / case / trailing dot");
        check(rules.blocks("_service.example.com"),"service label cannot bypass parent rule");
        check(!rules.blocks("badexample.com"),"label boundary");
        check(!rules.blocks("example.com.evil.test"),"suffix boundary");
        check(rules.blocks("xn--bcher-kva.example"),"idn");
        check(!rules.blocks("good.test"),"not listed");
        invalid("https://example.com/a"); invalid("*.example.com"); invalid("example.com:443");
        invalid("example..com"); invalid("127.0.0.1"); invalid("localhost"); invalid("-x.example");
        invalid("test.example\nbad..example");
        check(DomainRules.parse("").size()==0,"empty list");
        byte[] input=query("blocked.minor.test"); DnsPacket p=DnsPacket.parse(input,input.length);
        check(p!=null,"packet accepted"); check(p.questionName.equals("blocked.minor.test"),"name");
        check(p.sourcePort==12345 && p.destinationPort==53,"ports");
        byte[] nxd=p.errorResponse(3); check((nxd[2]&255)==0x81 && (nxd[3]&255)==0x83,"nxdomain flags");
        check(p.matchesResponse(nxd),"response matches");
        byte[] wrapped=p.wrapResponse(nxd);
        check(wrapped.length==nxd.length+28,"response packet size");
        check(wrapped[12]==input[16] && wrapped[16]==input[12],"reversed addresses");
        check((wrapped[21]&255)==53 && (wrapped[22]&255)==0x30 && (wrapped[23]&255)==0x39,"reversed ports");
        check((p.errorResponse(2)[3]&15)==2,"servfail");
        byte[] wrong=nxd.clone(); wrong[0]++; check(!p.matchesResponse(wrong),"reject ID mismatch");
        wrong=nxd.clone(); wrong[12]++; check(!p.matchesResponse(wrong),"reject different question");
        wrong=nxd.clone(); wrong[2]=0; check(!p.matchesResponse(wrong),"reject query as reply");
        check(!p.matchesResponse(new byte[12]),"reject short response");
        check(!p.matchesResponse(new byte[1473]),"reject oversized response");
        check(DnsPacket.parse(input,0)==null,"empty packet");
        check(DnsPacket.parse(input,input.length+1)==null,"invalid length");
        for(int i=0;i<input.length;i++) check(DnsPacket.parse(input,i)==null,"truncation at "+i);
        byte[] bad=input.clone(); bad[0]=0x60; check(DnsPacket.parse(bad,bad.length)==null,"IPv6");
        bad=input.clone(); bad[9]=6; check(DnsPacket.parse(bad,bad.length)==null,"TCP");
        bad=input.clone(); bad[6]=0x20; check(DnsPacket.parse(bad,bad.length)==null,"fragment");
        bad=input.clone(); bad[23]=54; check(DnsPacket.parse(bad,bad.length)==null,"not DNS port");
        bad=input.clone(); bad[40]=(byte)0xc0; check(DnsPacket.parse(bad,bad.length)==null,"compression in question");
        bad=input.clone(); bad[32]=0; bad[33]=2; check(DnsPacket.parse(bad,bad.length)==null,"multiple questions");
        java.util.Random random = new java.util.Random(11);
        for(int i=0;i<10000;i++) {
            byte[] fuzz=new byte[random.nextInt(220)]; random.nextBytes(fuzz);
            DnsPacket.parse(fuzz, fuzz.length); assertions++;
        }
        System.out.println("PASS: " + assertions + " assertions (DNS/rules, malformed packets, deterministic fuzz)");
    }
}
