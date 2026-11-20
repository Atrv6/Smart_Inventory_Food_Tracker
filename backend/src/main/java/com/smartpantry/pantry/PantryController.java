package com.smartpantry.pantry;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.smartpantry.common.CurrentUser;
import com.smartpantry.common.FoodCategory;
import com.smartpantry.common.StorageLocation;
import com.smartpantry.pantry.PantryDtos.Alerts;
import com.smartpantry.pantry.PantryDtos.BulkRequest;
import com.smartpantry.pantry.PantryDtos.BulkResult;
import com.smartpantry.pantry.PantryDtos.ConsumeRequest;
import com.smartpantry.pantry.PantryDtos.DiscardRequest;
import com.smartpantry.pantry.PantryDtos.ItemChangeResult;
import com.smartpantry.pantry.PantryDtos.PantryItemRequest;
import com.smartpantry.pantry.PantryDtos.PantryItemView;
import com.smartpantry.pantry.PantryDtos.PantrySummary;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/pantry")
public class PantryController {

    private final PantryService pantry;
    private final CurrentUser currentUser;

    public PantryController(PantryService pantry, CurrentUser currentUser) {
        this.pantry = pantry;
        this.currentUser = currentUser;
    }

    @GetMapping
    public List<PantryItemView> list(@RequestParam(required = false) String search,
            @RequestParam(required = false) FoodCategory category,
            @RequestParam(required = false) StorageLocation location,
            @RequestParam(required = false) ExpiryStatus status,
            @RequestParam(required = false) PantryService.Sort sort) {
        return pantry.list(currentUser.id(), new PantryService.Filter(search, category, location, status, sort));
    }

    @GetMapping("/summary")
    public PantrySummary summary() {
        return pantry.summary(currentUser.id());
    }

    @GetMapping("/alerts")
    public Alerts alerts() {
        return pantry.alerts(currentUser.id());
    }

    @GetMapping("/{id}")
    public PantryItemView get(@PathVariable UUID id) {
        return pantry.get(currentUser.id(), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PantryItemView create(@Valid @RequestBody PantryItemRequest req) {
        return pantry.create(currentUser.id(), req);
    }

    @PutMapping("/{id}")
    public PantryItemView update(@PathVariable UUID id, @Valid @RequestBody PantryItemRequest req) {
        return pantry.update(currentUser.id(), id, req);
    }

    @PostMapping("/{id}/consume")
    public ItemChangeResult consume(@PathVariable UUID id, @Valid @RequestBody ConsumeRequest req) {
        return pantry.consume(currentUser.id(), id, req.quantity());
    }

    @PostMapping("/{id}/discard")
    public ItemChangeResult discard(@PathVariable UUID id, @Valid @RequestBody DiscardRequest req) {
        return pantry.discard(currentUser.id(), id, req);
    }

    @PostMapping("/{id}/add-to-shopping")
    public Map<String, Boolean> addToShopping(@PathVariable UUID id) {
        return Map.of("added", pantry.addToShoppingList(currentUser.id(), id));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        pantry.delete(currentUser.id(), id);
    }

    @PostMapping("/bulk")
    public BulkResult bulk(@Valid @RequestBody BulkRequest req) {
        return new BulkResult(pantry.bulk(currentUser.id(), req));
    }
}
