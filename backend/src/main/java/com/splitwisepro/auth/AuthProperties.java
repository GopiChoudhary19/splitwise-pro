package com.splitwisepro.auth;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app")
public record AuthProperties(Jwt jwt, RefreshToken refreshToken) {

    public record Jwt(String secret, Duration accessTokenTtl) {
    }

    public record RefreshToken(Duration ttl, boolean secureCookie) {
    }
}
