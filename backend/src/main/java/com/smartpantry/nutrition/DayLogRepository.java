package com.smartpantry.nutrition;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface DayLogRepository extends JpaRepository<DayLog, DayLog.Key> {

    List<DayLog> findByUserIdAndLogDateBetween(UUID userId, LocalDate from, LocalDate to);
}
