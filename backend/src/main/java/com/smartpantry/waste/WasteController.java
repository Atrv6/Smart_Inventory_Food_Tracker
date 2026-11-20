package com.smartpantry.waste;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.smartpantry.common.CurrentUser;
import com.smartpantry.waste.WasteDtos.Analytics;
import com.smartpantry.waste.WasteDtos.WasteRequest;
import com.smartpantry.waste.WasteDtos.WasteView;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/waste")
public class WasteController {

    private final WasteService waste;
    private final CurrentUser currentUser;

    public WasteController(WasteService waste, CurrentUser currentUser) {
        this.waste = waste;
        this.currentUser = currentUser;
    }

    @GetMapping
    public List<WasteView> list(@RequestParam(defaultValue = "30") int days) {
        return waste.list(currentUser.id(), days);
    }

    @GetMapping("/analytics")
    public Analytics analytics(@RequestParam(defaultValue = "30") int days) {
        return waste.analytics(currentUser.id(), days);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public WasteView create(@Valid @RequestBody WasteRequest req) {
        return waste.create(currentUser.id(), req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        waste.delete(currentUser.id(), id);
    }
}
