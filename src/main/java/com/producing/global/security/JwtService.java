package com.producing.global.security;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

@Component
public class JwtService {

    private final SecretKey key;
    private final Duration ttl;

    // Base64-encoded key of at least 32 bytes. Set it with the JWT_SECRET environment
    // variable or in config/application.yaml (git-ignored); never commit it.
    public JwtService(@Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.ttl:12h}") Duration ttl) {
        this.ttl = ttl;
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
    }

    private SecretKey key() {
        return key;
    }

    public String generateAccessToken(
            UUID userId,
            String email,
            String role) {
        return generateAccessToken(userId, email, role, ttl);
    }

    public String generateAccessToken(
            UUID userId,
            String email,
            String role,
            Duration ttl) {
        Instant now = Instant.now();

        return Jwts.builder()
                .subject(userId.toString())
                .claim("email", email)
                .claim("role", role)
                .id(UUID.randomUUID().toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(
                        now.plus(ttl)))
                .signWith(key())
                .compact();
    }

    public Optional<AuthPrincipal> parse(String token) {
        try {

            Claims claims = Jwts.parser()
                    .verifyWith(key())
                    .build().parseSignedClaims(token)
                    .getPayload();

            UUID userId = UUID.fromString(claims.getSubject());
            String email = claims.get("email", String.class);
            String role = claims.get("role", String.class);
            return Optional.of(new AuthPrincipal(userId, email, role));

        } catch (JwtException | IllegalArgumentException e) {

            return Optional.empty();

        }
    }

}
