package com.splitwisepro.group;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.splitwisepro.common.CurrentUserId;
import com.splitwisepro.group.GroupViews.EmailResult;
import com.splitwisepro.group.GroupViews.GroupDetail;
import com.splitwisepro.group.GroupViews.GroupListItem;
import com.splitwisepro.group.GroupViews.InviteResult;
import com.splitwisepro.group.GroupViews.ReceivedInvite;
import com.splitwisepro.group.GroupViews.SentInvite;

@RestController
public class GroupController {

    public record CreateGroupRequest(
            @NotBlank(message = "Enter a group name") @Size(max = 80, message = "Use at most 80 characters") String name,
            @Size(max = 255, message = "Use at most 255 characters") String description,
            @NotNull(message = "Choose a currency") SupportedCurrency currency) {
    }

    public record UpdateGroupRequest(
            @NotBlank(message = "Enter a group name") @Size(max = 80, message = "Use at most 80 characters") String name,
            @Size(max = 255, message = "Use at most 255 characters") String description) {
    }

    public record InviteRequest(
            @NotBlank(message = "Enter an email") @Email(message = "Enter a valid email")
            @Size(max = 254, message = "Use at most 254 characters") String email) {
    }

    private final GroupService groups;
    private final InviteService invites;
    private final InviteMailer mailer;

    public GroupController(GroupService groups, InviteService invites, InviteMailer mailer) {
        this.groups = groups;
        this.invites = invites;
        this.mailer = mailer;
    }

    @GetMapping("/api/groups")
    List<GroupListItem> list(@CurrentUserId UUID userId) {
        return groups.list(userId);
    }

    @PostMapping("/api/groups")
    @ResponseStatus(HttpStatus.CREATED)
    GroupDetail create(@CurrentUserId UUID userId, @Valid @RequestBody CreateGroupRequest request) {
        UUID id = groups.create(userId, request.name(), request.description(), request.currency());
        return groups.detail(id, userId);
    }

    @GetMapping("/api/groups/{groupId}")
    GroupDetail detail(@CurrentUserId UUID userId, @PathVariable UUID groupId) {
        return groups.detail(groupId, userId);
    }

    @PutMapping("/api/groups/{groupId}")
    GroupDetail update(@CurrentUserId UUID userId, @PathVariable UUID groupId,
            @Valid @RequestBody UpdateGroupRequest request) {
        groups.update(groupId, userId, request.name(), request.description());
        return groups.detail(groupId, userId);
    }

    @DeleteMapping("/api/groups/{groupId}/members/{memberId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeMember(@CurrentUserId UUID userId, @PathVariable UUID groupId, @PathVariable UUID memberId) {
        groups.removeMember(groupId, userId, memberId);
    }

    @GetMapping("/api/groups/{groupId}/invites")
    List<SentInvite> groupInvites(@CurrentUserId UUID userId, @PathVariable UUID groupId) {
        return invites.pendingForGroup(groupId, userId);
    }

    @PostMapping("/api/groups/{groupId}/invites")
    @ResponseStatus(HttpStatus.CREATED)
    InviteResult invite(@CurrentUserId UUID userId, @PathVariable UUID groupId,
            @Valid @RequestBody InviteRequest request) {
        SentInvite invite = invites.invite(groupId, userId, request.email());
        return new InviteResult(invite, email(userId, groupId, invite.id()));
    }

    @PostMapping("/api/groups/{groupId}/invites/{inviteId}/resend")
    EmailResult resendInvite(@CurrentUserId UUID userId, @PathVariable UUID groupId, @PathVariable UUID inviteId) {
        return new EmailResult(email(userId, groupId, inviteId));
    }

    /** Runs after the invite is saved, so a slow or broken mail server can't hold up or undo it. */
    private boolean email(UUID userId, UUID groupId, UUID inviteId) {
        return mailer.send(userId, invites.invitation(groupId, userId, inviteId));
    }

    @DeleteMapping("/api/groups/{groupId}/invites/{inviteId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancelInvite(@CurrentUserId UUID userId, @PathVariable UUID groupId, @PathVariable UUID inviteId) {
        invites.cancel(groupId, userId, inviteId);
    }

    @GetMapping("/api/invites")
    List<ReceivedInvite> myInvites(@CurrentUserId UUID userId) {
        return invites.pendingForUser(userId);
    }

    @PostMapping("/api/invites/{inviteId}/accept")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void accept(@CurrentUserId UUID userId, @PathVariable UUID inviteId) {
        invites.answer(inviteId, userId, true);
    }

    @PostMapping("/api/invites/{inviteId}/decline")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void decline(@CurrentUserId UUID userId, @PathVariable UUID inviteId) {
        invites.answer(inviteId, userId, false);
    }
}
