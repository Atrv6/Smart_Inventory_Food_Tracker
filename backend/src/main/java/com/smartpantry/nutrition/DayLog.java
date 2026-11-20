package com.smartpantry.nutrition;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

/** Per-user, per-day values that are not meal entries (water, notes). */
@Entity
@Table(name = "day_logs")
@IdClass(DayLog.Key.class)
public class DayLog {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Id
    @Column(name = "log_date")
    private LocalDate logDate;

    private int waterMl;

    @Column(length = 500)
    private String notes;

    protected DayLog() {
    }

    public DayLog(UUID userId, LocalDate logDate) {
        this.userId = userId;
        this.logDate = logDate;
    }

    public UUID getUserId() { return userId; }
    public LocalDate getLogDate() { return logDate; }
    public int getWaterMl() { return waterMl; }
    public void setWaterMl(int waterMl) { this.waterMl = waterMl; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public static class Key implements Serializable {
        private UUID userId;
        private LocalDate logDate;

        public Key() {
        }

        public Key(UUID userId, LocalDate logDate) {
            this.userId = userId;
            this.logDate = logDate;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && Objects.equals(userId, k.userId) && Objects.equals(logDate, k.logDate);
        }

        @Override
        public int hashCode() {
            return Objects.hash(userId, logDate);
        }
    }
}
