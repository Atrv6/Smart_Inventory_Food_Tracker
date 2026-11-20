package com.smartpantry.household;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface HouseholdMemberRepository extends JpaRepository<HouseholdMember, HouseholdMember.Key> {

    Optional<HouseholdMember> findByHouseholdIdAndUserId(UUID householdId, UUID userId);

    @EntityGraph(attributePaths = "user")
    List<HouseholdMember> findByHouseholdIdOrderByJoinedAtAsc(UUID householdId);

    @EntityGraph(attributePaths = "household")
    List<HouseholdMember> findByUserIdOrderByJoinedAtAsc(UUID userId);

    long countByHouseholdId(UUID householdId);

    @Query("select m.userId from HouseholdMember m where m.householdId = :householdId")
    List<UUID> findUserIds(UUID householdId);
}
