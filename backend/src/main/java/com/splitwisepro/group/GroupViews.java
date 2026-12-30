package com.splitwisepro.group;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.splitwisepro.user.UserSummary;

public final class GroupViews {

    private GroupViews() {
    }

    /** myBalance: positive means you are owed money, negative means you owe. */
    public record GroupListItem(UUID id, String name, String description, String currency, int memberCount,
            BigDecimal myBalance) {
    }

    public record Member(UUID id, String name, String email, GroupMember.Role role, BigDecimal balance) {
    }

    public record Debt(UserSummary from, UserSummary to, BigDecimal amount) {
    }

    public record GroupDetail(UUID id, String name, String description, String currency, Instant createdAt,
            GroupMember.Role myRole, List<Member> members, List<Debt> debts) {
    }

    public record SentInvite(UUID id, String email, Instant createdAt) {
    }

    /** The invite counts either way; emailSent tells whether the person also got an email about it. */
    public record InviteResult(SentInvite invite, boolean emailSent) {
    }

    public record EmailResult(boolean emailSent) {
    }

    public record ReceivedInvite(UUID id, UUID groupId, String groupName, String invitedBy, Instant createdAt) {
    }
}
