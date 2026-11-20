package com.smartpantry.household;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.smartpantry.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "household_members")
@IdClass(HouseholdMember.Key.class)
public class HouseholdMember {

    @Id
    @Column(name = "household_id")
    private UUID householdId;

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private HouseholdRole role;

    @Column(nullable = false)
    private Instant joinedAt = Instant.now();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "household_id", insertable = false, updatable = false)
    private Household household;

    protected HouseholdMember() {
    }

    public HouseholdMember(UUID householdId, UUID userId, HouseholdRole role) {
        this.householdId = householdId;
        this.userId = userId;
        this.role = role;
    }

    public UUID getHouseholdId() { return householdId; }
    public UUID getUserId() { return userId; }
    public HouseholdRole getRole() { return role; }
    public void setRole(HouseholdRole role) { this.role = role; }
    public Instant getJoinedAt() { return joinedAt; }
    public User getUser() { return user; }
    public Household getHousehold() { return household; }

    public static class Key implements Serializable {
        private UUID householdId;
        private UUID userId;

        public Key() {
        }

        public Key(UUID householdId, UUID userId) {
            this.householdId = householdId;
            this.userId = userId;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && Objects.equals(householdId, k.householdId) && Objects.equals(userId, k.userId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(householdId, userId);
        }
    }
}
