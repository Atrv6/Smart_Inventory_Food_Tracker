package com.smartpantry.shopping;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartpantry.ai.FoodKnowledge;
import com.smartpantry.ai.FoodKnowledge.Food;
import com.smartpantry.common.ApiException;
import com.smartpantry.common.FoodCategory;
import com.smartpantry.common.QuantityUnit;
import com.smartpantry.pantry.ExpiryStatus;
import com.smartpantry.pantry.PantryDtos.PantryItemView;
import com.smartpantry.pantry.PantryItem;
import com.smartpantry.pantry.PantryItemRepository;
import com.smartpantry.pantry.PantryService;
import com.smartpantry.pantry.PantryService.Ctx;
import com.smartpantry.shopping.ShoppingDtos.CheckoutResult;
import com.smartpantry.shopping.ShoppingDtos.ShoppingItemRequest;
import com.smartpantry.shopping.ShoppingDtos.ShoppingItemView;
import com.smartpantry.shopping.ShoppingDtos.Suggestion;
import com.smartpantry.shopping.ShoppingDtos.SuggestionReason;
import com.smartpantry.shopping.ShoppingItem.Priority;

@Service
@Transactional
public class ShoppingService {

    private static final Comparator<ShoppingItemView> ORDER = Comparator
            .comparing(ShoppingItemView::purchased)
            .thenComparing(ShoppingItemView::priority, Comparator.reverseOrder())
            .thenComparing(ShoppingItemView::createdAt, Comparator.nullsLast(Comparator.reverseOrder()));

    private final ShoppingItemRepository repo;
    private final PantryItemRepository pantryItems;
    private final PantryService pantry;
    private final FoodKnowledge knowledge;

    public ShoppingService(ShoppingItemRepository repo, PantryItemRepository pantryItems, PantryService pantry,
            FoodKnowledge knowledge) {
        this.repo = repo;
        this.pantryItems = pantryItems;
        this.pantry = pantry;
        this.knowledge = knowledge;
    }

    public List<ShoppingItemView> list(UUID userId) {
        Ctx ctx = pantry.ctx(userId);
        return repo.findByHouseholdId(ctx.membership().householdId()).stream().map(ShoppingService::view)
                .sorted(ORDER).toList();
    }

    public ShoppingItemView create(UUID userId, ShoppingItemRequest req) {
        Ctx ctx = pantry.ctx(userId);
        ShoppingItem item = new ShoppingItem(ctx.membership().householdId(), ctx.user());
        apply(item, req);
        return view(repo.save(item));
    }

    public ShoppingItemView update(UUID userId, UUID id, ShoppingItemRequest req) {
        Ctx ctx = pantry.ctx(userId);
        ShoppingItem item = require(ctx, id);
        apply(item, req);
        return view(item);
    }

    public ShoppingItemView setPurchased(UUID userId, UUID id, boolean purchased) {
        Ctx ctx = pantry.ctx(userId);
        ShoppingItem item = require(ctx, id);
        item.setPurchased(purchased);
        return view(item);
    }

    public void delete(UUID userId, UUID id) {
        Ctx ctx = pantry.ctx(userId);
        repo.delete(require(ctx, id));
    }

    public int clearPurchased(UUID userId) {
        Ctx ctx = pantry.ctx(userId);
        List<ShoppingItem> purchased = repo.findByHouseholdIdAndPurchasedTrue(ctx.membership().householdId());
        repo.deleteAll(purchased);
        return purchased.size();
    }

    /**
     * Moves purchased items into the pantry with a storage location and expiry date inferred from
     * the item name (the legacy app hard-coded "+7 days" and crashed on free-text categories).
     */
    public CheckoutResult checkout(UUID userId, List<UUID> ids) {
        Ctx ctx = pantry.ctx(userId);
        UUID hid = ctx.membership().householdId();
        List<ShoppingItem> purchased = ids == null || ids.isEmpty()
                ? repo.findByHouseholdIdAndPurchasedTrue(hid)
                : repo.findByHouseholdIdAndPurchasedTrueAndIdIn(hid, ids);
        List<PantryItemView> created = new ArrayList<>();
        for (ShoppingItem s : purchased) {
            Food food = knowledge.lookupOrGeneric(s.getName());
            PantryItem p = new PantryItem(hid, ctx.user());
            p.setName(s.getName());
            p.setQuantity(s.getQuantity());
            p.setUnit(s.getUnit());
            p.setCategory(s.getCategory() == FoodCategory.OTHER ? food.category() : s.getCategory());
            p.setLocation(food.location());
            p.setExpiryDate(ctx.today().plusDays(food.shelfLifeDays()));
            p.setNotes(food.tip());
            created.add(pantry.view(pantryItems.save(p), ctx));
            repo.delete(s);
        }
        return new CheckoutResult(created.size(), created);
    }

    /** Pantry items that have run out, are low, or are about to expire and are not on the list yet. */
    public List<Suggestion> suggestions(UUID userId) {
        Ctx ctx = pantry.ctx(userId);
        UUID hid = ctx.membership().householdId();
        Set<String> onList = new HashSet<>();
        repo.findByHouseholdId(hid).stream().filter(s -> !s.isPurchased())
                .forEach(s -> onList.add(s.getName().toLowerCase(Locale.ROOT)));
        List<Suggestion> out = new ArrayList<>();
        for (PantryItem i : pantryItems.findByHouseholdIdOrderByExpiryDateAscNameAsc(hid)) {
            if (!onList.add(i.getName().toLowerCase(Locale.ROOT))) {
                continue;
            }
            PantryItemView v = pantry.view(i, ctx);
            SuggestionReason reason = v.lowStock() ? SuggestionReason.LOW_STOCK
                    : v.status() == ExpiryStatus.EXPIRED ? SuggestionReason.EXPIRED
                    : v.status() == ExpiryStatus.EXPIRING ? SuggestionReason.EXPIRING : null;
            if (reason != null) {
                out.add(new Suggestion(i.getId(), i.getName(), i.getCategory(), reason));
            }
        }
        return out;
    }

    private ShoppingItem require(Ctx ctx, UUID id) {
        return repo.findByIdAndHouseholdId(id, ctx.membership().householdId())
                .orElseThrow(() -> ApiException.notFound("Shopping item"));
    }

    private void apply(ShoppingItem item, ShoppingItemRequest req) {
        item.setName(req.name().trim());
        item.setQuantity(req.quantity() == null ? BigDecimal.ONE : req.quantity());
        item.setUnit(req.unit() == null ? QuantityUnit.UNITS : req.unit());
        item.setCategory(req.category() != null ? req.category() : knowledge.lookupOrGeneric(req.name()).category());
        item.setPriority(req.priority() == null ? Priority.MEDIUM : req.priority());
        item.setNotes(req.notes() == null || req.notes().isBlank() ? null : req.notes().trim());
    }

    static ShoppingItemView view(ShoppingItem s) {
        return new ShoppingItemView(s.getId(), s.getName(), s.getQuantity(), s.getUnit(), s.getCategory(),
                s.getPriority(), s.isPurchased(), s.getPurchasedAt(), s.getNotes(),
                s.getAddedBy() == null ? null : s.getAddedBy().getName(), s.getCreatedAt());
    }
}
