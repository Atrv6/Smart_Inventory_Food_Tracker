package com.smartpantry.household;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface HouseholdRepository extends JpaRepository<Household, UUID> {

    Optional<Household> findByInviteCode(String inviteCode);

    boolean existsByInviteCode(String inviteCode);

    /** Bulk delete so the DB's ON DELETE CASCADE / SET NULL rules do the clean-up. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from Household h where h.id = :id")
    void deleteHousehold(UUID id);
}
