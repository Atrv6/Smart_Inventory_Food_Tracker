package com.smartpantry;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = { "app.jwt.secret=test-secret-test-secret-test-secret-123",
        "app.cors.allowed-origins=http://localhost:5173", "app.ai.api-key=" })
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public abstract class ApiTestSupport {

    protected static final String TZ = "Europe/London";
    private static final AtomicInteger SEQ = new AtomicInteger();

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected JsonMapper json;

    protected record Account(String token, UUID id, String email) {
    }

    protected LocalDate today() {
        return LocalDate.now(java.time.ZoneId.of(TZ));
    }

    protected String uniqueEmail(String prefix) {
        return prefix + "-" + System.nanoTime() + "-" + SEQ.incrementAndGet() + "@example.com";
    }

    protected Account register(String name) throws Exception {
        String email = uniqueEmail(name.toLowerCase());
        String body = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(toJson(Map.of("name", name, "email", email, "password", "password123"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return new Account(JsonPath.read(body, "$.token"), UUID.fromString(JsonPath.read(body, "$.user.id")), email);
    }

    protected ResultActions doGet(Account a, String url) throws Exception {
        return mvc.perform(auth(get(url), a));
    }

    /** GET with raw (unencoded) query parameters. */
    protected ResultActions doGet(Account a, String url, String param, String value) throws Exception {
        return mvc.perform(auth(get(url).param(param, value), a));
    }

    protected ResultActions doPost(Account a, String url, Object body) throws Exception {
        return mvc.perform(withBody(auth(post(url), a), body));
    }

    protected ResultActions doPut(Account a, String url, Object body) throws Exception {
        return mvc.perform(withBody(auth(put(url), a), body));
    }

    protected ResultActions doPatch(Account a, String url, Object body) throws Exception {
        return mvc.perform(withBody(auth(patch(url), a), body));
    }

    protected ResultActions doDelete(Account a, String url) throws Exception {
        return mvc.perform(auth(delete(url), a));
    }

    protected static String body(ResultActions r) throws Exception {
        return r.andReturn().getResponse().getContentAsString();
    }

    protected static <T> T read(ResultActions r, String path) throws Exception {
        return JsonPath.read(body(r), path);
    }

    protected Map<String, Object> item(String name, double qty, String unit, String category, String location,
            LocalDate expiry) {
        return new java.util.HashMap<>(Map.of("name", name, "quantity", qty, "unit", unit, "category", category,
                "location", location, "expiryDate", expiry.toString()));
    }

    protected String createItem(Account a, String name, double qty, String unit, LocalDate expiry) throws Exception {
        return read(doPost(a, "/api/pantry", item(name, qty, unit, "OTHER", "PANTRY", expiry))
                .andExpect(status().isCreated()), "$.id");
    }

    protected String toJson(Object o) {
        return json.writeValueAsString(o);
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder b, Account a) {
        b.header("X-Time-Zone", TZ);
        return a == null ? b : b.header("Authorization", "Bearer " + a.token());
    }

    private MockHttpServletRequestBuilder withBody(MockHttpServletRequestBuilder b, Object body) {
        if (body == null) {
            return b;
        }
        return b.contentType(MediaType.APPLICATION_JSON).content(body instanceof String s ? s : toJson(body));
    }
}
