package com.splitwisepro.user;

import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

/** Resolves user ids to display names in one query. */
@Component
public class UserDirectory {

    private final UserRepository users;

    public UserDirectory(UserRepository users) {
        this.users = users;
    }

    public Map<UUID, UserSummary> summaries(Collection<UUID> ids) {
        return users.findAllById(new HashSet<>(ids)).stream()
                .map(UserSummary::of)
                .collect(Collectors.toMap(UserSummary::id, Function.identity()));
    }

    public String nameOf(UUID id) {
        return users.findById(id).orElseThrow().getName();
    }
}
