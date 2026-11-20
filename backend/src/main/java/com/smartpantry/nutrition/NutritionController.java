package com.smartpantry.nutrition;

import java.time.LocalDate;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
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
import com.smartpantry.nutrition.NutritionDtos.AddEntryRequest;
import com.smartpantry.nutrition.NutritionDtos.AddResult;
import com.smartpantry.nutrition.NutritionDtos.DayView;
import com.smartpantry.nutrition.NutritionDtos.History;
import com.smartpantry.nutrition.NutritionDtos.MealFromPantryRequest;
import com.smartpantry.nutrition.NutritionDtos.UpdateDayRequest;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/nutrition")
public class NutritionController {

    private final NutritionService nutrition;
    private final CurrentUser currentUser;

    public NutritionController(NutritionService nutrition, CurrentUser currentUser) {
        this.nutrition = nutrition;
        this.currentUser = currentUser;
    }

    @GetMapping("/day")
    public DayView day(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return nutrition.day(currentUser.id(), date);
    }

    @PutMapping("/day")
    public DayView updateDay(@Valid @RequestBody UpdateDayRequest req) {
        return nutrition.updateDay(currentUser.id(), req);
    }

    @PostMapping("/entries")
    @ResponseStatus(HttpStatus.CREATED)
    public AddResult addEntry(@Valid @RequestBody AddEntryRequest req) {
        return nutrition.addEntry(currentUser.id(), req);
    }

    @PostMapping("/meals")
    @ResponseStatus(HttpStatus.CREATED)
    public AddResult addMeal(@Valid @RequestBody MealFromPantryRequest req) {
        return nutrition.addMealFromPantry(currentUser.id(), req);
    }

    @DeleteMapping("/entries/{id}")
    public DayView deleteEntry(@PathVariable UUID id, @RequestParam(defaultValue = "false") boolean restore) {
        return nutrition.deleteEntry(currentUser.id(), id, restore);
    }

    @GetMapping("/history")
    public History history(@RequestParam(defaultValue = "7") int days) {
        return nutrition.history(currentUser.id(), days);
    }
}
