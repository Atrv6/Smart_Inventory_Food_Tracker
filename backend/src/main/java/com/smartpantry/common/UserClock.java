package com.smartpantry.common;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Resolves "today" in the caller's time zone. The frontend sends its IANA zone in the
 * {@code X-Time-Zone} header so that "expires today" means the user's today, not the server's.
 */
@Component
public class UserClock {

    public static final String HEADER = "X-Time-Zone";

    public ZoneId zone() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            String header = attrs.getRequest().getHeader(HEADER);
            if (header != null && !header.isBlank()) {
                try {
                    return ZoneId.of(header.trim());
                } catch (DateTimeException ignored) {
                    // fall through to the server zone
                }
            }
        }
        return ZoneId.systemDefault();
    }

    public LocalDate today() {
        return LocalDate.now(zone());
    }
}
