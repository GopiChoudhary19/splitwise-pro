package com.splitwisepro.group;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface GroupInviteRepository extends JpaRepository<GroupInvite, UUID> {

    List<GroupInvite> findByGroupIdAndStatusOrderByCreatedAt(UUID groupId, GroupInvite.Status status);

    List<GroupInvite> findByEmailAndStatusOrderByCreatedAt(String email, GroupInvite.Status status);

    boolean existsByGroupIdAndEmailAndStatus(UUID groupId, String email, GroupInvite.Status status);

    Optional<GroupInvite> findByIdAndGroupId(UUID id, UUID groupId);

    /** The status is checked by the database, so this sees changes made after the invite was first loaded. */
    Optional<GroupInvite> findByIdAndStatus(UUID id, GroupInvite.Status status);
}
