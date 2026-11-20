package com.smartpantry.waste;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.smartpantry.common.FoodCategory;
import com.smartpantry.common.QuantityUnit;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class WasteDtos {

    private WasteDtos() {
    }

    public record WasteRequest(
            @NotBlank @Size(max = 100) String name,
            FoodCategory category,
            @NotNull @DecimalMin(value = "0.01", message = "must be greater than 0") @DecimalMax("99999999")
            @Digits(integer = 8, fraction = 2) BigDecimal quantity,
            @NotNull QuantityUnit unit,
            @NotNull WasteReason reason,
            @DecimalMin("0") @DecimalMax("99999999") @Digits(integer = 8, fraction = 2) BigDecimal estimatedValue,
            LocalDate wastedOn) {
    }

    public record WasteView(UUID id, String name, FoodCategory category, BigDecimal quantity, QuantityUnit unit,
            WasteReason reason, BigDecimal estimatedValue, LocalDate wastedOn, String loggedBy, Instant createdAt) {
    }

    public record CategoryStat(FoodCategory category, long count, BigDecimal value) {
    }

    public record ReasonStat(WasteReason reason, long count) {
    }

    public record DailyStat(LocalDate date, long count, BigDecimal value) {
    }

    public record ItemStat(String name, long count) {
    }

    public record Analytics(int days, long totalItems, BigDecimal totalValue, long previousTotalItems,
            BigDecimal previousTotalValue, double massKg, double volumeL, double countUnits,
            List<CategoryStat> byCategory, List<ReasonStat> byReason, List<DailyStat> daily, List<ItemStat> topItems) {
    }
}
