package com.smartpantry.dashboard;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.smartpantry.common.CurrentUser;
import com.smartpantry.household.HouseholdMemberRepository;
import com.smartpantry.nutrition.NutritionDtos.DayView;
import com.smartpantry.nutrition.NutritionService;
import com.smartpantry.pantry.ExpiryStatus;
import com.smartpantry.pantry.PantryDtos.PantryItemView;
import com.smartpantry.pantry.PantryDtos.PantrySummary;
import com.smartpantry.pantry.PantryService;
import com.smartpantry.pantry.PantryService.Ctx;
import com.smartpantry.shopping.ShoppingItemRepository;
import com.smartpantry.waste.WasteDtos.Analytics;
import com.smartpantry.waste.WasteService;

@RestController
public class DashboardController {

    public record Dashboard(String userName, String householdName, long memberCount, PantrySummary pantry,
            List<PantryItemView> needsAttention, List<PantryItemView> recentlyAdded, long shoppingPending,
            long wasteItems30d, BigDecimal wasteValue30d, long wasteItemsPrev30d, double caloriesToday,
            int calorieGoal, int waterTodayMl, int waterGoalMl) {
    }

    private final CurrentUser currentUser;
    private final PantryService pantry;
    private final WasteService waste;
    private final NutritionService nutrition;
    private final ShoppingItemRepository shopping;
    private final HouseholdMemberRepository members;

    public DashboardController(CurrentUser currentUser, PantryService pantry, WasteService waste,
            NutritionService nutrition, ShoppingItemRepository shopping, HouseholdMemberRepository members) {
        this.currentUser = currentUser;
        this.pantry = pantry;
        this.waste = waste;
        this.nutrition = nutrition;
        this.shopping = shopping;
        this.members = members;
    }

    @GetMapping("/api/dashboard")
    @Transactional
    public Dashboard dashboard() {
        UUID me = currentUser.id();
        Ctx ctx = pantry.ctx(me);
        UUID hid = ctx.membership().householdId();
        List<PantryItemView> items = pantry.list(me, new PantryService.Filter(null, null, null, null,
                PantryService.Sort.EXPIRY));
        List<PantryItemView> attention = items.stream()
                .filter(v -> v.status() != ExpiryStatus.FRESH || v.lowStock())
                .limit(8).toList();
        List<PantryItemView> recent = items.stream()
                .sorted(Comparator.comparing(PantryItemView::createdAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(5).toList();
        Analytics w = waste.analytics(me, 30);
        DayView today = nutrition.day(me, ctx.today());
        return new Dashboard(ctx.user().getName(), ctx.membership().household().getName(),
                members.countByHouseholdId(hid), pantry.summary(me), attention, recent,
                shopping.countByHouseholdIdAndPurchasedFalse(hid), w.totalItems(), w.totalValue(),
                w.previousTotalItems(), today.totals().calories(), today.calorieGoal(), today.waterMl(),
                today.waterGoalMl());
    }
}
