package com.smartpantry.nutrition;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartpantry.ai.AiService;
import com.smartpantry.ai.AiService.NutritionEstimate;
import com.smartpantry.ai.FoodKnowledge.Nutrition;
import com.smartpantry.common.ApiException;
import com.smartpantry.pantry.PantryItem;
import com.smartpantry.pantry.PantryItemRepository;
import com.smartpantry.pantry.PantryService;
import com.smartpantry.pantry.PantryService.Ctx;
import com.smartpantry.nutrition.NutritionDtos.AddEntryRequest;
import com.smartpantry.nutrition.NutritionDtos.AddResult;
import com.smartpantry.nutrition.NutritionDtos.DayView;
import com.smartpantry.nutrition.NutritionDtos.EntryView;
import com.smartpantry.nutrition.NutritionDtos.History;
import com.smartpantry.nutrition.NutritionDtos.HistoryDay;
import com.smartpantry.nutrition.NutritionDtos.MealFromPantryRequest;
import com.smartpantry.nutrition.NutritionDtos.MealGroup;
import com.smartpantry.nutrition.NutritionDtos.MealItem;
import com.smartpantry.nutrition.NutritionDtos.Totals;
import com.smartpantry.nutrition.NutritionDtos.UpdateDayRequest;

/**
 * Personal food diary. Entries are per user (not shared), but eating from the pantry decrements the
 * shared household inventory. Days are plain dates in the user's time zone.
 */
@Service
@Transactional
public class NutritionService {

    private final MealEntryRepository entries;
    private final DayLogRepository dayLogs;
    private final PantryService pantry;
    private final PantryItemRepository pantryItems;
    private final AiService ai;

    public NutritionService(MealEntryRepository entries, DayLogRepository dayLogs, PantryService pantry,
            PantryItemRepository pantryItems, AiService ai) {
        this.entries = entries;
        this.dayLogs = dayLogs;
        this.pantry = pantry;
        this.pantryItems = pantryItems;
        this.ai = ai;
    }

    public DayView day(UUID userId, LocalDate date) {
        Ctx ctx = pantry.ctx(userId);
        return dayView(ctx, date == null ? ctx.today() : date);
    }

    public AddResult addEntry(UUID userId, AddEntryRequest req) {
        Ctx ctx = pantry.ctx(userId);
        LocalDate date = resolveDate(ctx, req.date());
        MealEntry entry;
        String message;
        if (req.pantryItemId() != null) {
            PantryItem item = pantry.requireForUpdate(ctx, req.pantryItemId());
            NutritionEstimate est = req.calories() != null
                    ? manual(req)
                    : ai.estimateNutrition(item.getName(), req.quantity().doubleValue(), item.getUnit());
            entry = new MealEntry(userId, date, req.mealType(), item.getName(), req.quantity(), item.getUnit(),
                    est.nutrition(), est.source(), item.getId());
            entries.save(entry);
            pantry.reduce(ctx, item, req.quantity());
            message = describe(entry);
        } else {
            if (req.name() == null || req.name().isBlank() || req.unit() == null) {
                throw ApiException.badRequest("Choose a pantry item, or give the food a name and unit");
            }
            NutritionEstimate est = req.calories() != null
                    ? manual(req)
                    : ai.estimateNutrition(req.name(), req.quantity().doubleValue(), req.unit());
            entry = entries.save(new MealEntry(userId, date, req.mealType(), req.name().trim(), req.quantity(),
                    req.unit(), est.nutrition(), est.source(), null));
            message = describe(entry);
        }
        return new AddResult(List.of(view(entry)), List.of(message), dayView(ctx, date));
    }

    /** Logs several pantry items as one meal. All-or-nothing: validated before anything changes. */
    public AddResult addMealFromPantry(UUID userId, MealFromPantryRequest req) {
        Ctx ctx = pantry.ctx(userId);
        LocalDate date = resolveDate(ctx, req.date());
        Map<UUID, BigDecimal> requested = new LinkedHashMap<>();
        for (MealItem i : req.items()) {
            requested.merge(i.pantryItemId(), i.quantity(), BigDecimal::add);
        }
        Map<UUID, PantryItem> found = new HashMap<>();
        for (Map.Entry<UUID, BigDecimal> e : requested.entrySet()) {
            PantryItem item = pantry.requireForUpdate(ctx, e.getKey());
            if (e.getValue().compareTo(item.getQuantity()) > 0) {
                throw ApiException.badRequest("Only " + item.getQuantity().stripTrailingZeros().toPlainString() + " "
                        + item.getUnit().name().toLowerCase(Locale.ROOT) + " of " + item.getName() + " left");
            }
            found.put(e.getKey(), item);
        }
        List<EntryView> added = new ArrayList<>();
        List<String> messages = new ArrayList<>();
        for (Map.Entry<UUID, BigDecimal> e : requested.entrySet()) {
            PantryItem item = found.get(e.getKey());
            NutritionEstimate est = ai.estimateNutrition(item.getName(), e.getValue().doubleValue(), item.getUnit());
            MealEntry entry = entries.save(new MealEntry(userId, date, req.mealType(), item.getName(), e.getValue(),
                    item.getUnit(), est.nutrition(), est.source(), item.getId()));
            added.add(view(entry));
            messages.add(describe(entry));
            pantry.reduce(ctx, item, e.getValue());
        }
        return new AddResult(added, messages, dayView(ctx, date));
    }

    /** Deletes a diary entry; with {@code restore} the amount goes back to the pantry item if it still exists. */
    public DayView deleteEntry(UUID userId, UUID entryId, boolean restore) {
        Ctx ctx = pantry.ctx(userId);
        MealEntry entry = entries.findByIdAndUserId(entryId, userId)
                .orElseThrow(() -> ApiException.notFound("Entry"));
        if (restore && entry.getPantryItemId() != null) {
            pantryItems.findByIdAndHouseholdId(entry.getPantryItemId(), ctx.householdId()).ifPresent(item -> {
                item.setQuantity(item.getQuantity().add(entry.getQuantity()));
                item.setUpdatedBy(ctx.user());
            });
        }
        entries.delete(entry);
        return dayView(ctx, entry.getLogDate());
    }

    public DayView updateDay(UUID userId, UpdateDayRequest req) {
        Ctx ctx = pantry.ctx(userId);
        LocalDate date = resolveDate(ctx, req.date());
        DayLog log = dayLogs.findById(new DayLog.Key(userId, date)).orElseGet(() -> new DayLog(userId, date));
        if (req.waterMl() != null) {
            log.setWaterMl(req.waterMl());
        }
        if (req.notes() != null) {
            log.setNotes(req.notes().isBlank() ? null : req.notes().trim());
        }
        dayLogs.save(log);
        return dayView(ctx, date);
    }

    public History history(UUID userId, int requestedDays) {
        Ctx ctx = pantry.ctx(userId);
        int days = Math.max(1, Math.min(requestedDays, 365));
        LocalDate to = ctx.today();
        LocalDate from = to.minusDays(days - 1L);
        Map<LocalDate, Totals> totals = new HashMap<>();
        for (MealEntry e : entries.findByUserIdAndLogDateBetween(userId, from, to)) {
            totals.merge(e.getLogDate(), Totals.ZERO.plus(e), (a, b) -> new Totals(a.calories() + b.calories(),
                    a.protein() + b.protein(), a.carbs() + b.carbs(), a.fat() + b.fat(), a.fiber() + b.fiber(),
                    a.sugar() + b.sugar(), a.sodium() + b.sodium()));
        }
        Map<LocalDate, Integer> water = new HashMap<>();
        dayLogs.findByUserIdAndLogDateBetween(userId, from, to).forEach(d -> water.put(d.getLogDate(), d.getWaterMl()));

        List<HistoryDay> series = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            Totals t = totals.getOrDefault(d, Totals.ZERO).rounded();
            series.add(new HistoryDay(d, t.calories(), t.protein(), t.carbs(), t.fat(), water.getOrDefault(d, 0)));
        }
        List<Totals> logged = totals.values().stream().toList();
        int n = logged.size();
        return new History(days, ctx.user().getDailyCalorieGoal(), n,
                avg(logged.stream().mapToDouble(Totals::calories).sum(), n),
                avg(logged.stream().mapToDouble(Totals::protein).sum(), n),
                avg(logged.stream().mapToDouble(Totals::carbs).sum(), n),
                avg(logged.stream().mapToDouble(Totals::fat).sum(), n), series);
    }

    // ----------------------------------------------------------------------------------------

    private DayView dayView(Ctx ctx, LocalDate date) {
        UUID userId = ctx.user().getId();
        List<MealEntry> list = entries.findByUserIdAndLogDateOrderByCreatedAtAsc(userId, date);
        Map<MealType, List<EntryView>> grouped = new EnumMap<>(MealType.class);
        for (MealType t : MealType.values()) {
            grouped.put(t, new ArrayList<>());
        }
        Totals totals = Totals.ZERO;
        for (MealEntry e : list) {
            grouped.get(e.getMealType()).add(view(e));
            totals = totals.plus(e);
        }
        List<MealGroup> meals = grouped.entrySet().stream()
                .map(g -> new MealGroup(g.getKey(),
                        Math.round(g.getValue().stream().mapToDouble(EntryView::calories).sum() * 10) / 10.0,
                        g.getValue()))
                .toList();
        DayLog log = dayLogs.findById(new DayLog.Key(userId, date)).orElse(null);
        return new DayView(date, ctx.user().getDailyCalorieGoal(), ctx.user().getDailyWaterGoalMl(),
                log == null ? 0 : log.getWaterMl(), log == null ? null : log.getNotes(), totals.rounded(), meals);
    }

    private static LocalDate resolveDate(Ctx ctx, LocalDate date) {
        LocalDate d = date == null ? ctx.today() : date;
        if (d.isAfter(ctx.today().plusDays(1))) {
            throw ApiException.badRequest("You can't log food for future dates");
        }
        return d;
    }

    private static NutritionEstimate manual(AddEntryRequest req) {
        return new NutritionEstimate(new Nutrition(req.calories(), orZero(req.protein()), orZero(req.carbs()),
                orZero(req.fat()), 0, 0, 0), AiService.Source.MANUAL);
    }

    private static double orZero(Double d) {
        return d == null ? 0 : d;
    }

    private static double avg(double total, int n) {
        return n == 0 ? 0 : Math.round(total / n * 10) / 10.0;
    }

    private static String describe(MealEntry e) {
        String qty = e.getQuantity().stripTrailingZeros().toPlainString() + " "
                + e.getUnit().name().toLowerCase(Locale.ROOT);
        String how = switch (e.getEstimateSource()) {
            case AI -> "AI estimate";
            case KNOWLEDGE_BASE -> "estimate";
            case MANUAL -> "entered manually";
        };
        return "%s (%s): %d kcal, %s".formatted(e.getName(), qty, Math.round(e.getCalories()), how);
    }

    static EntryView view(MealEntry e) {
        return new EntryView(e.getId(), e.getMealType(), e.getName(), e.getQuantity(), e.getUnit(), e.getCalories(),
                e.getProtein(), e.getCarbs(), e.getFat(), e.getFiber(), e.getSugar(), e.getSodium(),
                e.getEstimateSource(), e.getPantryItemId(), e.getCreatedAt());
    }
}
