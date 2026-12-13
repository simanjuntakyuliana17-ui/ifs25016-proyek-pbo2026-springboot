package org.delcom.ifs25016springbootjournal.usecase;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** SHA-256 untuk sidik jari isi jurnal (deteksi perubahan), BUKAN untuk password. */
final class Hashing {

    private Hashing() {
    }

    static String sha256(String text) {
        return digest("SHA-256", text);
    }

    static String digest(String algorithm, String text) {
        try {
            MessageDigest md = MessageDigest.getInstance(algorithm);
            return HexFormat.of().formatHex(md.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(algorithm + " tidak tersedia di JVM ini", e);
        }
    }
}
