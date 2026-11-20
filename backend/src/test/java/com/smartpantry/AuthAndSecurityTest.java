package com.smartpantry;

import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class AuthAndSecurityTest extends ApiTestSupport {

    private org.springframework.test.web.servlet.ResultActions registerRaw(String name, String email, String pw)
            throws Exception {
        return mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(toJson(Map.of("name", name, "email", email, "password", pw))));
    }

    @Test
    void registerCreatesPersonalHouseholdSoNewUsersAreNeverBlocked() throws Exception {
        Account a = register("Nina");
        doGet(a, "/api/me").andExpect(status().isOk())
                .andExpect(jsonPath("$.household.name").value("Nina's Household"))
                .andExpect(jsonPath("$.household.role").value("OWNER"));
        // legacy app returned 400 "must be part of a family" here
        doGet(a, "/api/pantry").andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        doGet(a, "/api/shopping").andExpect(status().isOk());
    }

    @Test
    void emailIsCaseInsensitiveForLoginAndDuplicates() throws Exception {
        String email = uniqueEmail("case");
        registerRaw("Case", email, "password123").andExpect(status().isCreated());
        registerRaw("Dup", email.toUpperCase(), "password123").andExpect(status().isConflict());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(toJson(Map.of("email", "  " + email.toUpperCase() + " ", "password", "password123"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.token", notNullValue()));
    }

    @Test
    void validationErrorsAre400WithFieldDetails() throws Exception {
        registerRaw("Short", uniqueEmail("short"), "123").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasKey("password")));
        registerRaw("Bad", "not-an-email", "password123").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasKey("email")));
        // legacy regex rejected TLDs longer than 3 letters
        registerRaw("Tld", "someone-" + System.nanoTime() + "@example.travel", "password123")
                .andExpect(status().isCreated());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void wrongPasswordAndUnknownUserGiveTheSame401() throws Exception {
        Account a = register("Pw");
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(toJson(Map.of("email", a.email(), "password", "wrong-password"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Incorrect email or password"));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(toJson(Map.of("email", "nobody@example.com", "password", "wrong-password"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Incorrect email or password"));
    }

    @Test
    void protectedEndpointsRequireAValidToken() throws Exception {
        for (String url : new String[] { "/api/pantry", "/api/me", "/api/dashboard", "/api/households",
                "/api/waste/analytics" }) {
            mvc.perform(get(url)).andExpect(status().isUnauthorized());
        }
        mvc.perform(get("/api/pantry").header("Authorization", "Bearer forged.token.value"))
                .andExpect(status().isUnauthorized());
        // legacy debug/seed endpoints are gone (and would require auth anyway)
        mvc.perform(get("/api/test/users")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/seed")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void corsOnlyAllowsConfiguredOrigins() throws Exception {
        mvc.perform(options("/api/pantry").header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
        // legacy CORS allowed any origin containing "localhost" or "vercel.app"
        mvc.perform(options("/api/pantry").header("Origin", "https://evil-localhost.attacker.com")
                .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
        mvc.perform(options("/api/pantry").header("Origin", "https://phish.vercel.app")
                .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }

    @Test
    void profileAndPasswordCanBeUpdated() throws Exception {
        Account a = register("Prof");
        doPatch(a, "/api/me", Map.of("name", "Prof X", "dailyCalorieGoal", 1800, "expiryWarningDays", 5))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Prof X"))
                .andExpect(jsonPath("$.dailyCalorieGoal").value(1800))
                .andExpect(jsonPath("$.expiryWarningDays").value(5));
        doPatch(a, "/api/me", Map.of("dailyCalorieGoal", 5)).andExpect(status().isBadRequest());
        doPost(a, "/api/me/password", Map.of("currentPassword", "nope-nope", "newPassword", "newpassword1"))
                .andExpect(status().isBadRequest());
        doPost(a, "/api/me/password", Map.of("currentPassword", "password123", "newPassword", "newpassword1"))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(toJson(Map.of("email", a.email(), "password", "newpassword1"))))
                .andExpect(status().isOk());
    }
}
