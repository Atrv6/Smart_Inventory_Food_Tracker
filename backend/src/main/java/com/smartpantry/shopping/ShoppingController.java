package com.smartpantry.shopping;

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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.smartpantry.common.CurrentUser;
import com.smartpantry.shopping.ShoppingDtos.CheckoutRequest;
import com.smartpantry.shopping.ShoppingDtos.CheckoutResult;
import com.smartpantry.shopping.ShoppingDtos.ShoppingItemRequest;
import com.smartpantry.shopping.ShoppingDtos.ShoppingItemView;
import com.smartpantry.shopping.ShoppingDtos.Suggestion;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/shopping")
public class ShoppingController {

    private final ShoppingService shopping;
    private final CurrentUser currentUser;

    public ShoppingController(ShoppingService shopping, CurrentUser currentUser) {
        this.shopping = shopping;
        this.currentUser = currentUser;
    }

    @GetMapping
    public List<ShoppingItemView> list() {
        return shopping.list(currentUser.id());
    }

    @GetMapping("/suggestions")
    public List<Suggestion> suggestions() {
        return shopping.suggestions(currentUser.id());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ShoppingItemView create(@Valid @RequestBody ShoppingItemRequest req) {
        return shopping.create(currentUser.id(), req);
    }

    @PutMapping("/{id}")
    public ShoppingItemView update(@PathVariable UUID id, @Valid @RequestBody ShoppingItemRequest req) {
        return shopping.update(currentUser.id(), id, req);
    }

    @PostMapping("/{id}/purchased")
    public ShoppingItemView markPurchased(@PathVariable UUID id) {
        return shopping.setPurchased(currentUser.id(), id, true);
    }

    @DeleteMapping("/{id}/purchased")
    public ShoppingItemView unmarkPurchased(@PathVariable UUID id) {
        return shopping.setPurchased(currentUser.id(), id, false);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        shopping.delete(currentUser.id(), id);
    }

    @DeleteMapping("/purchased")
    public Map<String, Integer> clearPurchased() {
        return Map.of("removed", shopping.clearPurchased(currentUser.id()));
    }

    @PostMapping("/checkout")
    public CheckoutResult checkout(@RequestBody(required = false) CheckoutRequest req) {
        return shopping.checkout(currentUser.id(), req == null ? null : req.ids());
    }
}
