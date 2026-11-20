package com.smartpantry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class PantryAndShoppingTest extends ApiTestSupport {

    @Test
    void statusIsComputedFromTheExpiryDateOnEveryRead() throws Exception {
        Account a = register("Stat");
        String milk = createItem(a, "Milk", 1, "L", today().plusDays(10));
        doGet(a, "/api/pantry/" + milk).andExpect(jsonPath("$.status").value("FRESH"))
                .andExpect(jsonPath("$.daysUntilExpiry").value(10));

        Map<String, Object> body = item("Milk", 1, "L", "DAIRY", "FRIDGE", today().minusDays(1));
        doPut(a, "/api/pantry/" + milk, body).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EXPIRED")); // legacy kept "fresh"

        String today = createItem(a, "Cheese", 1, "UNITS", today());
        doGet(a, "/api/pantry/" + today).andExpect(jsonPath("$.status").value("EXPIRING"))
                .andExpect(jsonPath("$.daysUntilExpiry").value(0));

        doGet(a, "/api/pantry?status=EXPIRED").andExpect(jsonPath("$.length()").value(1));
        doGet(a, "/api/pantry/summary").andExpect(jsonPath("$.expired").value(1))
                .andExpect(jsonPath("$.expiring").value(1));
    }

    @Test
    void validationAndSafeSearch() throws Exception {
        Account a = register("Val");
        doPost(a, "/api/pantry", item("Old", 1, "UNITS", "OTHER", "PANTRY", today().minusDays(2)))
                .andExpect(status().isBadRequest());
        doPost(a, "/api/pantry", item("Zero", 0, "UNITS", "OTHER", "PANTRY", today()))
                .andExpect(status().isBadRequest());
        Map<String, Object> bad = item("Beans", 1, "UNITS", "OTHER", "PANTRY", today());
        bad.put("category", "NOT_A_CATEGORY");
        doPost(a, "/api/pantry", bad).andExpect(status().isBadRequest());

        createItem(a, "Milk (2%)", 1, "L", today().plusDays(3));
        // legacy API passed this straight into a Mongo $regex
        doGet(a, "/api/pantry", "search", "(a+)+$").andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        doGet(a, "/api/pantry", "search", "(2%)").andExpect(jsonPath("$.length()").value(1));
        doGet(a, "/api/pantry", "search", "MILK").andExpect(jsonPath("$.length()").value(1));
        doGet(a, "/api/pantry?category=BOGUS").andExpect(status().isBadRequest());
    }

    @Test
    void itemsAreIsolatedBetweenHouseholdsAndCannotBeMoved() throws Exception {
        Account alice = register("Alice");
        Account mallory = register("Mallory");
        String id = createItem(alice, "Bread", 1, "UNITS", today().plusDays(2));

        doGet(mallory, "/api/pantry/" + id).andExpect(status().isNotFound());
        doPut(mallory, "/api/pantry/" + id, item("Hijack", 1, "UNITS", "OTHER", "PANTRY", today()))
                .andExpect(status().isNotFound());
        doDelete(mallory, "/api/pantry/" + id).andExpect(status().isNotFound());
        doPost(mallory, "/api/pantry/bulk", Map.of("ids", List.of(id), "action", "DELETE"))
                .andExpect(status().isNotFound());

        // mass-assignment attempt: extra fields are ignored, the item stays in Alice's household
        String malloryHousehold = read(doGet(mallory, "/api/me"), "$.household.id");
        Map<String, Object> body = item("Bread", 1, "UNITS", "BAKERY", "COUNTER", today().plusDays(2));
        body.put("householdId", malloryHousehold);
        body.put("addedBy", mallory.id().toString());
        doPut(alice, "/api/pantry/" + id, body).andExpect(status().isOk())
                .andExpect(jsonPath("$.addedBy").value("Alice"));
        doGet(mallory, "/api/pantry").andExpect(jsonPath("$.length()").value(0));
        doGet(alice, "/api/pantry").andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void consumeDiscardAndDeleteHaveDistinctMeanings() throws Exception {
        Account a = register("Use");
        String rice = createItem(a, "Rice", 1000, "G", today().plusDays(100));
        doPost(a, "/api/pantry/" + rice + "/consume", Map.of("quantity", 250)).andExpect(status().isOk())
                .andExpect(jsonPath("$.removed").value(false))
                .andExpect(jsonPath("$.item.quantity").value(750.0));
        doPost(a, "/api/pantry/" + rice + "/consume", Map.of("quantity", 5000)).andExpect(status().isBadRequest());
        doPost(a, "/api/pantry/" + rice + "/consume", Map.of("quantity", 750))
                .andExpect(jsonPath("$.removed").value(true));
        doGet(a, "/api/pantry/" + rice).andExpect(status().isNotFound());

        String yog = createItem(a, "Yogurt", 4, "UNITS", today().plusDays(1));
        doPost(a, "/api/pantry/" + yog + "/discard", Map.of("reason", "SPOILED", "quantity", 1, "estimatedValue", 1.5))
                .andExpect(jsonPath("$.item.quantity").value(3.0));
        String mistake = createItem(a, "Typo item", 1, "UNITS", today().plusDays(1));
        doDelete(a, "/api/pantry/" + mistake).andExpect(status().isNoContent());

        // only the discard is waste; consumption and mistakes are not (legacy logged every delete)
        doGet(a, "/api/waste?days=7").andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Yogurt"))
                .andExpect(jsonPath("$[0].reason").value("SPOILED"));
    }

    @Test
    void bulkDiscardLogsWasteWithInferredReason() throws Exception {
        Account a = register("Bulk");
        String x = createItem(a, "Lettuce", 1, "UNITS", today().plusDays(1));
        String y = createItem(a, "Tomato", 2, "UNITS", today().plusDays(1));
        doPost(a, "/api/pantry/bulk", Map.of("ids", List.of(x, y), "action", "DISCARD"))
                .andExpect(jsonPath("$.affected").value(2));
        doGet(a, "/api/pantry").andExpect(jsonPath("$.length()").value(0));
        doGet(a, "/api/waste/analytics?days=7").andExpect(jsonPath("$.totalItems").value(2));
    }

    @Test
    void shoppingInfersCategoryAndCheckoutMovesItemsToThePantry() throws Exception {
        Account a = register("Shop");
        String eggs = read(doPost(a, "/api/shopping", Map.of("name", "Eggs", "quantity", 12))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.category").value("DAIRY")), "$.id");
        String soap = read(doPost(a, "/api/shopping", Map.of("name", "Dish soap", "priority", "HIGH")), "$.id");
        doGet(a, "/api/shopping").andExpect(jsonPath("$[0].name").value("Dish soap")); // high priority first

        doPost(a, "/api/shopping/" + eggs + "/purchased", null).andExpect(jsonPath("$.purchased").value(true));
        doPost(a, "/api/shopping/checkout", Map.of()).andExpect(status().isOk())
                .andExpect(jsonPath("$.moved").value(1))
                .andExpect(jsonPath("$.items[0].location").value("FRIDGE"))
                .andExpect(jsonPath("$.items[0].expiryDate").value(today().plusDays(28).toString()));
        doGet(a, "/api/shopping").andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(soap));
        doGet(a, "/api/pantry").andExpect(jsonPath("$[0].name").value("Eggs"))
                .andExpect(jsonPath("$[0].quantity").value(12.0));
    }

    @Test
    void suggestionsAndAddToShoppingAvoidDuplicates() throws Exception {
        Account a = register("Sugg");
        Map<String, Object> low = item("Coffee", 1, "PACK", "BEVERAGES", "CUPBOARD", today().plusDays(60));
        low.put("lowStockThreshold", 1);
        String coffee = read(doPost(a, "/api/pantry", low), "$.id");
        createItem(a, "Spinach", 1, "UNITS", today().plusDays(1));
        createItem(a, "Rice", 1, "KG", today().plusDays(300));

        String body = body(doGet(a, "/api/shopping/suggestions"));
        assertThat(body).contains("Coffee", "LOW_STOCK", "Spinach", "EXPIRING").doesNotContain("Rice");

        doPost(a, "/api/pantry/" + coffee + "/add-to-shopping", null).andExpect(jsonPath("$.added").value(true));
        doPost(a, "/api/pantry/" + coffee + "/add-to-shopping", null).andExpect(jsonPath("$.added").value(false));
        assertThat(body(doGet(a, "/api/shopping/suggestions"))).doesNotContain("Coffee");
    }

    @Test
    void classifierSuggestsSensibleDefaultsOffline() throws Exception {
        Account a = register("Ai");
        doPost(a, "/api/ai/classify", Map.of("name", "Organic baby spinach"))
                .andExpect(jsonPath("$.category").value("VEGETABLES"))
                .andExpect(jsonPath("$.location").value("FRIDGE"))
                .andExpect(jsonPath("$.source").value("KNOWLEDGE_BASE"));
        doGet(a, "/api/ai/status").andExpect(jsonPath("$.llmEnabled").value(false));
    }
}
