package com.splitwisepro.user;

import java.util.UUID;

/** What other group members may see about a user. */
public record UserSummary(UUID id, String name) {

    public static UserSummary of(User user) {
        return new UserSummary(user.getId(), user.getName());
    }
}
