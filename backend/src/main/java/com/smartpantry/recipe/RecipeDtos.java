package com.smartpantry.recipe;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.smartpantry.ai.AiService;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class RecipeDtos {

    private RecipeDtos() {
    }

    public record RecipeIdea(String title, String description, Integer minutes, List<String> ingredients,
            List<String> instructions, List<String> usesFromPantry) {
    }

    public record Suggestions(List<String> pantryIngredients, List<String> expiringSoon, List<RecipeIdea> recipes,
            AiService.Source source) {
    }

    public record SaveRecipeRequest(
            @NotBlank @Size(max = 150) String title,
            @Size(max = 1000) String description,
            @Min(1) @Max(1440) Integer minutes,
            @NotNull @Size(max = 40) List<@NotBlank @Size(max = 200) String> ingredients,
            @NotNull @Size(max = 40) List<@NotBlank @Size(max = 600) String> instructions) {
    }

    public record SavedRecipeView(UUID id, String title, String description, Integer minutes, List<String> ingredients,
            List<String> instructions, boolean favorite, Instant createdAt) {
    }
}
