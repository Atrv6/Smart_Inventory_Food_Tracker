package com.smartpantry.pantry;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartpantry.common.ApiException;
import com.smartpantry.common.FoodCategory;
import com.smartpantry.common.StorageLocation;
import com.smartpantry.common.UserClock;
import com.smartpantry.household.HouseholdService;
import com.smartpantry.household.HouseholdService.Membership;
import com.smartpantry.pantry.PantryDtos.Alerts;
import com.smartpantry.pantry.PantryDtos.BulkAction;
import com.smartpantry.pantry.PantryDtos.BulkRequest;
import com.smartpantry.pantry.PantryDtos.DiscardRequest;
import com.smartpantry.pantry.PantryDtos.ItemChangeResult;
import com.smartpantry.pantry.PantryDtos.PantryItemRequest;
import com.smartpantry.pantry.PantryDtos.PantryItemView;
import com.smartpantry.pantry.PantryDtos.PantrySummary;
import com.smartpantry.shopping.ShoppingItem;
import com.smartpantry.shopping.ShoppingItemRepository;
import com.smartpantry.user.User;
import com.smartpantry.user.UserRepository;
import com.smartpantry.waste.WasteLog;
import com.smartpantry.waste.WasteLogRepository;
import com.smartpantry.waste.WasteReason;

/**
 * Shared household inventory. Every lookup is scoped to the caller's active household, so ids
 * from another household behave exactly like ids that do not exist (404).
 */
@Service
@Transactional
public class PantryService {

    public enum Sort { EXPIRY, NAME, NEWEST, QUANTITY }

    public record Filter(String search, FoodCategory category, StorageLocation location, ExpiryStatus status,
            Sort sort) {
    }

    /** Per-request context: who, where, and what "today" means for them. */
    public record Ctx(Membership membership, User user, LocalDate today) {
        public UUID householdId() {
            return membership.householdId();
        }

        public int warningDays() {
            return user.getExpiryWarningDays();
        }
    }

    private final PantryItemRepository items;
    private final WasteLogRepository wasteLogs;
    private final ShoppingItemRepository shopping;
    private final HouseholdService households;
    private final UserRepository users;
    private final UserClock clock;

    public PantryService(PantryItemRepository items, WasteLogRepository wasteLogs, ShoppingItemRepository shopping,
            HouseholdService households, UserRepository users, UserClock clock) {
        this.items = items;
        this.wasteLogs = wasteLogs;
        this.shopping = shopping;
        this.households = households;
        this.users = users;
        this.clock = clock;
    }

    public Ctx ctx(UUID userId) {
        Membership m = households.active(userId);
        User user = users.findById(userId).orElseThrow(() -> ApiException.unauthorized("Account no longer exists"));
        return new Ctx(m, user, clock.today());
    }

    // ---------------------------------------------------------------- queries

    public List<PantryItemView> list(UUID userId, Filter filter) {
        Ctx ctx = ctx(userId);
        String q = filter.search() == null ? "" : filter.search().trim().toLowerCase(Locale.ROOT);
        Comparator<PantryItemView> order = switch (filter.sort() == null ? Sort.EXPIRY : filter.sort()) {
            case NAME -> Comparator.comparing(v -> v.name().toLowerCase(Locale.ROOT));
            case NEWEST -> Comparator.comparing(PantryItemView::createdAt, Comparator.nullsLast(Comparator.reverseOrder()));
            case QUANTITY -> Comparator.comparing(PantryItemView::quantity).reversed();
            case EXPIRY -> Comparator.comparing(PantryItemView::expiryDate)
                    .thenComparing(v -> v.name().toLowerCase(Locale.ROOT));
        };
        return items.findByHouseholdIdOrderByExpiryDateAscNameAsc(ctx.householdId()).stream()
                .map(i -> view(i, ctx))
                // plain substring match: the legacy API fed user input straight into a regex
                .filter(v -> q.isEmpty() || v.name().toLowerCase(Locale.ROOT).contains(q)
                        || (v.notes() != null && v.notes().toLowerCase(Locale.ROOT).contains(q)))
                .filter(v -> filter.category() == null || v.category() == filter.category())
                .filter(v -> filter.location() == null || v.location() == filter.location())
                .filter(v -> filter.status() == null || v.status() == filter.status())
                .sorted(order)
                .toList();
    }

    public PantryItemView get(UUID userId, UUID id) {
        Ctx ctx = ctx(userId);
        return view(require(ctx, id), ctx);
    }

    public PantrySummary summary(UUID userId) {
        Ctx ctx = ctx(userId);
        List<PantryItemView> all = items.findByHouseholdIdOrderByExpiryDateAscNameAsc(ctx.householdId()).stream()
                .map(i -> view(i, ctx)).toList();
        Map<ExpiryStatus, Long> byStatus = all.stream()
                .collect(Collectors.groupingBy(PantryItemView::status, () -> new EnumMap<>(ExpiryStatus.class),
                        Collectors.counting()));
        return new PantrySummary(all.size(), byStatus.getOrDefault(ExpiryStatus.FRESH, 0L),
                byStatus.getOrDefault(ExpiryStatus.EXPIRING, 0L), byStatus.getOrDefault(ExpiryStatus.EXPIRED, 0L),
                all.stream().filter(PantryItemView::lowStock).count(),
                countBy(all, PantryItemView::category, FoodCategory.class),
                countBy(all, PantryItemView::location, StorageLocation.class));
    }

    public Alerts alerts(UUID userId) {
        Ctx ctx = ctx(userId);
        List<PantryItemView> all = items.findByHouseholdIdOrderByExpiryDateAscNameAsc(ctx.householdId()).stream()
                .map(i -> view(i, ctx)).toList();
        return new Alerts(
                all.stream().filter(v -> v.status() == ExpiryStatus.EXPIRED).toList(),
                all.stream().filter(v -> v.status() == ExpiryStatus.EXPIRING).toList(),
                all.stream().filter(PantryItemView::lowStock).toList());
    }

    // ---------------------------------------------------------------- commands

    public PantryItemView create(UUID userId, PantryItemRequest req) {
        Ctx ctx = ctx(userId);
        if (req.expiryDate().isBefore(ctx.today())) {
            throw ApiException.badRequest("Expiry date is in the past. Log it as waste instead of adding it.");
        }
        PantryItem item = new PantryItem(ctx.householdId(), ctx.user());
        apply(item, req);
        return view(items.save(item), ctx);
    }

    public PantryItemView update(UUID userId, UUID id, PantryItemRequest req) {
        Ctx ctx = ctx(userId);
        PantryItem item = require(ctx, id);
        apply(item, req);
        item.setUpdatedBy(ctx.user());
        return view(items.saveAndFlush(item), ctx);
    }

    /** Marks some (or all) of an item as used. Removes the item once nothing is left. */
    public ItemChangeResult consume(UUID userId, UUID id, BigDecimal amount) {
        Ctx ctx = ctx(userId);
        PantryItem item = require(ctx, id);
        return reduce(ctx, item, amount);
    }

    public ItemChangeResult discard(UUID userId, UUID id, DiscardRequest req) {
        Ctx ctx = ctx(userId);
        requireCanDelete(ctx);
        PantryItem item = require(ctx, id);
        BigDecimal amount = req.quantity() == null ? item.getQuantity() : req.quantity().min(item.getQuantity());
        wasteLogs.save(new WasteLog(ctx.householdId(), ctx.user(), item.getName(), item.getCategory(), amount,
                item.getUnit(), req.reason(), req.estimatedValue(), ctx.today()));
        return reduce(ctx, item, amount);
    }

    /** Removes an item without recording it anywhere (e.g. it was added by mistake). */
    public void delete(UUID userId, UUID id) {
        Ctx ctx = ctx(userId);
        requireCanDelete(ctx);
        items.delete(require(ctx, id));
    }

    public int bulk(UUID userId, BulkRequest req) {
        Ctx ctx = ctx(userId);
        if (req.action() != BulkAction.CONSUME) {
            requireCanDelete(ctx);
        }
        List<PantryItem> found = items.findByIdInAndHouseholdId(req.ids(), ctx.householdId());
        if (found.size() != req.ids().stream().distinct().count()) {
            throw ApiException.notFound("One or more items were");
        }
        for (PantryItem item : found) {
            if (req.action() == BulkAction.DISCARD) {
                WasteReason reason = req.reason() != null ? req.reason()
                        : (item.getExpiryDate().isBefore(ctx.today()) ? WasteReason.EXPIRED : WasteReason.OTHER);
                wasteLogs.save(new WasteLog(ctx.householdId(), ctx.user(), item.getName(), item.getCategory(),
                        item.getQuantity(), item.getUnit(), reason, BigDecimal.ZERO, ctx.today()));
            }
            items.delete(item);
        }
        return found.size();
    }

    /** Adds the item to the shopping list unless an unpurchased entry with that name already exists. */
    public boolean addToShoppingList(UUID userId, UUID id) {
        Ctx ctx = ctx(userId);
        PantryItem item = require(ctx, id);
        if (shopping.existsByHouseholdIdAndPurchasedFalseAndNameIgnoreCase(ctx.householdId(), item.getName())) {
            return false;
        }
        ShoppingItem s = new ShoppingItem(ctx.householdId(), ctx.user());
        s.setName(item.getName());
        s.setCategory(item.getCategory());
        s.setUnit(item.getUnit());
        BigDecimal qty = item.getLowStockThreshold() != null && item.getLowStockThreshold().signum() > 0
                ? item.getLowStockThreshold()
                : BigDecimal.ONE;
        s.setQuantity(qty);
        shopping.save(s);
        return true;
    }

    // ---------------------------------------------------------------- shared helpers

    /** Internal API used by nutrition tracking. Caller must already have resolved {@code ctx}. */
    public PantryItem requireForUpdate(Ctx ctx, UUID id) {
        return require(ctx, id);
    }

    public ItemChangeResult reduce(Ctx ctx, PantryItem item, BigDecimal amount) {
        if (amount.compareTo(item.getQuantity()) > 0) {
            throw ApiException.badRequest("Only " + item.getQuantity().stripTrailingZeros().toPlainString() + " "
                    + item.getUnit().name().toLowerCase(Locale.ROOT) + " of " + item.getName() + " left");
        }
        BigDecimal remaining = item.getQuantity().subtract(amount);
        if (remaining.signum() <= 0) {
            items.delete(item);
            return new ItemChangeResult(null, true);
        }
        item.setQuantity(remaining);
        item.setUpdatedBy(ctx.user());
        return new ItemChangeResult(view(items.saveAndFlush(item), ctx), false);
    }

    public PantryItemView view(PantryItem i, Ctx ctx) {
        long days = ChronoUnit.DAYS.between(ctx.today(), i.getExpiryDate());
        boolean low = i.getLowStockThreshold() != null && i.getQuantity().compareTo(i.getLowStockThreshold()) <= 0;
        return new PantryItemView(i.getId(), i.getName(), i.getQuantity(), i.getUnit(), i.getCategory(),
                i.getLocation(), i.getExpiryDate(), days, ExpiryStatus.of(i.getExpiryDate(), ctx.today(),
                        ctx.warningDays()),
                i.getLowStockThreshold(), low, i.getNotes(),
                i.getAddedBy() == null ? null : i.getAddedBy().getName(),
                i.getUpdatedBy() == null ? null : i.getUpdatedBy().getName(),
                i.getCreatedAt(), i.getUpdatedAt());
    }

    private PantryItem require(Ctx ctx, UUID id) {
        return items.findByIdAndHouseholdId(id, ctx.householdId()).orElseThrow(() -> ApiException.notFound("Item"));
    }

    private static void requireCanDelete(Ctx ctx) {
        if (!ctx.membership().canDelete()) {
            throw ApiException.forbidden("Your household only lets admins remove items");
        }
    }

    private static void apply(PantryItem item, PantryItemRequest req) {
        item.setName(req.name().trim());
        item.setQuantity(req.quantity());
        item.setUnit(req.unit());
        item.setCategory(req.category());
        item.setLocation(req.location());
        item.setExpiryDate(req.expiryDate());
        item.setLowStockThreshold(req.lowStockThreshold());
        item.setNotes(req.notes() == null || req.notes().isBlank() ? null : req.notes().trim());
    }

    private static <E extends Enum<E>> Map<E, Long> countBy(List<PantryItemView> all, Function<PantryItemView, E> key,
            Class<E> type) {
        return all.stream().collect(Collectors.groupingBy(key, () -> new EnumMap<>(type), Collectors.counting()));
    }
}
