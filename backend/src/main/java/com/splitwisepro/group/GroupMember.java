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

@Entity
@Table(name = "group_members")
public class GroupMember {

    public enum Role {
        ADMIN, MEMBER
    }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    private UUID groupId;
    private UUID userId;
    @Enumerated(EnumType.STRING)
    private Role role;
    private Instant joinedAt;

    protected GroupMember() {
    }

    public GroupMember(UUID groupId, UUID userId, Role role) {
        this.groupId = groupId;
        this.userId = userId;
        this.role = role;
        this.joinedAt = Instant.now();
    }

    public void promoteToAdmin() {
        this.role = Role.ADMIN;
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    public UUID getGroupId() {
        return groupId;
    }

    public UUID getUserId() {
        return userId;
    }

    public Role getRole() {
        return role;
    }
}
