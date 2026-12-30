package com.splitwisepro.user;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.splitwisepro.common.ApiException;
import com.splitwisepro.common.CurrentUserId;

@RestController
public class UserController {

    public record Me(UUID id, String name, String email) {

        public static Me of(User user) {
            return new Me(user.getId(), user.getName(), user.getEmail());
        }
    }

    private final UserRepository users;

    public UserController(UserRepository users) {
        this.users = users;
    }

    @GetMapping("/api/me")
    Me me(@CurrentUserId UUID userId) {
        return users.findById(userId).map(Me::of)
                .orElseThrow(() -> ApiException.unauthorized("Please sign in again."));
    }
}
