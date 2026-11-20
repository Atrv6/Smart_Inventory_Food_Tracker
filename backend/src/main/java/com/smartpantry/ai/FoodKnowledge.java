package com.smartpantry.ai;

import static com.smartpantry.common.FoodCategory.BAKERY;
import static com.smartpantry.common.FoodCategory.BEVERAGES;
import static com.smartpantry.common.FoodCategory.CANNED;
import static com.smartpantry.common.FoodCategory.CONDIMENTS;
import static com.smartpantry.common.FoodCategory.DAIRY;
import static com.smartpantry.common.FoodCategory.FROZEN;
import static com.smartpantry.common.FoodCategory.FRUITS;
import static com.smartpantry.common.FoodCategory.GRAINS;
import static com.smartpantry.common.FoodCategory.MEAT;
import static com.smartpantry.common.FoodCategory.SEAFOOD;
import static com.smartpantry.common.FoodCategory.SNACKS;
import static com.smartpantry.common.FoodCategory.SPICES;
import static com.smartpantry.common.FoodCategory.VEGETABLES;
import static com.smartpantry.common.StorageLocation.COUNTER;
import static com.smartpantry.common.StorageLocation.CUPBOARD;
import static com.smartpantry.common.StorageLocation.FREEZER;
import static com.smartpantry.common.StorageLocation.FRIDGE;
import static com.smartpantry.common.StorageLocation.PANTRY;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.smartpantry.common.FoodCategory;
import com.smartpantry.common.QuantityUnit;
import com.smartpantry.common.StorageLocation;

/**
 * Small built-in food database used when no LLM is configured (and to sanity-check LLM output).
 * Values are typical approximations per 100 g / 100 ml, good enough for household tracking.
 */
@Component
public class FoodKnowledge {

    /**
     * @param gramsPerUnit typical weight of one piece/pack, used to convert "units" to grams
     */
    public record Food(String key, List<String> aliases, FoodCategory category, StorageLocation location,
            int shelfLifeDays, double gramsPerUnit, double kcal, double protein, double carbs, double fat,
            double fiber, double sugar, double sodiumMg, String tip) {

        List<String> keywords() {
            return java.util.stream.Stream.concat(java.util.stream.Stream.of(key), aliases.stream()).toList();
        }
    }

    public record Nutrition(double calories, double protein, double carbs, double fat, double fiber, double sugar,
            double sodium) {
        public static final Nutrition ZERO = new Nutrition(0, 0, 0, 0, 0, 0, 0);
    }

    private static Food f(String key, List<String> aliases, FoodCategory c, StorageLocation l, int days,
            double gPerUnit, double kcal, double p, double carb, double fat, double fib, double sug, double na,
            String tip) {
        return new Food(key, aliases, c, l, days, gPerUnit, kcal, p, carb, fat, fib, sug, na, tip);
    }

    private static final List<Food> FOODS = List.of(
            // dairy & eggs
            f("milk", List.of("whole milk", "skim milk"), DAIRY, FRIDGE, 7, 1000, 61, 3.2, 4.8, 3.3, 0, 5, 43, "Keep at the back of the fridge, not the door."),
            f("almond milk", List.of("oat milk", "soy milk"), BEVERAGES, FRIDGE, 7, 1000, 30, 1, 3, 1.2, 0.5, 2, 70, "Refrigerate after opening and use within 7–10 days."),
            f("yogurt", List.of("yoghurt", "curd", "greek yogurt"), DAIRY, FRIDGE, 10, 150, 61, 3.5, 4.7, 3.3, 0, 4.7, 46, "Keep sealed; a little whey on top is normal."),
            f("cheese", List.of("cheddar", "mozzarella", "parmesan", "paneer"), DAIRY, FRIDGE, 21, 200, 400, 25, 1.3, 33, 0, 0.5, 620, "Wrap in wax paper so it can breathe."),
            f("butter", List.of(), DAIRY, FRIDGE, 60, 250, 717, 0.9, 0.1, 81, 0, 0.1, 11, "Freeze extra blocks; they keep for months."),
            f("cream", List.of("heavy cream", "sour cream"), DAIRY, FRIDGE, 10, 250, 340, 2.8, 2.7, 36, 0, 2.9, 38, "Smell before using once opened."),
            f("egg", List.of("eggs"), DAIRY, FRIDGE, 28, 50, 143, 12.6, 0.7, 9.5, 0, 0.4, 142, "Store in the carton on a shelf, not the door."),
            // meat & seafood
            f("chicken", List.of("chicken breast", "chicken thigh"), MEAT, FRIDGE, 2, 200, 165, 31, 0, 3.6, 0, 0, 74, "Cook or freeze within 1–2 days."),
            f("beef", List.of("steak", "mince", "ground beef"), MEAT, FRIDGE, 3, 250, 250, 26, 0, 15, 0, 0, 72, "Keep on the lowest shelf to avoid drips."),
            f("pork", List.of("bacon", "ham", "sausage"), MEAT, FRIDGE, 4, 200, 242, 27, 0, 14, 0, 0, 62, "Freeze if you won't use it within a few days."),
            f("lamb", List.of("mutton"), MEAT, FRIDGE, 3, 250, 294, 25, 0, 21, 0, 0, 72, "Cook or freeze within 3 days."),
            f("fish", List.of("salmon", "tuna steak", "cod", "tilapia"), SEAFOOD, FRIDGE, 2, 200, 208, 20, 0, 13, 0, 0, 59, "Use within 1–2 days or freeze."),
            f("shrimp", List.of("prawns", "prawn"), SEAFOOD, FREEZER, 90, 250, 99, 24, 0.2, 0.3, 0, 0, 111, "Thaw overnight in the fridge."),
            // fruit
            f("apple", List.of("apples"), FRUITS, FRIDGE, 30, 180, 52, 0.3, 14, 0.2, 2.4, 10, 1, "Keep apart from other produce; apples speed ripening."),
            f("banana", List.of("bananas"), FRUITS, COUNTER, 5, 120, 89, 1.1, 23, 0.3, 2.6, 12, 1, "Separate bananas to slow ripening."),
            f("orange", List.of("oranges", "mandarin", "clementine"), FRUITS, COUNTER, 14, 130, 47, 0.9, 12, 0.1, 2.4, 9, 0, "Refrigerate to make them last twice as long."),
            f("lemon", List.of("lime", "lemons"), FRUITS, FRIDGE, 21, 60, 29, 1.1, 9, 0.3, 2.8, 2.5, 2, "Store in a sealed bag in the fridge."),
            f("berries", List.of("strawberries", "blueberries", "raspberries", "strawberry", "blueberry"), FRUITS, FRIDGE, 4, 150, 45, 0.8, 11, 0.4, 2.2, 7, 1, "Wash only right before eating."),
            f("grapes", List.of("grape"), FRUITS, FRIDGE, 10, 150, 69, 0.7, 18, 0.2, 0.9, 16, 2, "Keep unwashed in a ventilated bag."),
            f("avocado", List.of("avocados"), FRUITS, COUNTER, 4, 170, 160, 2, 9, 15, 7, 0.7, 7, "Ripen on the counter, then refrigerate."),
            f("mango", List.of("mangoes"), FRUITS, COUNTER, 5, 300, 60, 0.8, 15, 0.4, 1.6, 14, 1, "Refrigerate once ripe."),
            f("pear", List.of("pears", "peach", "plum", "nectarine"), FRUITS, COUNTER, 6, 170, 57, 0.4, 15, 0.1, 3.1, 10, 1, "Ripen on the counter, then refrigerate."),
            f("watermelon", List.of("melon"), FRUITS, COUNTER, 10, 3000, 30, 0.6, 8, 0.2, 0.4, 6, 1, "Refrigerate once cut and cover the surface."),
            // vegetables
            f("tomato", List.of("tomatoes"), VEGETABLES, COUNTER, 7, 120, 18, 0.9, 3.9, 0.2, 1.2, 2.6, 5, "Keep on the counter for better flavour."),
            f("potato", List.of("potatoes"), VEGETABLES, PANTRY, 30, 200, 77, 2, 17, 0.1, 2.2, 0.8, 6, "Store in a cool, dark place away from onions."),
            f("onion", List.of("onions", "shallot"), VEGETABLES, PANTRY, 30, 150, 40, 1.1, 9, 0.1, 1.7, 4.2, 4, "Keep dry and ventilated, away from potatoes."),
            f("garlic", List.of(), VEGETABLES, PANTRY, 90, 50, 149, 6.4, 33, 0.5, 2.1, 1, 17, "Store whole bulbs in a dry, airy spot."),
            f("carrot", List.of("carrots"), VEGETABLES, FRIDGE, 21, 60, 41, 0.9, 10, 0.2, 2.8, 4.7, 69, "Remove green tops before storing."),
            f("lettuce", List.of("salad", "spinach", "kale", "greens", "arugula"), VEGETABLES, FRIDGE, 5, 200, 15, 1.4, 2.9, 0.2, 1.3, 0.8, 28, "Store with a paper towel to absorb moisture."),
            f("broccoli", List.of("cauliflower", "cabbage"), VEGETABLES, FRIDGE, 7, 300, 34, 2.8, 7, 0.4, 2.6, 1.7, 33, "Keep unwashed in a loose bag."),
            f("bell pepper", List.of("capsicum", "pepper", "peppers"), VEGETABLES, FRIDGE, 10, 150, 31, 1, 6, 0.3, 2.1, 4.2, 4, "Store whole and dry in the crisper."),
            f("cucumber", List.of("zucchini", "courgette"), VEGETABLES, FRIDGE, 7, 300, 15, 0.7, 3.6, 0.1, 0.5, 1.7, 2, "Wrap in a towel to prevent sliminess."),
            f("mushroom", List.of("mushrooms"), VEGETABLES, FRIDGE, 5, 200, 22, 3.1, 3.3, 0.3, 1, 2, 5, "Keep in a paper bag, not plastic."),
            f("corn", List.of("sweetcorn"), VEGETABLES, FRIDGE, 3, 200, 86, 3.2, 19, 1.2, 2.7, 6, 15, "Cook soon; sweetness fades quickly."),
            f("herbs", List.of("cilantro", "coriander", "parsley", "basil", "mint"), VEGETABLES, FRIDGE, 7, 30, 30, 2.5, 5, 0.6, 3, 0.5, 30, "Stand stems in a glass of water like flowers."),
            // grains & bakery
            f("bread", List.of("loaf", "baguette", "bun", "buns", "bagel", "tortilla", "roti", "naan"), BAKERY, COUNTER, 5, 500, 265, 9, 49, 3.2, 2.7, 5, 491, "Freeze slices you won't eat within a few days."),
            f("rice", List.of("basmati"), GRAINS, PANTRY, 365, 1000, 360, 7, 79, 0.6, 1.3, 0.1, 5, "Keep in an airtight container."),
            f("pasta", List.of("spaghetti", "noodles", "macaroni", "penne"), GRAINS, PANTRY, 365, 500, 371, 13, 75, 1.5, 3.2, 2.7, 6, "Store dry pasta airtight; it keeps for a year or more."),
            f("flour", List.of("atta", "maida"), GRAINS, PANTRY, 180, 1000, 364, 10, 76, 1, 2.7, 0.3, 2, "Keep airtight to avoid pantry moths."),
            f("oats", List.of("oatmeal", "porridge", "muesli", "granola"), GRAINS, PANTRY, 180, 500, 389, 17, 66, 7, 10, 1, 2, "Store airtight in a cool cupboard."),
            f("cereal", List.of("cornflakes"), GRAINS, PANTRY, 120, 500, 379, 7, 84, 1, 3, 10, 700, "Fold the inner bag tightly after opening."),
            f("lentils", List.of("dal", "chickpeas", "beans", "kidney beans"), GRAINS, PANTRY, 365, 500, 352, 25, 63, 1, 11, 2, 6, "Keep dry and airtight."),
            // canned / condiments / spices / snacks
            f("canned", List.of("tinned", "canned beans", "canned tomatoes", "tuna can", "soup can"), CANNED, CUPBOARD, 730, 400, 80, 5, 12, 1, 3, 2, 300, "Refrigerate leftovers in a separate container."),
            f("ketchup", List.of("mustard", "mayonnaise", "mayo", "sauce", "soy sauce", "salsa"), CONDIMENTS, FRIDGE, 180, 300, 112, 1.2, 26, 0.1, 0.3, 22, 900, "Refrigerate after opening."),
            f("olive oil", List.of("oil", "vegetable oil", "ghee"), CONDIMENTS, CUPBOARD, 365, 500, 884, 0, 0, 100, 0, 0, 2, "Keep away from heat and light."),
            f("honey", List.of("jam", "peanut butter", "nutella", "syrup"), CONDIMENTS, CUPBOARD, 365, 350, 304, 0.3, 82, 0, 0.2, 82, 4, "Keeps almost indefinitely at room temperature."),
            f("sugar", List.of("brown sugar"), CONDIMENTS, CUPBOARD, 730, 1000, 387, 0, 100, 0, 0, 100, 1, "Store airtight to prevent clumping."),
            f("salt", List.of("pepper powder", "spice", "spices", "cumin", "turmeric", "chili powder", "paprika", "cinnamon"), SPICES, CUPBOARD, 365, 100, 250, 10, 50, 5, 20, 2, 500, "Keep spices away from the stove's heat."),
            f("chips", List.of("crisps", "crackers", "popcorn", "pretzels"), SNACKS, CUPBOARD, 60, 150, 536, 7, 53, 35, 4.4, 0.4, 525, "Clip bags shut to keep them crunchy."),
            f("chocolate", List.of("cookies", "biscuits", "candy"), SNACKS, CUPBOARD, 180, 100, 535, 7.6, 59, 30, 3.4, 51, 79, "Store cool and dry, not in the fridge."),
            f("nuts", List.of("almonds", "cashews", "walnuts", "peanuts"), SNACKS, PANTRY, 180, 200, 607, 20, 21, 54, 7, 4, 6, "Refrigerate to stop nuts going rancid."),
            // beverages / frozen
            f("juice", List.of("orange juice", "apple juice"), BEVERAGES, FRIDGE, 7, 1000, 45, 0.7, 10, 0.2, 0.2, 8.4, 1, "Use within a week of opening."),
            f("coffee", List.of("tea"), BEVERAGES, CUPBOARD, 180, 250, 2, 0.1, 0, 0, 0, 0, 2, "Keep airtight and away from light."),
            f("soda", List.of("cola", "soft drink", "sparkling water", "water"), BEVERAGES, PANTRY, 270, 330, 41, 0, 10.6, 0, 0, 10.6, 4, "Chill before serving."),
            f("ice cream", List.of("frozen dessert"), FROZEN, FREEZER, 60, 500, 207, 3.5, 24, 11, 0.7, 21, 80, "Press cling film onto the surface to avoid ice crystals."),
            f("frozen vegetables", List.of("frozen peas", "peas", "frozen fruit", "frozen pizza", "fries"), FROZEN, FREEZER, 240, 500, 70, 3, 12, 1, 4, 3, 50, "Keep the freezer at -18°C or colder."),
            f("tofu", List.of("tempeh"), VEGETABLES, FRIDGE, 7, 400, 76, 8, 1.9, 4.8, 0.3, 0.6, 7, "Keep opened tofu covered in fresh water."));

    private static final Food GENERIC = f("food", List.of(), FoodCategory.OTHER, PANTRY, 14, 100, 150, 5, 20, 5,
            1, 3, 100, "Check the label for storage instructions.");

    private record Keyword(Food food, String word, Pattern pattern) {
    }

    private static final List<Keyword> KEYWORDS = FOODS.stream()
            .flatMap(food -> food.keywords().stream()
                    .map(k -> new Keyword(food, k, Pattern.compile("\\b" + Pattern.quote(k) + "(e?s)?\\b"))))
            .toList();

    /** Best keyword match: the longest alias that appears as a whole word in the name. */
    public Optional<Food> lookup(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        String n = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z ]", " ");
        return KEYWORDS.stream()
                .filter(k -> k.pattern().matcher(n).find())
                .max(Comparator.comparingInt(k -> k.word().length()))
                .map(Keyword::food);
    }

    public Food lookupOrGeneric(String name) {
        return lookup(name).orElse(GENERIC);
    }

    /** Approximate weight in grams (volume treated as water-dense, counts via typical piece weight). */
    public double grams(Food food, double quantity, QuantityUnit unit) {
        return switch (unit.kind()) {
            case MASS, VOLUME -> unit.toBase(quantity);
            case COUNT -> quantity * switch (unit) {
                case UNITS -> food.gramsPerUnit();
                case BOTTLE -> 500;
                case CAN -> 400;
                case BOX -> 300;
                default -> Math.max(food.gramsPerUnit(), 100);
            };
        };
    }

    public Nutrition estimate(String name, double quantity, QuantityUnit unit) {
        if (quantity <= 0) {
            return Nutrition.ZERO;
        }
        Food food = lookupOrGeneric(name);
        double factor = grams(food, quantity, unit) / 100.0;
        return new Nutrition(round(food.kcal() * factor), round(food.protein() * factor),
                round(food.carbs() * factor), round(food.fat() * factor), round(food.fiber() * factor),
                round(food.sugar() * factor), round(food.sodiumMg() * factor));
    }

    static double round(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
