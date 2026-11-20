package com.smartpantry.shopping;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.smartpantry.common.FoodCategory;
import com.smartpantry.common.QuantityUnit;
import com.smartpantry.pantry.PantryDtos.PantryItemView;
import com.smartpantry.shopping.ShoppingItem.Priority;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class ShoppingDtos {

    private ShoppingDtos() {
    }

    /** Category is optional: when omitted it is inferred from the name. */
    public record ShoppingItemRequest(
            @NotBlank @Size(max = 100) String name,
            @DecimalMin(value = "0.01", message = "must be greater than 0") @DecimalMax("99999999")
            @Digits(integer = 8, fraction = 2) BigDecimal quantity,
            QuantityUnit unit,
            FoodCategory category,
            Priority priority,
            @Size(max = 200) String notes) {
    }

    public record ShoppingItemView(UUID id, String name, BigDecimal quantity, QuantityUnit unit, FoodCategory category,
            Priority priority, boolean purchased, Instant purchasedAt, String notes, String addedBy,
            Instant createdAt) {
    }

    /** {@code ids} limits checkout to specific purchased items; null/empty = all purchased items. */
    public record CheckoutRequest(List<UUID> ids) {
    }

    public record CheckoutResult(int moved, List<PantryItemView> items) {
    }

    public enum SuggestionReason { EXPIRED, EXPIRING, LOW_STOCK }

    public record Suggestion(UUID pantryItemId, String name, FoodCategory category, SuggestionReason reason) {
    }
}
