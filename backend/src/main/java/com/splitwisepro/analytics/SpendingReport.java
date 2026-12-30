package com.splitwisepro.analytics;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * One user's spending in one currency. "Spent" is the user's own share of expenses; "paid" is what they paid up front,
 * including for others.
 */
public record SpendingReport(String currency, List<String> currencies, String month, List<Month> months,
        List<Category> categories, List<Group> groups) {

    SpendingReport withCurrencies(List<String> currencies) {
        return new SpendingReport(currency, currencies, month, months, categories, groups);
    }

    /** month is formatted as yyyy-MM */
    public record Month(String month, BigDecimal spent, BigDecimal paid) {
    }

    public record Category(String category, BigDecimal spent) {
    }

    public record Group(UUID groupId, String name, BigDecimal spent) {
    }
}
