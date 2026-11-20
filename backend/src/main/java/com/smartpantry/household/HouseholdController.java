package com.smartpantry.household;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.smartpantry.common.CurrentUser;
import com.smartpantry.household.HouseholdDtos.ChangeRoleRequest;
import com.smartpantry.household.HouseholdDtos.CreateHouseholdRequest;
import com.smartpantry.household.HouseholdDtos.HouseholdDetail;
import com.smartpantry.household.HouseholdDtos.HouseholdSummary;
import com.smartpantry.household.HouseholdDtos.JoinRequest;
import com.smartpantry.household.HouseholdDtos.TransferOwnershipRequest;
import com.smartpantry.household.HouseholdDtos.UpdateHouseholdRequest;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/households")
public class HouseholdController {

    private final HouseholdService service;
    private final CurrentUser currentUser;

    public HouseholdController(HouseholdService service, CurrentUser currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @GetMapping
    public List<HouseholdSummary> list() {
        return service.list(currentUser.id());
    }

    @GetMapping("/active")
    public HouseholdDetail active() {
        UUID me = currentUser.id();
        return service.detail(me, service.active(me).householdId());
    }

    @GetMapping("/{id}")
    public HouseholdDetail detail(@PathVariable UUID id) {
        return service.detail(currentUser.id(), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public HouseholdDetail create(@Valid @RequestBody CreateHouseholdRequest req) {
        return service.create(currentUser.id(), req);
    }

    @PostMapping("/join")
    public HouseholdDetail join(@Valid @RequestBody JoinRequest req) {
        return service.join(currentUser.id(), req.inviteCode());
    }

    @PostMapping("/{id}/activate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void activate(@PathVariable UUID id) {
        service.activate(currentUser.id(), id);
    }

    @PatchMapping("/{id}")
    public HouseholdDetail update(@PathVariable UUID id, @Valid @RequestBody UpdateHouseholdRequest req) {
        return service.update(currentUser.id(), id, req);
    }

    @PostMapping("/{id}/invite-code")
    public Map<String, String> regenerateInviteCode(@PathVariable UUID id) {
        return Map.of("inviteCode", service.regenerateInviteCode(currentUser.id(), id));
    }

    @PatchMapping("/{id}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changeRole(@PathVariable UUID id, @PathVariable UUID userId,
            @Valid @RequestBody ChangeRoleRequest req) {
        service.changeRole(currentUser.id(), id, userId, req.role());
    }

    @PostMapping("/{id}/transfer-ownership")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void transferOwnership(@PathVariable UUID id, @Valid @RequestBody TransferOwnershipRequest req) {
        service.transferOwnership(currentUser.id(), id, req.userId());
    }

    @DeleteMapping("/{id}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@PathVariable UUID id, @PathVariable UUID userId) {
        service.removeMember(currentUser.id(), id, userId);
    }

    @PostMapping("/{id}/leave")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void leave(@PathVariable UUID id) {
        service.leave(currentUser.id(), id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        service.delete(currentUser.id(), id);
    }
}
