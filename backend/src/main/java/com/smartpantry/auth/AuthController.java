package com.smartpantry.auth;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.smartpantry.auth.AuthDtos.AuthResponse;
import com.smartpantry.auth.AuthDtos.ChangePasswordRequest;
import com.smartpantry.auth.AuthDtos.LoginRequest;
import com.smartpantry.auth.AuthDtos.Profile;
import com.smartpantry.auth.AuthDtos.RegisterRequest;
import com.smartpantry.auth.AuthDtos.UpdateProfileRequest;
import com.smartpantry.common.CurrentUser;

import jakarta.validation.Valid;

@RestController
public class AuthController {

    private final AuthService auth;
    private final CurrentUser currentUser;

    public AuthController(AuthService auth, CurrentUser currentUser) {
        this.auth = auth;
        this.currentUser = currentUser;
    }

    @PostMapping("/api/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest req) {
        return auth.register(req);
    }

    @PostMapping("/api/auth/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req) {
        return auth.login(req);
    }

    @GetMapping("/api/me")
    public Profile me() {
        return auth.profile(currentUser.id());
    }

    @PatchMapping("/api/me")
    public Profile update(@Valid @RequestBody UpdateProfileRequest req) {
        return auth.updateProfile(currentUser.id(), req);
    }

    @PostMapping("/api/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@Valid @RequestBody ChangePasswordRequest req) {
        auth.changePassword(currentUser.id(), req);
    }
}
