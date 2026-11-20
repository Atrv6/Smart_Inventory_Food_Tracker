package com.smartpantry.ai;

import java.net.http.HttpClient;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import com.smartpantry.config.AppProperties;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Minimal client for any OpenAI-compatible chat-completions endpoint (Groq by default).
 * Every call is best-effort: failures return {@link Optional#empty()} and callers fall back to
 * {@link FoodKnowledge}, so the app works fully without a key.
 */
@Component
public class LlmClient {

    private static final Logger log = LoggerFactory.getLogger(LlmClient.class);

    private final AppProperties.Ai props;
    private final RestClient http;
    private final JsonMapper json;

    public LlmClient(AppProperties appProps, JsonMapper json) {
        this.props = appProps.ai();
        this.json = json;
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(props.timeout()).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(props.timeout());
        this.http = RestClient.builder()
                .baseUrl(props.baseUrl() == null ? "https://api.groq.com/openai/v1" : props.baseUrl())
                .requestFactory(factory)
                .build();
    }

    public boolean enabled() {
        return props.enabled();
    }

    public String model() {
        return props.model();
    }

    /** Asks the model for a JSON object. Returns empty if disabled, on error, or on unparseable output. */
    public Optional<JsonNode> completeJson(String system, String user, int maxTokens, double temperature) {
        if (!enabled()) {
            return Optional.empty();
        }
        try {
            Map<String, Object> body = Map.of(
                    "model", props.model(),
                    "messages", List.of(
                            Map.of("role", "system", "content", system + " Respond with a single JSON object only."),
                            Map.of("role", "user", "content", user)),
                    "max_tokens", maxTokens,
                    "temperature", temperature,
                    "response_format", Map.of("type", "json_object"));
            JsonNode response = http.post()
                    .uri("/chat/completions")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + props.apiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
            if (response == null) {
                return Optional.empty();
            }
            String content = response.path("choices").path(0).path("message").path("content").asString("");
            return parseLenient(content);
        } catch (Exception e) {
            log.warn("LLM request failed, using built-in fallback: {}", e.getMessage());
            return Optional.empty();
        }
    }

    Optional<JsonNode> parseLenient(String content) {
        if (content == null || content.isBlank()) {
            return Optional.empty();
        }
        String text = content.replaceAll("(?s)```(?:json)?", "").trim();
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return Optional.empty();
        }
        try {
            return Optional.of(json.readTree(text.substring(start, end + 1)));
        } catch (Exception e) {
            log.warn("LLM returned invalid JSON: {}", e.getMessage());
            return Optional.empty();
        }
    }
}
