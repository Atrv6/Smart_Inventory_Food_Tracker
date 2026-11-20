package com.smartpantry.waste;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WasteLogRepository extends JpaRepository<WasteLog, UUID> {

    @EntityGraph(attributePaths = "user")
    List<WasteLog> findByHouseholdIdAndWastedOnGreaterThanEqualOrderByWastedOnDescCreatedAtDesc(UUID householdId,
            LocalDate from);

    Optional<WasteLog> findByIdAndHouseholdId(UUID id, UUID householdId);
}
