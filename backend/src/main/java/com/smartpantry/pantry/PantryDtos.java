package com.smartpantry.pantry;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.smartpantry.common.FoodCategory;
import com.smartpantry.common.QuantityUnit;
import com.smartpantry.common.StorageLocation;
import com.smartpantry.waste.WasteReason;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class PantryDtos {

    private PantryDtos() {
    }

    /** Explicit whitelist of writable fields (the legacy API spread req.body into the document). */
    public record PantryItemRequest(
            @NotBlank @Size(max = 100) String name,
            @NotNull @DecimalMin(value = "0.01", message = "must be greater than 0") @DecimalMax("99999999")
            @Digits(integer = 8, fraction = 2) BigDecimal quantity,
            @NotNull QuantityUnit unit,
            @NotNull FoodCategory category,
            @NotNull StorageLocation location,
            @NotNull LocalDate expiryDate,
            @DecimalMin("0") @DecimalMax("99999999") @Digits(integer = 8, fraction = 2) BigDecimal lowStockThreshold,
            @Size(max = 500) String notes) {
    }

    public record ConsumeRequest(
            @NotNull @DecimalMin(value = "0.01", message = "must be greater than 0")
            @Digits(integer = 8, fraction = 2) BigDecimal quantity) {
    }

    public record DiscardRequest(
            @NotNull WasteReason reason,
            /* null = discard everything */
            @DecimalMin(value = "0.01") @Digits(integer = 8, fraction = 2) BigDecimal quantity,
            @DecimalMin("0") @Digits(integer = 8, fraction = 2) BigDecimal estimatedValue) {
    }

    public enum BulkAction { CONSUME, DISCARD, DELETE }

    public record BulkRequest(@NotEmpty @Size(max = 200) List<@NotNull UUID> ids, @NotNull BulkAction action,
            WasteReason reason) {
    }

    public record BulkResult(int affected) {
    }

    public record PantryItemView(UUID id, String name, BigDecimal quantity, QuantityUnit unit, FoodCategory category,
            StorageLocation location, LocalDate expiryDate, long daysUntilExpiry, ExpiryStatus status,
            BigDecimal lowStockThreshold, boolean lowStock, String notes, String addedBy, String updatedBy,
            Instant createdAt, Instant updatedAt) {
    }

    /** {@code item} is null when the action used the item up and it was removed. */
    public record ItemChangeResult(PantryItemView item, boolean removed) {
    }

    public record PantrySummary(long total, long fresh, long expiring, long expired, long lowStock,
            Map<FoodCategory, Long> byCategory, Map<StorageLocation, Long> byLocation) {
    }

    public record Alerts(List<PantryItemView> expired, List<PantryItemView> expiring, List<PantryItemView> lowStock) {
    }
}
