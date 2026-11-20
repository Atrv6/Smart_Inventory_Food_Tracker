package com.smartpantry.recipe;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "saved_recipes")
public class SavedRecipe {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID userId;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(length = 1000)
    private String description;

    private Integer minutes;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(nullable = false, columnDefinition = "text[]")
    private String[] ingredients = new String[0];

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(nullable = false, columnDefinition = "text[]")
    private String[] instructions = new String[0];

    private boolean favorite;

    @CreationTimestamp
    private Instant createdAt;

    protected SavedRecipe() {
    }

    public SavedRecipe(UUID userId, String title, String description, Integer minutes, String[] ingredients,
            String[] instructions) {
        this.userId = userId;
        this.title = title;
        this.description = description;
        this.minutes = minutes;
        this.ingredients = ingredients;
        this.instructions = instructions;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public Integer getMinutes() { return minutes; }
    public String[] getIngredients() { return ingredients; }
    public String[] getInstructions() { return instructions; }
    public boolean isFavorite() { return favorite; }
    public void setFavorite(boolean favorite) { this.favorite = favorite; }
    public Instant getCreatedAt() { return createdAt; }
}
