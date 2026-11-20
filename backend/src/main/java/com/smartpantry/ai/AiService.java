package com.smartpantry.ai;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.smartpantry.ai.FoodKnowledge.Food;
import com.smartpantry.ai.FoodKnowledge.Nutrition;
import com.smartpantry.common.FoodCategory;
import com.smartpantry.common.QuantityUnit;
import com.smartpantry.common.StorageLocation;

import tools.jackson.databind.JsonNode;

/**
 * Food intelligence: classification, shelf-life and nutrition estimates. Uses the LLM when one is
 * configured and its answer passes sanity checks; otherwise the built-in {@link FoodKnowledge}.
 */
@Service
public class AiService {

    public enum Source { AI, KNOWLEDGE_BASE, MANUAL }

    public record Classification(FoodCategory category, StorageLocation location, int shelfLifeDays,
            LocalDate suggestedExpiry, String tip, Source source) {
    }

    public record NutritionEstimate(Nutrition nutrition, Source source) {
    }

    private final LlmClient llm;
    private final FoodKnowledge knowledge;

    public AiService(LlmClient llm, FoodKnowledge knowledge) {
        this.llm = llm;
        this.knowledge = knowledge;
    }

    public boolean llmEnabled() {
        return llm.enabled();
    }

    public String model() {
        return llm.enabled() ? llm.model() : null;
    }

    public Classification classify(String name, LocalDate today) {
        Food kb = knowledge.lookupOrGeneric(name);
        Optional<JsonNode> ai = llm.completeJson(
                "You are a food storage expert for a household pantry app.",
                """
                Classify this grocery item and estimate how long it keeps from purchase when stored properly.
                Return JSON: {"category": one of %s, "location": one of %s, "shelfLifeDays": integer, "tip": "one short storage tip"}
                Item: %s
                """.formatted(List.of(FoodCategory.values()), List.of(StorageLocation.values()), sanitize(name)),
                200, 0.2);
        if (ai.isPresent()) {
            JsonNode n = ai.get();
            FoodCategory category = parseEnum(FoodCategory.class, n.path("category").asString(""));
            StorageLocation location = parseEnum(StorageLocation.class, n.path("location").asString(""));
            int days = n.path("shelfLifeDays").asInt(-1);
            if (category != null && location != null && days > 0 && days <= 3650) {
                String tip = n.path("tip").asString("").trim();
                return new Classification(category, location, days, today.plusDays(days),
                        tip.isEmpty() ? kb.tip() : truncate(tip, 200), Source.AI);
            }
        }
        return new Classification(kb.category(), kb.location(), kb.shelfLifeDays(),
                today.plusDays(kb.shelfLifeDays()), kb.tip(), Source.KNOWLEDGE_BASE);
    }

    public NutritionEstimate estimateNutrition(String name, double quantity, QuantityUnit unit) {
        Nutrition kb = knowledge.estimate(name, quantity, unit);
        if (quantity <= 0) {
            return new NutritionEstimate(Nutrition.ZERO, Source.KNOWLEDGE_BASE);
        }
        Optional<JsonNode> ai = llm.completeJson(
                "You are a nutritionist. Estimate nutrition for the exact amount given, not per 100 g.",
                """
                Food: %s
                Amount: %s %s
                Return JSON: {"calories": kcal, "protein": g, "carbs": g, "fat": g, "fiber": g, "sugar": g, "sodium": mg}
                """.formatted(sanitize(name), trim(quantity), unit.name().toLowerCase(Locale.ROOT)),
                200, 0.1);
        if (ai.isPresent()) {
            JsonNode n = ai.get();
            Nutrition est = new Nutrition(num(n, "calories"), num(n, "protein"), num(n, "carbs"), num(n, "fat"),
                    num(n, "fiber"), num(n, "sugar"), num(n, "sodium"));
            if (plausible(est, name, quantity, unit)) {
                return new NutritionEstimate(est, Source.AI);
            }
        }
        return new NutritionEstimate(kb, Source.KNOWLEDGE_BASE);
    }

    /** Rejects physically impossible answers (e.g. more than ~9 kcal per gram, or macros > mass). */
    private boolean plausible(Nutrition n, String name, double quantity, QuantityUnit unit) {
        if (n.calories() < 0) {
            return false;
        }
        double grams = knowledge.grams(knowledge.lookupOrGeneric(name), quantity, unit);
        if (unit.kind() != QuantityUnit.Kind.COUNT) {
            return n.calories() <= grams * 9.2 + 5 && (n.protein() + n.carbs() + n.fat()) <= grams * 1.05 + 1;
        }
        return n.calories() <= quantity * 2500;
    }

    // ----------------------------------------------------------------------------------------

    static <E extends Enum<E>> E parseEnum(Class<E> type, String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String norm = raw.trim().toUpperCase(Locale.ROOT).replace(' ', '_');
        for (E e : type.getEnumConstants()) {
            if (e.name().equals(norm) || (e.name() + "S").equals(norm) || e.name().equals(norm + "S")) {
                return e;
            }
        }
        if (type == StorageLocation.class && norm.startsWith("REFRIG")) {
            return type.cast(StorageLocation.FRIDGE);
        }
        return null;
    }

    private static double num(JsonNode n, String field) {
        double v = n.path(field).asDouble(0);
        return Double.isFinite(v) && v >= 0 ? FoodKnowledge.round(v) : 0;
    }

    static String sanitize(String s) {
        // keep prompts small and strip characters that could break the prompt structure
        String clean = s == null ? "" : s.replaceAll("[\\r\\n\"`{}]", " ").trim();
        return truncate(clean, 100);
    }

    static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }

    static String trim(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
    }
}
