package com.smartpantry.waste;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;

import com.smartpantry.common.FoodCategory;
import com.smartpantry.common.QuantityUnit;
import com.smartpantry.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "waste_logs")
public class WasteLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID householdId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private FoodCategory category;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal quantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private QuantityUnit unit;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private WasteReason reason;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal estimatedValue = BigDecimal.ZERO;

    @Column(nullable = false)
    private LocalDate wastedOn;

    @CreationTimestamp
    private Instant createdAt;

    protected WasteLog() {
    }

    public WasteLog(UUID householdId, User user, String name, FoodCategory category, BigDecimal quantity,
            QuantityUnit unit, WasteReason reason, BigDecimal estimatedValue, LocalDate wastedOn) {
        this.householdId = householdId;
        this.user = user;
        this.name = name;
        this.category = category;
        this.quantity = quantity;
        this.unit = unit;
        this.reason = reason;
        this.estimatedValue = estimatedValue == null ? BigDecimal.ZERO : estimatedValue;
        this.wastedOn = wastedOn;
    }

    public UUID getId() { return id; }
    public UUID getHouseholdId() { return householdId; }
    public User getUser() { return user; }
    public String getName() { return name; }
    public FoodCategory getCategory() { return category; }
    public BigDecimal getQuantity() { return quantity; }
    public QuantityUnit getUnit() { return unit; }
    public WasteReason getReason() { return reason; }
    public BigDecimal getEstimatedValue() { return estimatedValue; }
    public LocalDate getWastedOn() { return wastedOn; }
    public Instant getCreatedAt() { return createdAt; }
}
