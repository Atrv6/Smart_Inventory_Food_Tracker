package com.smartpantry.recipe;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartpantry.ai.AiService;
import com.smartpantry.ai.LlmClient;
import com.smartpantry.common.ApiException;
import com.smartpantry.common.FoodCategory;
import com.smartpantry.pantry.ExpiryStatus;
import com.smartpantry.pantry.PantryDtos.PantryItemView;
import com.smartpantry.pantry.PantryService;
import com.smartpantry.recipe.RecipeDtos.RecipeIdea;
import com.smartpantry.recipe.RecipeDtos.SaveRecipeRequest;
import com.smartpantry.recipe.RecipeDtos.SavedRecipeView;
import com.smartpantry.recipe.RecipeDtos.Suggestions;

import tools.jackson.databind.JsonNode;

@Service
@Transactional
public class RecipeService {

    private static final Duration CACHE_TTL = Duration.ofHours(1);
    private static final int MAX_INGREDIENTS = 15;

    private record Cached(Suggestions value, Instant at) {
    }

    private final Map<String, Cached> cache = new ConcurrentHashMap<>();
    private final PantryService pantry;
    private final LlmClient llm;
    private final SavedRecipeRepository saved;

    public RecipeService(PantryService pantry, LlmClient llm, SavedRecipeRepository saved) {
        this.pantry = pantry;
        this.llm = llm;
        this.saved = saved;
    }

    /** Three recipe ideas built around what is in the pantry, using soon-to-expire items first. */
    public Suggestions suggest(UUID userId, boolean refresh) {
        List<PantryItemView> usable = pantry.list(userId, new PantryService.Filter(null, null, null, null,
                PantryService.Sort.EXPIRY)).stream()
                .filter(v -> v.status() != ExpiryStatus.EXPIRED)
                .limit(MAX_INGREDIENTS)
                .toList();
        List<String> names = usable.stream().map(PantryItemView::name).distinct().toList();
        List<String> expiring = usable.stream().filter(v -> v.status() == ExpiryStatus.EXPIRING)
                .map(PantryItemView::name).distinct().toList();
        if (names.isEmpty()) {
            return new Suggestions(names, expiring, List.of(), AiService.Source.KNOWLEDGE_BASE);
        }

        String key = String.join("|", names.stream().map(n -> n.toLowerCase(Locale.ROOT)).sorted().toList());
        Cached hit = cache.get(key);
        if (!refresh && hit != null && hit.at().plus(CACHE_TTL).isAfter(Instant.now())) {
            return hit.value();
        }
        Suggestions result = fromLlm(names, expiring)
                .map(r -> new Suggestions(names, expiring, r, AiService.Source.AI))
                .orElseGet(() -> new Suggestions(names, expiring, fallback(usable, expiring),
                        AiService.Source.KNOWLEDGE_BASE));
        if (cache.size() > 500) {
            cache.clear();
        }
        cache.put(key, new Cached(result, Instant.now()));
        return result;
    }

    public List<SavedRecipeView> listSaved(UUID userId) {
        return saved.findByUserIdOrderByFavoriteDescCreatedAtDesc(userId).stream().map(RecipeService::view).toList();
    }

    public SavedRecipeView save(UUID userId, SaveRecipeRequest req) {
        if (saved.existsByUserIdAndTitleIgnoreCase(userId, req.title().trim())) {
            throw ApiException.conflict("You already saved a recipe called \"" + req.title().trim() + "\"");
        }
        SavedRecipe r = new SavedRecipe(userId, req.title().trim(), req.description(), req.minutes(),
                req.ingredients().stream().map(String::trim).toArray(String[]::new),
                req.instructions().stream().map(String::trim).toArray(String[]::new));
        return view(saved.save(r));
    }

    public SavedRecipeView setFavorite(UUID userId, UUID id, boolean favorite) {
        SavedRecipe r = saved.findByIdAndUserId(id, userId).orElseThrow(() -> ApiException.notFound("Recipe"));
        r.setFavorite(favorite);
        return view(r);
    }

    public void delete(UUID userId, UUID id) {
        saved.delete(saved.findByIdAndUserId(id, userId).orElseThrow(() -> ApiException.notFound("Recipe")));
    }

    // ---------------------------------------------------------------- LLM

    private Optional<List<RecipeIdea>> fromLlm(List<String> names, List<String> expiring) {
        String prompt = """
                Pantry ingredients: %s
                Use these first because they expire soon: %s
                Suggest 3 different, realistic home recipes that mainly use the pantry ingredients
                (common staples like salt, oil and spices may be assumed).
                Return JSON: {"recipes":[{"title":"","description":"one sentence","minutes":30,
                "ingredients":["quantity + ingredient"],"instructions":["step"],"usesFromPantry":["pantry ingredient names used"]}]}
                """.formatted(sanitizeList(names), expiring.isEmpty() ? "none" : sanitizeList(expiring));
        return llm.completeJson("You are a practical home cook who hates food waste.", prompt, 1800, 0.6)
                .map(root -> {
                    List<RecipeIdea> out = new ArrayList<>();
                    for (JsonNode r : root.path("recipes")) {
                        String title = r.path("title").asString("").trim();
                        List<String> ingredients = strings(r.path("ingredients"), 25, 200);
                        List<String> steps = strings(r.path("instructions"), 20, 600);
                        if (title.isEmpty() || ingredients.isEmpty() || steps.size() < 2) {
                            continue;
                        }
                        int minutes = r.path("minutes").asInt(0);
                        out.add(new RecipeIdea(trunc(title, 150), trunc(r.path("description").asString(""), 1000),
                                minutes > 0 && minutes <= 1440 ? minutes : null, ingredients, steps,
                                strings(r.path("usesFromPantry"), 20, 100)));
                    }
                    return out.size() >= 2 ? out.subList(0, Math.min(3, out.size())) : null;
                });
    }

    // ---------------------------------------------------------------- offline fallback

    private List<RecipeIdea> fallback(List<PantryItemView> usable, List<String> expiring) {
        List<String> protein = names(usable, FoodCategory.MEAT, FoodCategory.SEAFOOD);
        List<String> veg = names(usable, FoodCategory.VEGETABLES);
        List<String> grains = names(usable, FoodCategory.GRAINS, FoodCategory.BAKERY);
        List<String> fruit = names(usable, FoodCategory.FRUITS);
        List<String> dairy = names(usable, FoodCategory.DAIRY);
        List<String> all = usable.stream().map(PantryItemView::name).distinct().toList();

        List<RecipeIdea> out = new ArrayList<>();

        List<String> stirFry = pick(expiring, Stream.concat(protein.stream(), veg.stream()).toList(), 4);
        if (stirFry.isEmpty()) {
            stirFry = pick(expiring, all, 3);
        }
        String base = grains.isEmpty() ? "rice or noodles" : grains.getFirst();
        out.add(new RecipeIdea(title(stirFry) + " Stir-Fry",
                "A fast, flexible stir-fry that clears out the fridge.", 20,
                concat(stirFry, List.of(base, "2 tbsp oil", "2 cloves garlic", "2 tbsp soy sauce")),
                List.of("Cook the " + base + " according to the packet and keep warm.",
                        "Cut " + join(stirFry) + " into bite-sized pieces.",
                        "Heat the oil in a wok or large pan over high heat and fry the garlic for 30 seconds.",
                        "Add the ingredients that take longest to cook first, then the rest; stir-fry 5–8 minutes.",
                        "Season with soy sauce, toss well and serve over the " + base + "."),
                stirFry));

        List<String> soup = pick(expiring, veg.isEmpty() ? all : veg, 5);
        out.add(new RecipeIdea("Hearty " + title(soup) + " Soup",
                "A forgiving one-pot soup — anything that's starting to wilt works here.", 35,
                concat(soup, List.of("1 onion", "1 litre stock", "salt and pepper", "1 tbsp oil")),
                List.of("Chop the onion and soften it in the oil in a large pot for 5 minutes.",
                        "Add " + join(soup) + ", chopped, and stir for 2 minutes.",
                        "Pour in the stock, bring to a boil, then simmer for 20 minutes until tender.",
                        "Blend partly or fully if you like a thicker soup, and season to taste."),
                soup));

        if (!fruit.isEmpty()) {
            List<String> f = pick(expiring, fruit, 3);
            String liquid = dairy.isEmpty() ? "milk or juice" : dairy.getFirst();
            out.add(new RecipeIdea(title(f) + " Smoothie Bowl", "Turns ripe fruit into a quick breakfast.", 10,
                    concat(f, List.of("1 cup " + liquid, "a handful of oats or nuts")),
                    List.of("Peel and chop " + join(f) + ".",
                            "Blend with the " + liquid + " until thick and smooth.",
                            "Pour into a bowl and top with oats, nuts or extra fruit."),
                    f));
        } else {
            List<String> bowl = pick(expiring, Stream.concat(dairy.stream(), all.stream()).distinct().toList(), 4);
            out.add(new RecipeIdea(title(bowl) + " Frittata", "Eggs bind almost any leftovers into a meal.", 25,
                    concat(bowl, List.of("6 eggs", "50 g grated cheese", "salt and pepper")),
                    List.of("Heat the oven grill. Whisk the eggs with salt and pepper.",
                            "Soften " + join(bowl) + " in an oven-safe pan for 5 minutes.",
                            "Pour in the eggs and cook on low heat for 8 minutes until almost set.",
                            "Sprinkle with cheese and grill for 3–4 minutes until golden."),
                    bowl));
        }
        return out;
    }

    private static List<String> names(List<PantryItemView> items, FoodCategory... cats) {
        Set<FoodCategory> set = Set.of(cats);
        return items.stream().filter(i -> set.contains(i.category())).map(PantryItemView::name).distinct().toList();
    }

    /** Up to {@code n} items from {@code pool}, preferring ones that expire soon. */
    private static List<String> pick(List<String> expiring, List<String> pool, int n) {
        Set<String> out = new LinkedHashSet<>();
        expiring.stream().filter(pool::contains).forEach(out::add);
        out.addAll(pool);
        return out.stream().limit(n).toList();
    }

    private static String title(List<String> items) {
        if (items.isEmpty()) {
            return "Pantry";
        }
        String first = items.getFirst();
        return Character.toUpperCase(first.charAt(0)) + first.substring(1)
                + (items.size() > 1 ? " & " + items.get(1).toLowerCase(Locale.ROOT) : "");
    }

    private static String join(List<String> items) {
        return items.isEmpty() ? "the vegetables" : String.join(", ", items).toLowerCase(Locale.ROOT);
    }

    private static List<String> concat(List<String> a, List<String> b) {
        return Stream.concat(a.stream(), b.stream()).toList();
    }

    private static String sanitizeList(List<String> items) {
        return String.join(", ", items.stream().map(s -> s.replaceAll("[\\r\\n\"`{}]", " ").trim()).toList());
    }

    private static List<String> strings(JsonNode arr, int max, int maxLen) {
        List<String> out = new ArrayList<>();
        for (JsonNode n : arr) {
            String s = n.asString("").trim();
            if (!s.isEmpty() && out.size() < max) {
                out.add(trunc(s, maxLen));
            }
        }
        return out;
    }

    private static String trunc(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }

    static SavedRecipeView view(SavedRecipe r) {
        return new SavedRecipeView(r.getId(), r.getTitle(), r.getDescription(), r.getMinutes(),
                List.of(r.getIngredients()), List.of(r.getInstructions()), r.isFavorite(), r.getCreatedAt());
    }
}
