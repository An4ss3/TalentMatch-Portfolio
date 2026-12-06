package com.talentmatch.common.web;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;

/** Small helpers for building search predicates. */
public final class Specs {

    private Specs() {
    }

    public static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    /** Case-insensitive "contains" on any of the given fields; LIKE wildcards in the keyword are escaped. */
    @SafeVarargs
    public static Predicate containsAny(CriteriaBuilder cb, String keyword, Expression<String>... fields) {
        String escaped = keyword.trim().toLowerCase()
            .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_").replace("[", "\\[");
        String pattern = "%" + escaped + "%";
        return cb.or(Arrays.stream(fields).map(f -> cb.like(cb.lower(f), pattern, '\\')).toArray(Predicate[]::new));
    }

    /** Start of the given day (UTC). */
    public static Instant startOfDay(LocalDate date) {
        return date.atStartOfDay().toInstant(ZoneOffset.UTC);
    }

    /** Start of the day after the given day (UTC), for exclusive upper bounds. */
    public static Instant endOfDay(LocalDate date) {
        return startOfDay(date.plusDays(1));
    }
}