package com.splitwisepro.group;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** An invitation is addressed to an email, so people can be invited before they have an account. */
@Entity
@Table(name = "group_invites")
public class GroupInvite {

    public enum Status {
        PENDING, ACCEPTED, DECLINED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    private UUID groupId;
    private String email;
    private UUID invitedBy;
    @Enumerated(EnumType.STRING)
    private Status status;
    private Instant createdAt;

    protected GroupInvite() {
    }

    public GroupInvite(UUID groupId, String email, UUID invitedBy) {
        this.groupId = groupId;
        this.email = email;
        this.invitedBy = invitedBy;
        this.status = Status.PENDING;
        this.createdAt = Instant.now();
    }

    public void answer(boolean accepted) {
        this.status = accepted ? Status.ACCEPTED : Status.DECLINED;
    }

    public UUID getId() {
        return id;
    }

    public UUID getGroupId() {
        return groupId;
    }

    public String getEmail() {
        return email;
    }

    public UUID getInvitedBy() {
        return invitedBy;
    }

    public Status getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
