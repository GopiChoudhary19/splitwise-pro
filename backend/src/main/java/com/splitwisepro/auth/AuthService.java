package com.splitwisepro.auth;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.splitwisepro.common.ApiException;
import com.splitwisepro.user.User;
import com.splitwisepro.user.UserRepository;

@Service
public class AuthService {

    /** BCrypt ignores everything after this many bytes. */
    private static final int MAX_PASSWORD_BYTES = 72;

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttemptService loginAttempts;
    private final String unknownUserHash;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, LoginAttemptService loginAttempts) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.loginAttempts = loginAttempts;
        this.unknownUserHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    public User register(String name, String email, String password) {
        if (isTooLong(password)) {
            throw ApiException.badRequest("That password is too long. Use at most 72 characters.");
        }
        if (users.existsByEmail(User.normalizeEmail(email))) {
            throw ApiException.conflict("An account with this email already exists.");
        }
        return users.save(new User(name.strip(), email, passwordEncoder.encode(password)));
    }

    public User login(String rawEmail, String password) {
        String email = User.normalizeEmail(rawEmail);
        if (loginAttempts.isBlocked(email)) {
            throw ApiException.tooManyRequests("Too many failed attempts. Try again in 15 minutes.");
        }
        User user = users.findByEmail(email).orElse(null);
        // Always check a hash, so response time doesn't reveal which emails have accounts.
        String hash = user == null ? unknownUserHash : user.getPasswordHash();
        boolean matches = !isTooLong(password) && passwordEncoder.matches(password, hash);
        if (user == null || !matches) {
            loginAttempts.recordFailure(email);
            throw ApiException.unauthorized("Incorrect email or password.");
        }
        loginAttempts.reset(email);
        return user;
    }

    private static boolean isTooLong(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES;
    }
}
