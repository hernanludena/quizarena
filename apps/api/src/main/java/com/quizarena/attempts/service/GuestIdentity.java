package com.quizarena.attempts.service;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
public final class GuestIdentity {
    private GuestIdentity() {}
    public static String uuid(String value) {
        try {
            String canonical = UUID.fromString(value).toString();
            if (!canonical.equals(value)) throw new IllegalArgumentException();
            return canonical;
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid guest token or attempt ID");
        }
    }
    public static String hash(String token) {
        String valid = uuid(token);
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(valid.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
