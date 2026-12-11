package com.minor.app.filter;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Minimal IPv4 / UDP DNS packet support. Never accepts fragmented IP packets. */
public final class DnsPacket {
    public final byte[] source;
    public final byte[] destination;
    public final int sourcePort;
    public final int destinationPort;
    public final byte[] dns;
    public final String questionName;
    public final int questionEnd;

    private DnsPacket(byte[] source, byte[] destination, int sourcePort, int destinationPort,
                      byte[] dns, String questionName, int questionEnd) {
        this.source = source; this.destination = destination; this.sourcePort = sourcePort;
        this.destinationPort = destinationPort; this.dns = dns; this.questionName = questionName;
        this.questionEnd = questionEnd;
    }
    private static int u8(byte[] b, int i) { return b[i] & 255; }
    private static int u16(byte[] b, int i) { return (u8(b, i) << 8) | u8(b, i+1); }
    private static void put16(byte[] b, int i, int v) { b[i] = (byte)(v >>> 8); b[i+1] = (byte)v; }

    /** Return null for malformed, non-DNS, non-UDP, IPv6, or fragmented input. */
    public static DnsPacket parse(byte[] packet, int len) {
        if (packet == null || len < 40 || len > packet.length) return null;
        int version = u8(packet, 0) >>> 4, ihl = (u8(packet, 0) & 15) * 4;
        if (version != 4 || ihl < 20 || ihl + 8 > len || u8(packet, 9) != 17) return null;
        int total = u16(packet, 2);
        if (total < ihl + 20 || total > len || (u16(packet, 6) & 0x3fff) != 0) return null;
        int udpLen = u16(packet, ihl + 4);
        if (udpLen < 20 || ihl + udpLen > total || u16(packet, ihl + 2) != 53) return null;
        byte[] d = Arrays.copyOfRange(packet, ihl + 8, ihl + udpLen);
        // Standard query, one question. Ignore unsupported records and query types safely.
        if ((u8(d, 2) & 0xF8) != 0 || u16(d, 4) != 1) return null;
        int pos = 12;
        StringBuilder host = new StringBuilder();
        while (true) {
            if (pos >= d.length) return null;
            int n = u8(d, pos++);
            if (n == 0) break;
            if (n > 63 || pos + n > d.length || host.length() + n + 1 > 253) return null;
            if (host.length() > 0) host.append('.');
            for (int j = 0; j < n; j++) {
                int ch = u8(d, pos++);
                // DNS wire names should be ASCII (IDN names encoded as punycode).
                if (ch < 33 || ch > 126 || ch == '.') return null;
                host.append((char)ch);
            }
        }
        if (host.length() == 0 || pos + 4 > d.length) return null;
        return new DnsPacket(Arrays.copyOfRange(packet, 12, 16), Arrays.copyOfRange(packet, 16, 20),
                u16(packet, ihl), u16(packet, ihl+2), d, host.toString(), pos + 4);
    }
    /** Local DNS response with NXDOMAIN (3) or SERVFAIL (2), preserving the question. */
    public byte[] errorResponse(int rcode) {
        if (rcode != 2 && rcode != 3) throw new IllegalArgumentException("Unsupported response code");
        byte[] out = Arrays.copyOf(dns, questionEnd);
        out[2] = (byte)(0x80 | (dns[2] & 0x01)); // QR + original RD
        out[3] = (byte)(0x80 | rcode); // RA, RCODE
        put16(out, 4, 1); put16(out, 6, 0); put16(out, 8, 0); put16(out, 10, 0);
        return out;
    }
    /** Reject unrelated, malformed or mismatched upstream replies. */
    public boolean matchesResponse(byte[] response) {
        if (response == null || response.length < 12 || response.length > 1472 ||
            response[0] != dns[0] || response[1] != dns[1] || (u8(response, 2) & 0x80) == 0 ||
            u16(response, 4) != 1) return false;
        // Standard DNS replies normally echo the question verbatim, including case and QTYPE/QCLASS.
        if (response.length < questionEnd) return false;
        for (int i = 12; i < questionEnd; i++) if (response[i] != dns[i]) return false;
        return true;
    }
    /** Build IPv4/UDP response; zero UDP checksum is permitted for IPv4. */
    public byte[] wrapResponse(byte[] payload) {
        if (payload == null || payload.length > 1472) throw new IllegalArgumentException("DNS reply too large");
        int total = 20 + 8 + payload.length;
        byte[] out = new byte[total];
        out[0] = 0x45; put16(out, 2, total); out[8] = 64; out[9] = 17;
        System.arraycopy(destination, 0, out, 12, 4); System.arraycopy(source, 0, out, 16, 4);
        put16(out, 10, checksum(out, 0, 20));
        put16(out, 20, destinationPort); put16(out, 22, sourcePort); put16(out, 24, 8 + payload.length);
        System.arraycopy(payload, 0, out, 28, payload.length);
        return out;
    }
    private static int checksum(byte[] b, int start, int length) {
        long sum = 0;
        for (int i = start; i < start + length; i += 2)
            sum += (u8(b, i) << 8) | (i + 1 < start + length ? u8(b, i + 1) : 0);
        while ((sum >>> 16) != 0) sum = (sum & 0xffff) + (sum >>> 16);
        return (int)(~sum) & 0xffff;
    }
}
