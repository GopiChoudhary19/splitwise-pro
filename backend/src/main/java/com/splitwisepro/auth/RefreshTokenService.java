package com.splitwisepro.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

/**
 * Opaque refresh tokens kept in Redis, so that signing out really ends a session. Only a hash of each token is stored.
 */
@Service
public class RefreshTokenService {

    /** A replaced token still works for a moment, so two browser tabs refreshing together don't sign each other out. */
    private static final Duration ROTATION_GRACE = Duration.ofSeconds(30);

    private final StringRedisTemplate redis;
    private final AuthProperties properties;
    private final SecureRandom random = new SecureRandom();

    public RefreshTokenService(StringRedisTemplate redis, AuthProperties properties) {
        this.redis = redis;
        this.properties = properties;
    }

    public String issue(UUID userId) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        redis.opsForValue().set(key(token), userId.toString(), properties.refreshToken().ttl());
        return token;
    }

    /** Returns the token's owner and retires the token. */
    public Optional<UUID> consume(String token) {
        String key = key(token);
        String userId = redis.opsForValue().get(key);
        if (userId == null) {
            return Optional.empty();
        }
        Long remainingSeconds = redis.getExpire(key);
        if (remainingSeconds != null && remainingSeconds > ROTATION_GRACE.toSeconds()) {
            redis.expire(key, ROTATION_GRACE);
        }
        return Optional.of(UUID.fromString(userId));
    }

    public void revoke(String token) {
        redis.delete(key(token));
    }

    private static String key(String token) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return "refresh-token:" + HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
