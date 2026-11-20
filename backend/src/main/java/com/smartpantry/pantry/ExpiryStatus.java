package com.smartpantry.pantry;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Derived on every read from the expiry date. The legacy app stored this and only recomputed it on
 * save, so items silently stayed "fresh" long after they had expired.
 */
public enum ExpiryStatus {
    FRESH, EXPIRING, EXPIRED;

    public static ExpiryStatus of(LocalDate expiry, LocalDate today, int warningDays) {
        long days = ChronoUnit.DAYS.between(today, expiry);
        if (days < 0) {
            return EXPIRED;
        }
        return days <= warningDays ? EXPIRING : FRESH;
    }
}
