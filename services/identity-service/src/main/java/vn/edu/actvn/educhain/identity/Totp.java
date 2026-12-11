package vn.edu.actvn.educhain.identity;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.security.SecureRandom;

/**
 * TOTP theo RFC 6238 (HMAC-SHA1, buoc 30 giay, 6 chu so) - tuong thich Google Authenticator.
 * Cho phep lech +-1 buoc de bu sai lech dong ho.
 */
public final class Totp {
    private Totp() {}

    private static final String B32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";

    public static String newSecret() {
        byte[] b = new byte[20];
        new SecureRandom().nextBytes(b);
        return base32Encode(b);
    }

    public static String code(String base32Secret, long epochSeconds) {
        return hotp(base32Decode(base32Secret), epochSeconds / 30);
    }

    public static boolean verify(String base32Secret, String code, long epochSeconds) {
        return matchedStep(base32Secret, code, epochSeconds) >= 0;
    }

    /** Buoc thoi gian (30 giay) ma ma OTP khop, cho phep lech +-1 buoc; -1 neu khong khop. */
    public static long matchedStep(String base32Secret, String code, long epochSeconds) {
        if (base32Secret == null || code == null || !code.matches("\\d{6}")) return -1;
        byte[] key = base32Decode(base32Secret);
        long step = epochSeconds / 30;
        for (long s = step - 1; s <= step + 1; s++) {
            if (java.security.MessageDigest.isEqual(hotp(key, s).getBytes(), code.getBytes())) return s;
        }
        return -1;
    }

    public static String otpauthUri(String issuer, String account, String secret) {
        return "otpauth://totp/" + issuer + ":" + account + "?secret=" + secret + "&issuer=" + issuer;
    }

    static String hotp(byte[] key, long counter) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(key, "HmacSHA1"));
            byte[] h = mac.doFinal(ByteBuffer.allocate(8).putLong(counter).array());
            int o = h[h.length - 1] & 0x0f;
            int bin = ((h[o] & 0x7f) << 24) | ((h[o + 1] & 0xff) << 16) | ((h[o + 2] & 0xff) << 8) | (h[o + 3] & 0xff);
            return String.format("%06d", bin % 1_000_000);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static String base32Encode(byte[] data) {
        StringBuilder sb = new StringBuilder();
        int buffer = 0, bits = 0;
        for (byte b : data) {
            buffer = (buffer << 8) | (b & 0xff);
            bits += 8;
            while (bits >= 5) {
                sb.append(B32.charAt((buffer >> (bits - 5)) & 31));
                bits -= 5;
            }
        }
        if (bits > 0) sb.append(B32.charAt((buffer << (5 - bits)) & 31));
        return sb.toString();
    }

    static byte[] base32Decode(String s) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int buffer = 0, bits = 0;
        for (char c : s.toUpperCase().replace("=", "").toCharArray()) {
            int v = B32.indexOf(c);
            if (v < 0) throw new IllegalArgumentException("Base32 khong hop le");
            buffer = (buffer << 5) | v;
            bits += 5;
            if (bits >= 8) {
                out.write((buffer >> (bits - 8)) & 0xff);
                bits -= 8;
            }
        }
        return out.toByteArray();
    }
}
