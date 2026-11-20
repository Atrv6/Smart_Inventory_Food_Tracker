package com.smartpantry.shopping;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShoppingItemRepository extends JpaRepository<ShoppingItem, UUID> {

    @EntityGraph(attributePaths = "addedBy")
    List<ShoppingItem> findByHouseholdId(UUID householdId);

    @EntityGraph(attributePaths = "addedBy")
    Optional<ShoppingItem> findByIdAndHouseholdId(UUID id, UUID householdId);

    List<ShoppingItem> findByHouseholdIdAndPurchasedTrue(UUID householdId);

    List<ShoppingItem> findByHouseholdIdAndPurchasedTrueAndIdIn(UUID householdId, Collection<UUID> ids);

    boolean existsByHouseholdIdAndPurchasedFalseAndNameIgnoreCase(UUID householdId, String name);

    long countByHouseholdIdAndPurchasedFalse(UUID householdId);
}
