package com.splitwisepro.settlement;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SettlementRepository extends JpaRepository<Settlement, UUID> {

    List<Settlement> findByGroupIdOrderByCreatedAtDesc(UUID groupId);

    Optional<Settlement> findByIdAndGroupId(UUID id, UUID groupId);
}
