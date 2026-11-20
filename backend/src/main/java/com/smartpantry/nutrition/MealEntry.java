package com.smartpantry.nutrition;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;

import com.smartpantry.ai.AiService;
import com.smartpantry.ai.FoodKnowledge.Nutrition;
import com.smartpantry.common.QuantityUnit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "meal_entries")
public class MealEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID userId;

    @Column(nullable = false)
    private LocalDate logDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private MealType mealType;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal quantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private QuantityUnit unit;

    private double calories;
    private double protein;
    private double carbs;
    private double fat;
    private double fiber;
    private double sugar;
    private double sodium;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AiService.Source estimateSource;

    /** Weak link: set to null by the DB when the pantry item is deleted. */
    private UUID pantryItemId;

    @CreationTimestamp
    private Instant createdAt;

    protected MealEntry() {
    }

    public MealEntry(UUID userId, LocalDate logDate, MealType mealType, String name, BigDecimal quantity,
            QuantityUnit unit, Nutrition n, AiService.Source source, UUID pantryItemId) {
        this.userId = userId;
        this.logDate = logDate;
        this.mealType = mealType;
        this.name = name;
        this.quantity = quantity;
        this.unit = unit;
        this.calories = n.calories();
        this.protein = n.protein();
        this.carbs = n.carbs();
        this.fat = n.fat();
        this.fiber = n.fiber();
        this.sugar = n.sugar();
        this.sodium = n.sodium();
        this.estimateSource = source;
        this.pantryItemId = pantryItemId;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public LocalDate getLogDate() { return logDate; }
    public MealType getMealType() { return mealType; }
    public String getName() { return name; }
    public BigDecimal getQuantity() { return quantity; }
    public QuantityUnit getUnit() { return unit; }
    public double getCalories() { return calories; }
    public double getProtein() { return protein; }
    public double getCarbs() { return carbs; }
    public double getFat() { return fat; }
    public double getFiber() { return fiber; }
    public double getSugar() { return sugar; }
    public double getSodium() { return sodium; }
    public AiService.Source getEstimateSource() { return estimateSource; }
    public UUID getPantryItemId() { return pantryItemId; }
    public Instant getCreatedAt() { return createdAt; }
}
