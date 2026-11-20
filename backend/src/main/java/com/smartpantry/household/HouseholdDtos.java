package com.smartpantry.household;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class HouseholdDtos {

    private HouseholdDtos() {
    }

    public record CreateHouseholdRequest(
            @NotBlank @Size(min = 2, max = 60) String name,
            @Size(max = 240) String description) {
    }

    public record UpdateHouseholdRequest(
            @Size(min = 2, max = 60) String name,
            @Size(max = 240) String description,
            Boolean membersCanDelete) {
    }

    public record JoinRequest(@NotBlank @Size(max = 20) String inviteCode) {
    }

    public record ChangeRoleRequest(@NotNull HouseholdRole role) {
    }

    public record TransferOwnershipRequest(@NotNull UUID userId) {
    }

    public record HouseholdSummary(UUID id, String name, String description, HouseholdRole role, long memberCount,
            boolean active) {
    }

    public record MemberView(UUID userId, String name, String email, HouseholdRole role, Instant joinedAt) {
    }

    /** {@code inviteCode} is only populated for owners/admins. */
    public record HouseholdDetail(UUID id, String name, String description, HouseholdRole role, String inviteCode,
            boolean membersCanDelete, boolean active, Instant createdAt, List<MemberView> members) {
    }
}
