package com.example.demo.security;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.interfaces.DecodedJWT;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.UUID;

@Service
public class JwtService {

    public static final String CLAIM_VERSION = "version";

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration:86400000}")
    private long expiration;

    public long getExpirationSeconds() {
        return Math.max(1L, expiration / 1000L);
    }

    public String generateAccessToken(UUID userId, Integer version) {
        return JWT.create()
                .withSubject(userId.toString())
                .withClaim(CLAIM_VERSION, version)
                .withIssuedAt(new Date())
                .withExpiresAt(new Date(System.currentTimeMillis() + expiration))
                .sign(Algorithm.HMAC256(secret));
    }

    public String generateRefreshToken(UUID userId, Integer version) {
        long refreshExpiration = 7L * 24 * 60 * 60 * 1000;
        return JWT.create()
                .withSubject(userId.toString())
                .withClaim(CLAIM_VERSION, version)
                .withIssuedAt(new Date())
                .withExpiresAt(new Date(System.currentTimeMillis() + refreshExpiration))
                .sign(Algorithm.HMAC256(secret));
    }

    public UUID extractUserId(String token) {
        return UUID.fromString(decode(token).getSubject());
    }

    public Integer extractVersion(String token) {
        return decode(token).getClaim(CLAIM_VERSION).asInt();
    }

    public boolean validateToken(String token) {
        try {
            JWT.require(Algorithm.HMAC256(secret)).build().verify(token);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private DecodedJWT decode(String token) {
        return JWT.require(Algorithm.HMAC256(secret)).build().verify(token);
    }
}
