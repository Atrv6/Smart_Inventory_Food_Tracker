package com.smartpantry.nutrition;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.smartpantry.ai.AiService;
import com.smartpantry.common.QuantityUnit;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public final class NutritionDtos {

    private NutritionDtos() {
    }

    /**
     * Either {@code pantryItemId} (eats from the shared pantry, decrementing it) or {@code name}+{@code unit}
     * (free-form food, e.g. a restaurant meal). If {@code calories} is given the values are used as-is.
     */
    public record AddEntryRequest(
            LocalDate date,
            @NotNull MealType mealType,
            UUID pantryItemId,
            @Size(max = 100) String name,
            @NotNull @DecimalMin(value = "0.01", message = "must be greater than 0") @DecimalMax("99999")
            @Digits(integer = 8, fraction = 2) BigDecimal quantity,
            QuantityUnit unit,
            @PositiveOrZero @Max(20000) Double calories,
            @PositiveOrZero @Max(2000) Double protein,
            @PositiveOrZero @Max(2000) Double carbs,
            @PositiveOrZero @Max(2000) Double fat) {
    }

    public record MealItem(@NotNull UUID pantryItemId,
            @NotNull @DecimalMin(value = "0.01", message = "must be greater than 0")
            @Digits(integer = 8, fraction = 2) BigDecimal quantity) {
    }

    public record MealFromPantryRequest(LocalDate date, @NotNull MealType mealType,
            @NotEmpty @Size(max = 30) List<@Valid @NotNull MealItem> items) {
    }

    public record UpdateDayRequest(@NotNull LocalDate date, @Min(0) @Max(20000) Integer waterMl,
            @Size(max = 500) String notes) {
    }

    public record Totals(double calories, double protein, double carbs, double fat, double fiber, double sugar,
            double sodium) {
        static final Totals ZERO = new Totals(0, 0, 0, 0, 0, 0, 0);

        Totals plus(MealEntry e) {
            return new Totals(calories + e.getCalories(), protein + e.getProtein(), carbs + e.getCarbs(),
                    fat + e.getFat(), fiber + e.getFiber(), sugar + e.getSugar(), sodium + e.getSodium());
        }

        Totals rounded() {
            return new Totals(r(calories), r(protein), r(carbs), r(fat), r(fiber), r(sugar), r(sodium));
        }

        private static double r(double v) {
            return Math.round(v * 10) / 10.0;
        }
    }

    public record EntryView(UUID id, MealType mealType, String name, BigDecimal quantity, QuantityUnit unit,
            double calories, double protein, double carbs, double fat, double fiber, double sugar, double sodium,
            AiService.Source source, UUID pantryItemId, Instant createdAt) {
    }

    public record MealGroup(MealType mealType, double calories, List<EntryView> entries) {
    }

    public record DayView(LocalDate date, int calorieGoal, int waterGoalMl, int waterMl, String notes, Totals totals,
            List<MealGroup> meals) {
    }

    public record HistoryDay(LocalDate date, double calories, double protein, double carbs, double fat, int waterMl) {
    }

    public record History(int days, int calorieGoal, int daysLogged, double averageCalories, double averageProtein,
            double averageCarbs, double averageFat, List<HistoryDay> series) {
    }

    public record AddResult(List<EntryView> added, List<String> messages, DayView day) {
    }
}
