package com.splitwisepro.group;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface GroupMemberRepository extends JpaRepository<GroupMember, UUID> {

    Optional<GroupMember> findByGroupIdAndUserId(UUID groupId, UUID userId);

    List<GroupMember> findByGroupIdOrderByJoinedAt(UUID groupId);

    List<GroupMember> findByUserId(UUID userId);

    List<GroupMember> findByGroupIdIn(List<UUID> groupIds);
}
