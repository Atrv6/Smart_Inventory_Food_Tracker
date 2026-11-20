package com.smartpantry.auth;

import java.util.UUID;

import com.smartpantry.household.HouseholdRole;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank @Size(max = 60) String name,
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(min = 8, max = 72, message = "must be between 8 and 72 characters") String password) {
    }

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {
    }

    public record UpdateProfileRequest(
            @Size(min = 1, max = 60) String name,
            @Min(500) @Max(10000) Integer dailyCalorieGoal,
            @Min(0) @Max(10000) Integer dailyWaterGoalMl,
            @Min(1) @Max(30) Integer expiryWarningDays) {
    }

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 72, message = "must be between 8 and 72 characters") String newPassword) {
    }

    public record ActiveHousehold(UUID id, String name, HouseholdRole role) {
    }

    public record Profile(UUID id, String name, String email, int dailyCalorieGoal, int dailyWaterGoalMl,
            int expiryWarningDays, ActiveHousehold household) {
    }

    public record AuthResponse(String token, Profile user) {
    }
}
