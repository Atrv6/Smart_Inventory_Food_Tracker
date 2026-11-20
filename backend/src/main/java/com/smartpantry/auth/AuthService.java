package com.smartpantry.auth;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartpantry.auth.AuthDtos.ActiveHousehold;
import com.smartpantry.auth.AuthDtos.AuthResponse;
import com.smartpantry.auth.AuthDtos.ChangePasswordRequest;
import com.smartpantry.auth.AuthDtos.LoginRequest;
import com.smartpantry.auth.AuthDtos.Profile;
import com.smartpantry.auth.AuthDtos.RegisterRequest;
import com.smartpantry.auth.AuthDtos.UpdateProfileRequest;
import com.smartpantry.common.ApiException;
import com.smartpantry.config.AppProperties;
import com.smartpantry.household.HouseholdService;
import com.smartpantry.household.HouseholdService.Membership;
import com.smartpantry.user.User;
import com.smartpantry.user.UserRepository;

@Service
@Transactional
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final HouseholdService households;
    private final AppProperties props;
    /** Used to make "unknown email" take as long as "wrong password" (no user enumeration by timing). */
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, JwtEncoder jwtEncoder,
            HouseholdService households, AppProperties props) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.households = households;
        this.props = props;
        this.dummyHash = passwordEncoder.encode("timing-equaliser");
    }

    public AuthResponse register(RegisterRequest req) {
        String email = normaliseEmail(req.email());
        if (users.existsByEmail(email)) {
            throw ApiException.conflict("An account with this email already exists");
        }
        User user = users.save(new User(req.name().trim(), email, passwordEncoder.encode(req.password())));
        households.createPersonalHousehold(user);
        return new AuthResponse(issueToken(user), profile(user.getId()));
    }

    public AuthResponse login(LoginRequest req) {
        User user = users.findByEmail(normaliseEmail(req.email())).orElse(null);
        String hash = user != null ? user.getPasswordHash() : dummyHash;
        boolean ok = passwordEncoder.matches(req.password(), hash);
        if (user == null || !ok) {
            throw ApiException.unauthorized("Incorrect email or password");
        }
        return new AuthResponse(issueToken(user), profile(user.getId()));
    }

    public Profile profile(UUID userId) {
        User user = users.findById(userId).orElseThrow(() -> ApiException.unauthorized("Account no longer exists"));
        Membership m = households.active(userId);
        return new Profile(user.getId(), user.getName(), user.getEmail(), user.getDailyCalorieGoal(),
                user.getDailyWaterGoalMl(), user.getExpiryWarningDays(),
                new ActiveHousehold(m.householdId(), m.household().getName(), m.role()));
    }

    public Profile updateProfile(UUID userId, UpdateProfileRequest req) {
        User user = users.findById(userId).orElseThrow(() -> ApiException.unauthorized("Account no longer exists"));
        if (req.name() != null && !req.name().isBlank()) {
            user.setName(req.name().trim());
        }
        if (req.dailyCalorieGoal() != null) {
            user.setDailyCalorieGoal(req.dailyCalorieGoal());
        }
        if (req.dailyWaterGoalMl() != null) {
            user.setDailyWaterGoalMl(req.dailyWaterGoalMl());
        }
        if (req.expiryWarningDays() != null) {
            user.setExpiryWarningDays(req.expiryWarningDays());
        }
        return profile(userId);
    }

    public void changePassword(UUID userId, ChangePasswordRequest req) {
        User user = users.findById(userId).orElseThrow(() -> ApiException.unauthorized("Account no longer exists"));
        if (!passwordEncoder.matches(req.currentPassword(), user.getPasswordHash())) {
            throw ApiException.badRequest("Current password is incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
    }

    private String issueToken(User user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("smartpantry")
                .subject(user.getId().toString())
                .issuedAt(now)
                .expiresAt(now.plus(props.jwt().ttl()))
                .claim("name", user.getName())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    static String normaliseEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
