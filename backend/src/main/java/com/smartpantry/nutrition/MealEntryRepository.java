package com.smartpantry.nutrition;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MealEntryRepository extends JpaRepository<MealEntry, UUID> {

    List<MealEntry> findByUserIdAndLogDateOrderByCreatedAtAsc(UUID userId, LocalDate logDate);

    List<MealEntry> findByUserIdAndLogDateBetween(UUID userId, LocalDate from, LocalDate to);

    Optional<MealEntry> findByIdAndUserId(UUID id, UUID userId);
}
