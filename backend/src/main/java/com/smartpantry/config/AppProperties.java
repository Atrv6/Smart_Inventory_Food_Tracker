package com.smartpantry.config;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(Jwt jwt, Cors cors, Ai ai, boolean demoData) {

    public record Jwt(String secret, Duration ttl) {
        public Jwt {
            if (ttl == null) {
                ttl = Duration.ofDays(7);
            }
        }
    }

    public record Cors(List<String> allowedOrigins) {
        public Cors {
            allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
        }
    }

    public record Ai(String apiKey, String baseUrl, String model, Duration timeout) {
        public Ai {
            if (timeout == null) {
                timeout = Duration.ofSeconds(20);
            }
        }

        public boolean enabled() {
            return apiKey != null && !apiKey.isBlank();
        }
    }
}
