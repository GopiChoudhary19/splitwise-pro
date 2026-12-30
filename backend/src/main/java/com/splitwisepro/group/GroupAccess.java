package com.splitwisepro.group;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.splitwisepro.common.ApiException;

/** The one place that decides who may touch a group. Outsiders get "not found", so group ids reveal nothing. */
@Component
public class GroupAccess {

    public record Access(ExpenseGroup group, GroupMember member) {
    }

    private final ExpenseGroupRepository groups;
    private final GroupMemberRepository members;

    public GroupAccess(ExpenseGroupRepository groups, GroupMemberRepository members) {
        this.groups = groups;
        this.members = members;
    }

    public Access read(UUID groupId, UUID userId) {
        return new Access(groups.findById(groupId).orElseThrow(GroupAccess::notFound), requireMember(groupId, userId));
    }

    /**
     * Locks the group until the transaction ends. Everything that changes balances or membership goes through here, so
     * for example nobody can leave a group while an expense that includes them is being saved.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Access write(UUID groupId, UUID userId) {
        ExpenseGroup group = groups.findAndLockById(groupId).orElseThrow(GroupAccess::notFound);
        return new Access(group, requireMember(groupId, userId));
    }

    public Set<UUID> memberIds(UUID groupId) {
        return members.findByGroupIdOrderByJoinedAt(groupId).stream()
                .map(GroupMember::getUserId).collect(Collectors.toSet());
    }

    private GroupMember requireMember(UUID groupId, UUID userId) {
        return members.findByGroupIdAndUserId(groupId, userId).orElseThrow(GroupAccess::notFound);
    }

    private static ApiException notFound() {
        return ApiException.notFound("Group not found.");
    }
}
