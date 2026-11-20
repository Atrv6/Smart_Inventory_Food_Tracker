package com.smartpantry;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.smartpantry.ai.FoodKnowledge;
import com.smartpantry.common.FoodCategory;
import com.smartpantry.common.QuantityUnit;
import com.smartpantry.common.StorageLocation;
import com.smartpantry.pantry.ExpiryStatus;

/** Fast unit tests that need no Spring context. */
class UnitTests {

    private final FoodKnowledge kb = new FoodKnowledge();

    @Test
    void expiryStatusBoundaries() {
        LocalDate today = LocalDate.of(2026, 1, 10);
        assertThat(ExpiryStatus.of(today.minusDays(1), today, 3)).isEqualTo(ExpiryStatus.EXPIRED);
        assertThat(ExpiryStatus.of(today, today, 3)).isEqualTo(ExpiryStatus.EXPIRING);
        assertThat(ExpiryStatus.of(today.plusDays(3), today, 3)).isEqualTo(ExpiryStatus.EXPIRING);
        assertThat(ExpiryStatus.of(today.plusDays(4), today, 3)).isEqualTo(ExpiryStatus.FRESH);
    }

    @Test
    void knowledgeBasePrefersTheLongestMatch() {
        assertThat(kb.lookupOrGeneric("Peanut butter").category()).isEqualTo(FoodCategory.CONDIMENTS);
        assertThat(kb.lookupOrGeneric("Unsalted butter").category()).isEqualTo(FoodCategory.DAIRY);
        assertThat(kb.lookupOrGeneric("Vanilla ice cream").location()).isEqualTo(StorageLocation.FREEZER);
        assertThat(kb.lookupOrGeneric("Watermelon").category()).isEqualTo(FoodCategory.FRUITS);
        assertThat(kb.lookupOrGeneric("Free-range eggs").category()).isEqualTo(FoodCategory.DAIRY);
        assertThat(kb.lookupOrGeneric("Tomatoes").category()).isEqualTo(FoodCategory.VEGETABLES);
        assertThat(kb.lookupOrGeneric("Mystery item xyz").category()).isEqualTo(FoodCategory.OTHER);
    }

    @Test
    void nutritionScalesWithUnits() {
        assertThat(kb.estimate("Rice", 100, QuantityUnit.G).calories()).isEqualTo(360.0);
        assertThat(kb.estimate("Rice", 0.1, QuantityUnit.KG).calories()).isEqualTo(360.0);
        assertThat(kb.estimate("Banana", 1, QuantityUnit.UNITS).calories()).isEqualTo(106.8);
        assertThat(kb.estimate("Olive oil", 1, QuantityUnit.TBSP).calories()).isEqualTo(132.6);
        assertThat(kb.estimate("Anything", 0, QuantityUnit.G).calories()).isZero();
    }

    @Test
    void unitConversionToBase() {
        assertThat(QuantityUnit.LB.toBase(1)).isEqualTo(453.592);
        assertThat(QuantityUnit.L.kind()).isEqualTo(QuantityUnit.Kind.VOLUME);
        assertThat(QuantityUnit.CAN.kind()).isEqualTo(QuantityUnit.Kind.COUNT);
    }
}
