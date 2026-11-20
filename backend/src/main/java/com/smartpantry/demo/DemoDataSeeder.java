package com.smartpantry.demo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.smartpantry.ai.AiService;
import com.smartpantry.ai.FoodKnowledge;
import com.smartpantry.common.FoodCategory;
import com.smartpantry.common.QuantityUnit;
import com.smartpantry.common.StorageLocation;
import com.smartpantry.household.Household;
import com.smartpantry.household.HouseholdMember;
import com.smartpantry.household.HouseholdMemberRepository;
import com.smartpantry.household.HouseholdRepository;
import com.smartpantry.household.HouseholdRole;
import com.smartpantry.household.HouseholdService;
import com.smartpantry.nutrition.DayLog;
import com.smartpantry.nutrition.DayLogRepository;
import com.smartpantry.nutrition.MealEntry;
import com.smartpantry.nutrition.MealEntryRepository;
import com.smartpantry.nutrition.MealType;
import com.smartpantry.pantry.PantryItem;
import com.smartpantry.pantry.PantryItemRepository;
import com.smartpantry.shopping.ShoppingItem;
import com.smartpantry.shopping.ShoppingItemRepository;
import com.smartpantry.user.User;
import com.smartpantry.user.UserRepository;
import com.smartpantry.waste.WasteLog;
import com.smartpantry.waste.WasteLogRepository;
import com.smartpantry.waste.WasteReason;

/**
 * Creates a ready-to-explore demo account when started with {@code DEMO_DATA=true}. Replaces the
 * legacy unauthenticated POST /api/seed endpoint (which also double-hashed the demo password, so
 * the advertised credentials never worked).
 */
@Component
@ConditionalOnProperty(name = "app.demo-data", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {

    public static final String EMAIL = "demo@smartpantry.dev";
    public static final String PASSWORD = "demo1234";

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final UserRepository users;
    private final HouseholdService households;
    private final HouseholdRepository householdRepo;
    private final HouseholdMemberRepository members;
    private final PantryItemRepository pantry;
    private final ShoppingItemRepository shopping;
    private final WasteLogRepository waste;
    private final MealEntryRepository meals;
    private final DayLogRepository days;
    private final PasswordEncoder encoder;
    private final FoodKnowledge knowledge;

    public DemoDataSeeder(UserRepository users, HouseholdService households, HouseholdRepository householdRepo,
            HouseholdMemberRepository members, PantryItemRepository pantry, ShoppingItemRepository shopping,
            WasteLogRepository waste, MealEntryRepository meals, DayLogRepository days, PasswordEncoder encoder,
            FoodKnowledge knowledge) {
        this.users = users;
        this.households = households;
        this.householdRepo = householdRepo;
        this.members = members;
        this.pantry = pantry;
        this.shopping = shopping;
        this.waste = waste;
        this.meals = meals;
        this.days = days;
        this.encoder = encoder;
        this.knowledge = knowledge;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.existsByEmail(EMAIL)) {
            log.info("Demo account already exists: {} / {}", EMAIL, PASSWORD);
            return;
        }
        User demo = users.save(new User("Alex Demo", EMAIL, encoder.encode(PASSWORD)));
        HouseholdMember owner = households.createPersonalHousehold(demo);
        Household home = householdRepo.findById(owner.getHouseholdId()).orElseThrow();
        home.setName("Maple Street Home");
        home.setDescription("Shared kitchen for the Maple Street flat");

        User sam = users.save(new User("Sam Rivera", "sam@smartpantry.dev", encoder.encode(PASSWORD)));
        households.createPersonalHousehold(sam);
        members.save(new HouseholdMember(home.getId(), sam.getId(), HouseholdRole.MEMBER));

        LocalDate today = LocalDate.now();
        record Seed(String name, double qty, QuantityUnit unit, FoodCategory cat, StorageLocation loc, int days,
                Double low) {
        }
        List<Seed> seeds = List.of(
                new Seed("Whole milk", 1.5, QuantityUnit.L, FoodCategory.DAIRY, StorageLocation.FRIDGE, 2, 1.0),
                new Seed("Greek yogurt", 4, QuantityUnit.UNITS, FoodCategory.DAIRY, StorageLocation.FRIDGE, 6, null),
                new Seed("Eggs", 10, QuantityUnit.UNITS, FoodCategory.DAIRY, StorageLocation.FRIDGE, 18, 4.0),
                new Seed("Cheddar cheese", 300, QuantityUnit.G, FoodCategory.DAIRY, StorageLocation.FRIDGE, 20, null),
                new Seed("Chicken breast", 600, QuantityUnit.G, FoodCategory.MEAT, StorageLocation.FRIDGE, 1, null),
                new Seed("Salmon fillet", 2, QuantityUnit.UNITS, FoodCategory.SEAFOOD, StorageLocation.FREEZER, 60, null),
                new Seed("Spinach", 200, QuantityUnit.G, FoodCategory.VEGETABLES, StorageLocation.FRIDGE, 2, null),
                new Seed("Bell pepper", 3, QuantityUnit.UNITS, FoodCategory.VEGETABLES, StorageLocation.FRIDGE, 5, null),
                new Seed("Carrots", 1, QuantityUnit.KG, FoodCategory.VEGETABLES, StorageLocation.FRIDGE, 14, null),
                new Seed("Tomatoes", 5, QuantityUnit.UNITS, FoodCategory.VEGETABLES, StorageLocation.COUNTER, 3, null),
                new Seed("Bananas", 5, QuantityUnit.UNITS, FoodCategory.FRUITS, StorageLocation.COUNTER, 3, null),
                new Seed("Apples", 6, QuantityUnit.UNITS, FoodCategory.FRUITS, StorageLocation.FRIDGE, 21, null),
                new Seed("Strawberries", 250, QuantityUnit.G, FoodCategory.FRUITS, StorageLocation.FRIDGE, -1, null),
                new Seed("Sourdough bread", 1, QuantityUnit.UNITS, FoodCategory.BAKERY, StorageLocation.COUNTER, 1, null),
                new Seed("Basmati rice", 2, QuantityUnit.KG, FoodCategory.GRAINS, StorageLocation.PANTRY, 300, 0.5),
                new Seed("Spaghetti", 500, QuantityUnit.G, FoodCategory.GRAINS, StorageLocation.PANTRY, 400, null),
                new Seed("Rolled oats", 0.4, QuantityUnit.KG, FoodCategory.GRAINS, StorageLocation.PANTRY, 150, 0.5),
                new Seed("Canned chickpeas", 3, QuantityUnit.CAN, FoodCategory.CANNED, StorageLocation.CUPBOARD, 500, null),
                new Seed("Olive oil", 1, QuantityUnit.BOTTLE, FoodCategory.CONDIMENTS, StorageLocation.CUPBOARD, 240, null),
                new Seed("Orange juice", 1, QuantityUnit.L, FoodCategory.BEVERAGES, StorageLocation.FRIDGE, 4, null),
                new Seed("Frozen peas", 750, QuantityUnit.G, FoodCategory.FROZEN, StorageLocation.FREEZER, 200, null));
        int i = 0;
        for (Seed s : seeds) {
            PantryItem p = new PantryItem(home.getId(), i++ % 3 == 0 ? sam : demo);
            p.setName(s.name());
            p.setQuantity(BigDecimal.valueOf(s.qty()));
            p.setUnit(s.unit());
            p.setCategory(s.cat());
            p.setLocation(s.loc());
            p.setExpiryDate(today.plusDays(s.days()));
            p.setLowStockThreshold(s.low() == null ? null : BigDecimal.valueOf(s.low()));
            p.setNotes(knowledge.lookupOrGeneric(s.name()).tip());
            pantry.save(p);
        }

        for (String[] row : new String[][] { { "Coffee beans", "HIGH", "BEVERAGES" }, { "Avocados", "MEDIUM", "FRUITS" },
                { "Greek yogurt", "LOW", "DAIRY" }, { "Dish soap", "MEDIUM", "OTHER" } }) {
            ShoppingItem s = new ShoppingItem(home.getId(), demo);
            s.setName(row[0]);
            s.setPriority(ShoppingItem.Priority.valueOf(row[1]));
            s.setCategory(FoodCategory.valueOf(row[2]));
            shopping.save(s);
        }

        Object[][] wasted = { { "Lettuce", FoodCategory.VEGETABLES, 1, QuantityUnit.UNITS, WasteReason.SPOILED, 2.5, 2 },
                { "Milk", FoodCategory.DAIRY, 0.5, QuantityUnit.L, WasteReason.EXPIRED, 0.8, 5 },
                { "Bread", FoodCategory.BAKERY, 0.5, QuantityUnit.UNITS, WasteReason.EXPIRED, 1.5, 9 },
                { "Leftover curry", FoodCategory.OTHER, 400, QuantityUnit.G, WasteReason.LEFTOVERS, 4.0, 12 },
                { "Strawberries", FoodCategory.FRUITS, 200, QuantityUnit.G, WasteReason.SPOILED, 3.0, 15 },
                { "Yogurt", FoodCategory.DAIRY, 2, QuantityUnit.UNITS, WasteReason.EXPIRED, 1.8, 20 },
                { "Cilantro", FoodCategory.VEGETABLES, 1, QuantityUnit.PACK, WasteReason.OVERBOUGHT, 1.2, 24 },
                { "Chicken thighs", FoodCategory.MEAT, 500, QuantityUnit.G, WasteReason.EXPIRED, 6.0, 33 },
                { "Bananas", FoodCategory.FRUITS, 3, QuantityUnit.UNITS, WasteReason.SPOILED, 1.0, 40 } };
        for (Object[] w : wasted) {
            waste.save(new WasteLog(home.getId(), demo, (String) w[0], (FoodCategory) w[1],
                    BigDecimal.valueOf(((Number) w[2]).doubleValue()), (QuantityUnit) w[3], (WasteReason) w[4],
                    BigDecimal.valueOf((Double) w[5]), today.minusDays((Integer) w[6])));
        }

        Object[][] diary = { { "Rolled oats", 60.0, QuantityUnit.G, MealType.BREAKFAST },
                { "Bananas", 1.0, QuantityUnit.UNITS, MealType.BREAKFAST },
                { "Chicken breast", 150.0, QuantityUnit.G, MealType.LUNCH },
                { "Basmati rice", 80.0, QuantityUnit.G, MealType.LUNCH },
                { "Spaghetti", 100.0, QuantityUnit.G, MealType.DINNER },
                { "Apples", 1.0, QuantityUnit.UNITS, MealType.SNACK } };
        for (int d = 6; d >= 0; d--) {
            LocalDate date = today.minusDays(d);
            for (int k = 0; k < diary.length; k++) {
                if (d == 0 && k > 2) {
                    break; // today is still in progress
                }
                Object[] e = diary[(k + d) % diary.length];
                double qty = (Double) e[1] * (0.8 + (d % 3) * 0.2);
                meals.save(new MealEntry(demo.getId(), date, (MealType) diary[k][3], (String) e[0],
                        BigDecimal.valueOf(Math.round(qty * 100) / 100.0), (QuantityUnit) e[2],
                        knowledge.estimate((String) e[0], qty, (QuantityUnit) e[2]),
                        AiService.Source.KNOWLEDGE_BASE, null));
            }
            DayLog dl = new DayLog(demo.getId(), date);
            dl.setWaterMl(d == 0 ? 750 : 1500 + (d * 137) % 900);
            days.save(dl);
        }
        log.info("Demo data created. Sign in with {} / {}", EMAIL, PASSWORD);
    }
}
