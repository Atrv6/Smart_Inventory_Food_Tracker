package com.smartpantry.recipe;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SavedRecipeRepository extends JpaRepository<SavedRecipe, UUID> {

    List<SavedRecipe> findByUserIdOrderByFavoriteDescCreatedAtDesc(UUID userId);

    Optional<SavedRecipe> findByIdAndUserId(UUID id, UUID userId);

    boolean existsByUserIdAndTitleIgnoreCase(UUID userId, String title);
}
