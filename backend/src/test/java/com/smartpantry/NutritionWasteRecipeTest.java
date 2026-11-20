package com.smartpantry;

import static org.hamcrest.Matchers.greaterThan;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class NutritionWasteRecipeTest extends ApiTestSupport {

    @Test
    void eatingFromThePantryDecrementsInventoryAndFeedsStats() throws Exception {
        Account a = register("Eat");
        String banana = createItem(a, "Banana", 6, "UNITS", today().plusDays(4));
        doPost(a, "/api/nutrition/entries", Map.of("mealType", "BREAKFAST", "pantryItemId", banana, "quantity", 2))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.added[0].calories").value(213.6)) // 2 x 120 g x 89 kcal/100 g
                .andExpect(jsonPath("$.added[0].source").value("KNOWLEDGE_BASE"))
                .andExpect(jsonPath("$.day.totals.calories").value(213.6));
        doGet(a, "/api/pantry/" + banana).andExpect(jsonPath("$.quantity").value(4.0));

        // free-form food that is not in the pantry, with manual calories
        doPost(a, "/api/nutrition/entries", Map.of("mealType", "LUNCH", "name", "Burrito", "quantity", 1,
                "unit", "UNITS", "calories", 650)).andExpect(jsonPath("$.added[0].source").value("MANUAL"));

        doGet(a, "/api/nutrition/day?date=" + today()).andExpect(jsonPath("$.totals.calories").value(863.6))
                .andExpect(jsonPath("$.meals.length()").value(4));
        // legacy /stats always returned zeros because of an ObjectId cast bug
        doGet(a, "/api/nutrition/history?days=7").andExpect(jsonPath("$.daysLogged").value(1))
                .andExpect(jsonPath("$.averageCalories").value(863.6))
                .andExpect(jsonPath("$.series.length()").value(7));
    }

    @Test
    void mealsAreAllOrNothingAndCanBeUndone() throws Exception {
        Account a = register("Meal");
        String oats = createItem(a, "Oats", 500, "G", today().plusDays(100));
        String milk = createItem(a, "Milk", 1, "L", today().plusDays(5));

        doPost(a, "/api/nutrition/meals", Map.of("mealType", "BREAKFAST", "items", List.of(
                Map.of("pantryItemId", oats, "quantity", 60), Map.of("pantryItemId", milk, "quantity", 5))))
                .andExpect(status().isBadRequest());
        doGet(a, "/api/pantry/" + oats).andExpect(jsonPath("$.quantity").value(500.0)); // untouched

        String body = body(doPost(a, "/api/nutrition/meals", Map.of("mealType", "BREAKFAST", "items", List.of(
                Map.of("pantryItemId", oats, "quantity", 60), Map.of("pantryItemId", milk, "quantity", 0.25))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.added.length()").value(2)));
        String entryId = com.jayway.jsonpath.JsonPath.read(body, "$.added[0].id");
        doGet(a, "/api/pantry/" + oats).andExpect(jsonPath("$.quantity").value(440.0));

        doDelete(a, "/api/nutrition/entries/" + entryId + "?restore=true").andExpect(status().isOk());
        doGet(a, "/api/pantry/" + oats).andExpect(jsonPath("$.quantity").value(500.0));
    }

    @Test
    void waterNotesAndDateRules() throws Exception {
        Account a = register("Water");
        doPut(a, "/api/nutrition/day", Map.of("date", today().toString(), "waterMl", 750, "notes", "felt good"))
                .andExpect(jsonPath("$.waterMl").value(750)).andExpect(jsonPath("$.notes").value("felt good"));
        doGet(a, "/api/nutrition/day").andExpect(jsonPath("$.waterMl").value(750));
        doPost(a, "/api/nutrition/entries", Map.of("mealType", "LUNCH", "name", "Soup", "quantity", 1,
                "unit", "CUPS", "date", today().plusDays(5).toString())).andExpect(status().isBadRequest());
        doPost(a, "/api/nutrition/entries", Map.of("mealType", "LUNCH", "quantity", 1))
                .andExpect(status().isBadRequest());
    }

    @Test
    void wasteAnalyticsAggregateAcrossUnitsReasonsAndDays() throws Exception {
        Account a = register("Waste");
        doPost(a, "/api/waste", Map.of("name", "Milk", "quantity", 1.5, "unit", "L", "reason", "EXPIRED",
                "estimatedValue", 2)).andExpect(status().isCreated()).andExpect(jsonPath("$.category").value("DAIRY"));
        doPost(a, "/api/waste", Map.of("name", "Chicken", "quantity", 500, "unit", "G", "reason", "SPOILED",
                "estimatedValue", 5, "wastedOn", today().minusDays(3).toString()));
        doPost(a, "/api/waste", Map.of("name", "milk", "quantity", 2, "unit", "UNITS", "reason", "EXPIRED",
                "wastedOn", today().minusDays(40).toString()));
        doPost(a, "/api/waste", Map.of("name", "Future", "quantity", 1, "unit", "UNITS", "reason", "OTHER",
                "wastedOn", today().plusDays(2).toString())).andExpect(status().isBadRequest());

        doGet(a, "/api/waste/analytics?days=30")
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.totalValue").value(7.0))
                .andExpect(jsonPath("$.previousTotalItems").value(1))
                .andExpect(jsonPath("$.massKg").value(0.5))
                .andExpect(jsonPath("$.volumeL").value(1.5))
                .andExpect(jsonPath("$.daily.length()").value(30))
                .andExpect(jsonPath("$.byReason[0].reason").value("EXPIRED"))
                .andExpect(jsonPath("$.topItems.length()").value(2));
    }

    @Test
    void recipeSuggestionsUseExpiringItemsAndCanBeSaved() throws Exception {
        Account a = register("Cook");
        doGet(a, "/api/recipes/suggestions").andExpect(jsonPath("$.recipes.length()").value(0));
        createItem(a, "Spinach", 200, "G", today().plusDays(1));
        createItem(a, "Chicken breast", 400, "G", today().plusDays(2));
        createItem(a, "Rice", 1, "KG", today().plusDays(200));

        String body = body(doGet(a, "/api/recipes/suggestions?refresh=true")
                .andExpect(jsonPath("$.recipes.length()").value(3))
                .andExpect(jsonPath("$.expiringSoon[0]").value("Spinach"))
                .andExpect(jsonPath("$.recipes[0].instructions.length()", greaterThan(2))));
        String title = com.jayway.jsonpath.JsonPath.read(body, "$.recipes[0].title");

        Map<String, Object> recipe = Map.of("title", title, "minutes", 20, "ingredients", List.of("spinach", "rice"),
                "instructions", List.of("Cook rice.", "Wilt spinach."));
        String id = read(doPost(a, "/api/recipes/saved", recipe).andExpect(status().isCreated()), "$.id");
        doPost(a, "/api/recipes/saved", recipe).andExpect(status().isConflict());
        doPut(a, "/api/recipes/saved/" + id + "/favorite", null).andExpect(jsonPath("$.favorite").value(true));
        doGet(a, "/api/recipes/saved").andExpect(jsonPath("$[0].ingredients[1]").value("rice"));

        Account other = register("Other");
        doDelete(other, "/api/recipes/saved/" + id).andExpect(status().isNotFound());
        doDelete(a, "/api/recipes/saved/" + id).andExpect(status().isNoContent());
    }

    @Test
    void dashboardSummarisesEverything() throws Exception {
        Account a = register("Dash");
        createItem(a, "Milk", 1, "L", today().plusDays(1));
        createItem(a, "Rice", 1, "KG", today().plusDays(100));
        doPost(a, "/api/shopping", Map.of("name", "Eggs"));
        doGet(a, "/api/dashboard").andExpect(status().isOk())
                .andExpect(jsonPath("$.pantry.total").value(2))
                .andExpect(jsonPath("$.needsAttention.length()").value(1))
                .andExpect(jsonPath("$.shoppingPending").value(1)) // legacy dashboard always showed 0
                .andExpect(jsonPath("$.memberCount").value(1));
    }
}
