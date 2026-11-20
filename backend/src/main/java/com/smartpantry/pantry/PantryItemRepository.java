package com.smartpantry.pantry;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PantryItemRepository extends JpaRepository<PantryItem, UUID> {

    @EntityGraph(attributePaths = { "addedBy", "updatedBy" })
    List<PantryItem> findByHouseholdIdOrderByExpiryDateAscNameAsc(UUID householdId);

    @EntityGraph(attributePaths = { "addedBy", "updatedBy" })
    Optional<PantryItem> findByIdAndHouseholdId(UUID id, UUID householdId);

    @EntityGraph(attributePaths = { "addedBy", "updatedBy" })
    List<PantryItem> findByIdInAndHouseholdId(Collection<UUID> ids, UUID householdId);

    long countByHouseholdId(UUID householdId);
}
