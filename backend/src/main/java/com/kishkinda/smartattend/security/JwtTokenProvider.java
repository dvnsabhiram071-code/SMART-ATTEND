package com.kishkinda.smartattend.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Component
public class JwtTokenProvider {
    private static final long TEMP_PWD_CHANGE_EXPIRY_MS = 15 * 60 * 1000L;

    private final SecretKey key;
    private final long expirationMs;

    public JwtTokenProvider(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.expiration-ms}") long expirationMs) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = expirationMs;
    }

    public String generateToken(UserPrincipal principal) {
        return generateToken(principal, false);
    }

    public String generateToken(UserPrincipal principal, boolean passwordChangeOnly) {
        Date now = new Date();
        long ttl = passwordChangeOnly ? Math.min(expirationMs, TEMP_PWD_CHANGE_EXPIRY_MS) : expirationMs;
        Date expiry = new Date(now.getTime() + ttl);
        return Jwts.builder()
                .subject(String.valueOf(principal.getId()))
                .claim("userCode", principal.getUserCode())
                .claim("email", principal.getEmail())
                .claim("role", principal.getRole().name())
                .claim("pwdChangeOnly", passwordChangeOnly)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(key)
                .compact();
    }

    public Long getUserIdFromToken(String token) {
        Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        return Long.parseLong(claims.getSubject());
    }

    public boolean isPasswordChangeOnly(String token) {
        Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        return Boolean.TRUE.equals(claims.get("pwdChangeOnly", Boolean.class));
    }

    public boolean validateToken(String token) {
        try {
            Jwts.parser().verifyWith(key).build().parseSignedClaims(token);
            return true;
        } catch (Exception ex) {
            return false;
        }
    }
}
