package com.splitwisepro.auth;

import java.time.Duration;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

/** Slows down password guessing: after too many failures an account can't be tried again for a while. */
@Service
public class LoginAttemptService {

    static final int MAX_FAILURES = 10;
    private static final Duration WINDOW = Duration.ofMinutes(15);

    private final StringRedisTemplate redis;

    public LoginAttemptService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public boolean isBlocked(String email) {
        String failures = redis.opsForValue().get(key(email));
        return failures != null && Integer.parseInt(failures) >= MAX_FAILURES;
    }

    public void recordFailure(String email) {
        // Create the counter with its expiry first, so a counter can never exist without one.
        redis.opsForValue().setIfAbsent(key(email), "0", WINDOW);
        redis.opsForValue().increment(key(email));
    }

    public void reset(String email) {
        redis.delete(key(email));
    }

    private static String key(String email) {
        return "login-failures:" + email;
    }
}
