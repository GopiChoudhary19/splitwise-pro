package com.splitwisepro.auth;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.splitwisepro.common.ApiException;
import com.splitwisepro.user.User;
import com.splitwisepro.user.UserController.Me;
import com.splitwisepro.user.UserRepository;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    static final String REFRESH_COOKIE = "refresh_token";

    public record RegisterRequest(
            @NotBlank(message = "Enter your name") @Size(max = 80, message = "Use at most 80 characters") String name,
            @NotBlank(message = "Enter your email") @Email(message = "Enter a valid email")
            @Size(max = 254, message = "Use at most 254 characters") String email,
            @NotBlank(message = "Choose a password")
            @Size(min = 8, max = 72, message = "Use 8 to 72 characters") String password) {
    }

    public record LoginRequest(
            @NotBlank(message = "Enter your email") String email,
            @NotBlank(message = "Enter your password") String password) {
    }

    public record AuthResponse(String accessToken, Me user) {
    }

    private final AuthService authService;
    private final AccessTokenService accessTokens;
    private final RefreshTokenService refreshTokens;
    private final UserRepository users;
    private final AuthProperties properties;

    public AuthController(AuthService authService, AccessTokenService accessTokens, RefreshTokenService refreshTokens,
            UserRepository users, AuthProperties properties) {
        this.authService = authService;
        this.accessTokens = accessTokens;
        this.refreshTokens = refreshTokens;
        this.users = users;
        this.properties = properties;
    }

    @PostMapping("/register")
    ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return signedIn(HttpStatus.CREATED,
                authService.register(request.name(), request.email(), request.password()));
    }

    @PostMapping("/login")
    ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return signedIn(HttpStatus.OK, authService.login(request.email(), request.password()));
    }

    @PostMapping("/refresh")
    ResponseEntity<AuthResponse> refresh(@CookieValue(name = REFRESH_COOKIE, required = false) String token) {
        UUID userId = (token == null ? Optional.<UUID>empty() : refreshTokens.consume(token))
                .orElseThrow(() -> ApiException.unauthorized("Please sign in."));
        User user = users.findById(userId).orElseThrow(() -> ApiException.unauthorized("Please sign in."));
        return signedIn(HttpStatus.OK, user);
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logout(@CookieValue(name = REFRESH_COOKIE, required = false) String token) {
        if (token != null) {
            refreshTokens.revoke(token);
        }
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString())
                .build();
    }

    private ResponseEntity<AuthResponse> signedIn(HttpStatus status, User user) {
        ResponseCookie cookie = cookie(refreshTokens.issue(user.getId()), properties.refreshToken().ttl());
        return ResponseEntity.status(status)
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(new AuthResponse(accessTokens.issue(user.getId()), Me.of(user)));
    }

    private ResponseCookie cookie(String value, Duration maxAge) {
        return ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true)
                .secure(properties.refreshToken().secureCookie())
                .sameSite("Strict")
                .path("/api/auth")
                .maxAge(maxAge)
                .build();
    }
}
