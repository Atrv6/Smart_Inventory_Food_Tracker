package com.smartpantry.waste;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartpantry.ai.FoodKnowledge;
import com.smartpantry.common.ApiException;
import com.smartpantry.common.FoodCategory;
import com.smartpantry.pantry.PantryService;
import com.smartpantry.pantry.PantryService.Ctx;
import com.smartpantry.waste.WasteDtos.Analytics;
import com.smartpantry.waste.WasteDtos.CategoryStat;
import com.smartpantry.waste.WasteDtos.DailyStat;
import com.smartpantry.waste.WasteDtos.ItemStat;
import com.smartpantry.waste.WasteDtos.ReasonStat;
import com.smartpantry.waste.WasteDtos.WasteRequest;
import com.smartpantry.waste.WasteDtos.WasteView;

@Service
@Transactional
public class WasteService {

    private final WasteLogRepository repo;
    private final PantryService pantry;
    private final FoodKnowledge knowledge;

    public WasteService(WasteLogRepository repo, PantryService pantry, FoodKnowledge knowledge) {
        this.repo = repo;
        this.pantry = pantry;
        this.knowledge = knowledge;
    }

    public List<WasteView> list(UUID userId, int days) {
        Ctx ctx = pantry.ctx(userId);
        return logs(ctx, ctx.today().minusDays(clampDays(days) - 1L)).stream().map(WasteService::view).toList();
    }

    public WasteView create(UUID userId, WasteRequest req) {
        Ctx ctx = pantry.ctx(userId);
        LocalDate on = req.wastedOn() == null ? ctx.today() : req.wastedOn();
        if (on.isAfter(ctx.today())) {
            throw ApiException.badRequest("Waste date cannot be in the future");
        }
        FoodCategory category = req.category() != null ? req.category()
                : knowledge.lookupOrGeneric(req.name()).category();
        WasteLog log = repo.save(new WasteLog(ctx.householdId(), ctx.user(), req.name().trim(), category,
                req.quantity(), req.unit(), req.reason(), req.estimatedValue(), on));
        return view(log);
    }

    public void delete(UUID userId, UUID id) {
        Ctx ctx = pantry.ctx(userId);
        if (!ctx.membership().canDelete()) {
            throw ApiException.forbidden("Your household only lets admins remove entries");
        }
        repo.delete(repo.findByIdAndHouseholdId(id, ctx.householdId())
                .orElseThrow(() -> ApiException.notFound("Waste entry")));
    }

    public Analytics analytics(UUID userId, int requestedDays) {
        Ctx ctx = pantry.ctx(userId);
        int days = clampDays(requestedDays);
        LocalDate from = ctx.today().minusDays(days - 1L);
        LocalDate prevFrom = from.minusDays(days);
        List<WasteLog> both = logs(ctx, prevFrom);
        List<WasteLog> current = both.stream().filter(l -> !l.getWastedOn().isBefore(from)).toList();
        List<WasteLog> previous = both.stream().filter(l -> l.getWastedOn().isBefore(from)).toList();

        Map<FoodCategory, List<WasteLog>> byCat = current.stream()
                .collect(Collectors.groupingBy(WasteLog::getCategory, () -> new EnumMap<>(FoodCategory.class),
                        Collectors.toList()));
        List<CategoryStat> categories = byCat.entrySet().stream()
                .map(e -> new CategoryStat(e.getKey(), e.getValue().size(), sum(e.getValue())))
                .sorted(Comparator.comparingLong(CategoryStat::count).reversed())
                .toList();

        List<ReasonStat> reasons = current.stream()
                .collect(Collectors.groupingBy(WasteLog::getReason, () -> new EnumMap<>(WasteReason.class),
                        Collectors.counting()))
                .entrySet().stream().map(e -> new ReasonStat(e.getKey(), e.getValue()))
                .sorted(Comparator.comparingLong(ReasonStat::count).reversed()).toList();

        Map<LocalDate, List<WasteLog>> byDay = current.stream().collect(Collectors.groupingBy(WasteLog::getWastedOn));
        List<DailyStat> daily = new ArrayList<>(days);
        for (LocalDate d = from; !d.isAfter(ctx.today()); d = d.plusDays(1)) {
            List<WasteLog> dayLogs = byDay.getOrDefault(d, List.of());
            daily.add(new DailyStat(d, dayLogs.size(), sum(dayLogs)));
        }

        Map<String, Long> names = current.stream()
                .collect(Collectors.groupingBy(l -> l.getName().trim().toLowerCase(Locale.ROOT), LinkedHashMap::new,
                        Collectors.counting()));
        Map<String, String> displayNames = new LinkedHashMap<>();
        current.forEach(l -> displayNames.putIfAbsent(l.getName().trim().toLowerCase(Locale.ROOT), l.getName().trim()));
        List<ItemStat> top = names.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(5).map(e -> new ItemStat(displayNames.get(e.getKey()), e.getValue())).toList();

        double grams = 0, ml = 0, pieces = 0;
        for (WasteLog l : current) {
            double base = l.getUnit().toBase(l.getQuantity().doubleValue());
            switch (l.getUnit().kind()) {
                case MASS -> grams += base;
                case VOLUME -> ml += base;
                case COUNT -> pieces += base;
            }
        }
        return new Analytics(days, current.size(), sum(current), previous.size(), sum(previous),
                round2(grams / 1000), round2(ml / 1000), round2(pieces), categories, reasons, daily, top);
    }

    private List<WasteLog> logs(Ctx ctx, LocalDate from) {
        return repo.findByHouseholdIdAndWastedOnGreaterThanEqualOrderByWastedOnDescCreatedAtDesc(ctx.householdId(),
                from);
    }

    static int clampDays(int days) {
        return Math.max(1, Math.min(days, 365));
    }

    private static BigDecimal sum(List<WasteLog> logs) {
        return logs.stream().map(WasteLog::getEstimatedValue).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static double round2(double v) {
        return Math.round(v * 100) / 100.0;
    }

    static WasteView view(WasteLog l) {
        return new WasteView(l.getId(), l.getName(), l.getCategory(), l.getQuantity(), l.getUnit(), l.getReason(),
                l.getEstimatedValue(), l.getWastedOn(), l.getUser() == null ? null : l.getUser().getName(),
                l.getCreatedAt());
    }
}
