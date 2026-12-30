package com.splitwisepro.group;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.splitwisepro.common.ApiException;
import com.splitwisepro.group.GroupViews.ReceivedInvite;
import com.splitwisepro.group.GroupViews.SentInvite;
import com.splitwisepro.notification.NotificationService;
import com.splitwisepro.notification.NotificationType;
import com.splitwisepro.user.User;
import com.splitwisepro.user.UserDirectory;
import com.splitwisepro.user.UserRepository;
import com.splitwisepro.user.UserSummary;

@Service
public class InviteService {

    private final GroupInviteRepository invites;
    private final GroupMemberRepository members;
    private final ExpenseGroupRepository groups;
    private final GroupAccess access;
    private final UserRepository users;
    private final UserDirectory directory;
    private final NotificationService notifications;

    public InviteService(GroupInviteRepository invites, GroupMemberRepository members, ExpenseGroupRepository groups,
            GroupAccess access, UserRepository users, UserDirectory directory, NotificationService notifications) {
        this.invites = invites;
        this.members = members;
        this.groups = groups;
        this.access = access;
        this.users = users;
        this.directory = directory;
        this.notifications = notifications;
    }

    @Transactional
    public SentInvite invite(UUID groupId, UUID userId, String rawEmail) {
        ExpenseGroup group = access.write(groupId, userId).group();
        String email = User.normalizeEmail(rawEmail);
        User invitee = users.findByEmail(email).orElse(null);
        if (invitee != null && members.findByGroupIdAndUserId(groupId, invitee.getId()).isPresent()) {
            throw ApiException.conflict("That person is already in this group.");
        }
        if (invites.existsByGroupIdAndEmailAndStatus(groupId, email, GroupInvite.Status.PENDING)) {
            throw ApiException.conflict("That person already has a pending invite.");
        }
        GroupInvite invite = invites.save(new GroupInvite(groupId, email, userId));
        if (invitee != null) {
            // No group link: they can't open the group until they accept.
            notifications.send(invitee.getId(), null, NotificationType.GROUP_INVITE,
                    "%s invited you to join %s.".formatted(directory.nameOf(userId), group.getName()));
        }
        return toSent(invite);
    }

    @Transactional(readOnly = true)
    public List<SentInvite> pendingForGroup(UUID groupId, UUID userId) {
        access.read(groupId, userId);
        return invites.findByGroupIdAndStatusOrderByCreatedAt(groupId, GroupInvite.Status.PENDING).stream()
                .map(InviteService::toSent).toList();
    }

    @Transactional
    public void cancel(UUID groupId, UUID userId, UUID inviteId) {
        GroupAccess.Access current = access.write(groupId, userId);
        GroupInvite invite = invites.findByIdAndGroupId(inviteId, groupId)
                .filter(i -> i.getStatus() == GroupInvite.Status.PENDING)
                .orElseThrow(InviteService::notFound);
        if (!current.member().isAdmin() && !invite.getInvitedBy().equals(userId)) {
            throw ApiException.forbidden("Only a group admin or the person who sent the invite can cancel it.");
        }
        invites.delete(invite);
    }

    /** What the invite email needs to say. */
    @Transactional(readOnly = true)
    public InviteMailer.Invitation invitation(UUID groupId, UUID userId, UUID inviteId) {
        ExpenseGroup group = access.read(groupId, userId).group();
        GroupInvite invite = invites.findByIdAndGroupId(inviteId, groupId)
                .filter(i -> i.getStatus() == GroupInvite.Status.PENDING)
                .orElseThrow(InviteService::notFound);
        return new InviteMailer.Invitation(invite.getEmail(), directory.nameOf(userId), group.getName());
    }

    @Transactional(readOnly = true)
    public List<ReceivedInvite> pendingForUser(UUID userId) {
        String email = users.findById(userId).orElseThrow().getEmail();
        List<GroupInvite> pending = invites.findByEmailAndStatusOrderByCreatedAt(email, GroupInvite.Status.PENDING);
        Map<UUID, ExpenseGroup> groupsById = groups
                .findAllById(pending.stream().map(GroupInvite::getGroupId).toList()).stream()
                .collect(Collectors.toMap(ExpenseGroup::getId, Function.identity()));
        Map<UUID, UserSummary> senders = directory.summaries(pending.stream().map(GroupInvite::getInvitedBy).toList());
        return pending.stream()
                .map(invite -> new ReceivedInvite(invite.getId(), invite.getGroupId(),
                        groupsById.get(invite.getGroupId()).getName(), senders.get(invite.getInvitedBy()).name(),
                        invite.getCreatedAt()))
                .toList();
    }

    @Transactional
    public void answer(UUID inviteId, UUID userId, boolean accept) {
        User user = users.findById(userId).orElseThrow();
        UUID groupId = invites.findById(inviteId)
                .filter(invite -> invite.getEmail().equals(user.getEmail()))
                .orElseThrow(InviteService::notFound).getGroupId();
        ExpenseGroup group = groups.findAndLockById(groupId).orElseThrow(InviteService::notFound);
        // Look again now that the group is locked: it may have been answered or cancelled in the meantime.
        GroupInvite invite = invites.findByIdAndStatus(inviteId, GroupInvite.Status.PENDING)
                .orElseThrow(InviteService::notFound);
        invite.answer(accept);
        if (accept) {
            // Everyone may have left since the invite was sent; whoever joins then takes over.
            GroupMember.Role role = members.findByGroupIdOrderByJoinedAt(groupId).isEmpty()
                    ? GroupMember.Role.ADMIN : GroupMember.Role.MEMBER;
            members.save(new GroupMember(groupId, userId, role));
            notifications.send(invite.getInvitedBy(), groupId, NotificationType.MEMBER_JOINED,
                    "%s joined %s.".formatted(user.getName(), group.getName()));
        }
    }

    private static SentInvite toSent(GroupInvite invite) {
        return new SentInvite(invite.getId(), invite.getEmail(), invite.getCreatedAt());
    }

    private static ApiException notFound() {
        return ApiException.notFound("This invite is no longer available.");
    }
}
