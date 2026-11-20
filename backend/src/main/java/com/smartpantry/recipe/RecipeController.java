package com.smartpantry.recipe;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.smartpantry.common.CurrentUser;
import com.smartpantry.recipe.RecipeDtos.SaveRecipeRequest;
import com.smartpantry.recipe.RecipeDtos.SavedRecipeView;
import com.smartpantry.recipe.RecipeDtos.Suggestions;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/recipes")
public class RecipeController {

    private final RecipeService recipes;
    private final CurrentUser currentUser;

    public RecipeController(RecipeService recipes, CurrentUser currentUser) {
        this.recipes = recipes;
        this.currentUser = currentUser;
    }

    @GetMapping("/suggestions")
    public Suggestions suggestions(@RequestParam(defaultValue = "false") boolean refresh) {
        return recipes.suggest(currentUser.id(), refresh);
    }

    @GetMapping("/saved")
    public List<SavedRecipeView> saved() {
        return recipes.listSaved(currentUser.id());
    }

    @PostMapping("/saved")
    @ResponseStatus(HttpStatus.CREATED)
    public SavedRecipeView save(@Valid @RequestBody SaveRecipeRequest req) {
        return recipes.save(currentUser.id(), req);
    }

    @PutMapping("/saved/{id}/favorite")
    public SavedRecipeView favorite(@PathVariable UUID id) {
        return recipes.setFavorite(currentUser.id(), id, true);
    }

    @DeleteMapping("/saved/{id}/favorite")
    public SavedRecipeView unfavorite(@PathVariable UUID id) {
        return recipes.setFavorite(currentUser.id(), id, false);
    }

    @DeleteMapping("/saved/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        recipes.delete(currentUser.id(), id);
    }
}
