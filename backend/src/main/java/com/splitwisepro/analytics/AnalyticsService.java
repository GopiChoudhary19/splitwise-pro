package com.splitwisepro.analytics;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.splitwisepro.analytics.SpendingReport.Category;
import com.splitwisepro.analytics.SpendingReport.Group;
import com.splitwisepro.analytics.SpendingReport.Month;

@Service
public class AnalyticsService {

    private static final int MONTHS_SHOWN = 6;
    private static final String DEFAULT_CURRENCY = "INR";

    private static final String MY_SHARES = """
             FROM expense_splits s
             JOIN expenses e ON e.id = s.expense_id
             JOIN expense_groups g ON g.id = e.group_id
            WHERE s.user_id = :userId AND g.currency = :currency AND s.amount > 0
              AND e.expense_date >= :from AND e.expense_date < :until
            """;

    private final JdbcClient jdbc;
    private final ReportCache cache;

    public AnalyticsService(JdbcClient jdbc, ReportCache cache) {
        this.jdbc = jdbc;
        this.cache = cache;
    }

    /** The six months up to and including the given one, with a breakdown of that month. */
    @Transactional(readOnly = true)
    public SpendingReport report(UUID userId, String requestedCurrency, YearMonth month) {
        List<String> currencies = currencies(userId);
        String currency = currencies.contains(requestedCurrency) ? requestedCurrency
                : currencies.isEmpty() ? DEFAULT_CURRENCY : currencies.getFirst();
        return cache.get(userId, currency + ":" + month,
                () -> new SpendingReport(currency, currencies, month.toString(), months(userId, currency, month),
                        categories(userId, currency, month), groups(userId, currency, month)))
                // Joining a group can add a currency without changing any spending, so this list is never cached.
                .withCurrencies(currencies);
    }

    /** Currencies of the user's groups and past expenses, most used first. */
    private List<String> currencies(UUID userId) {
        return jdbc.sql("""
                SELECT currency FROM (
                    SELECT g.currency, 1 AS uses FROM expense_splits s
                      JOIN expenses e ON e.id = s.expense_id JOIN expense_groups g ON g.id = e.group_id
                     WHERE s.user_id = :userId
                    UNION ALL
                    SELECT g.currency, 0 FROM group_members m JOIN expense_groups g ON g.id = m.group_id
                     WHERE m.user_id = :userId
                ) used GROUP BY currency ORDER BY SUM(uses) DESC, currency""")
                .param("userId", userId).query(String.class).list();
    }

    private List<Month> months(UUID userId, String currency, YearMonth last) {
        YearMonth first = last.minusMonths(MONTHS_SHOWN - 1);
        Map<YearMonth, BigDecimal> spent = byMonth("SELECT date_trunc('month', e.expense_date)::date AS month,"
                + " SUM(s.amount) AS total" + MY_SHARES + " GROUP BY 1", userId, currency, first, last);
        Map<YearMonth, BigDecimal> paid = byMonth("""
                SELECT date_trunc('month', e.expense_date)::date AS month, SUM(e.amount) AS total
                  FROM expenses e JOIN expense_groups g ON g.id = e.group_id
                 WHERE e.paid_by = :userId AND g.currency = :currency
                   AND e.expense_date >= :from AND e.expense_date < :until
                 GROUP BY 1""", userId, currency, first, last);
        List<Month> months = new ArrayList<>();
        for (YearMonth month = first; !month.isAfter(last); month = month.plusMonths(1)) {
            months.add(new Month(month.toString(), spent.getOrDefault(month, BigDecimal.ZERO),
                    paid.getOrDefault(month, BigDecimal.ZERO)));
        }
        return months;
    }

    private Map<YearMonth, BigDecimal> byMonth(String sql, UUID userId, String currency, YearMonth first,
            YearMonth last) {
        Map<YearMonth, BigDecimal> totals = new HashMap<>();
        query(sql, userId, currency, first, last).query(row -> {
            totals.put(YearMonth.from(row.getObject("month", LocalDate.class)), row.getBigDecimal("total"));
        });
        return totals;
    }

    private List<Category> categories(UUID userId, String currency, YearMonth month) {
        return query("SELECT e.category, SUM(s.amount) AS spent" + MY_SHARES
                + " GROUP BY e.category ORDER BY spent DESC, e.category", userId, currency, month, month)
                .query(Category.class).list();
    }

    private List<Group> groups(UUID userId, String currency, YearMonth month) {
        return query("SELECT g.id AS group_id, g.name, SUM(s.amount) AS spent" + MY_SHARES
                + " GROUP BY g.id, g.name ORDER BY spent DESC, g.name", userId, currency, month, month)
                .query(Group.class).list();
    }

    private JdbcClient.StatementSpec query(String sql, UUID userId, String currency, YearMonth first, YearMonth last) {
        return jdbc.sql(sql).param("userId", userId).param("currency", currency)
                .param("from", first.atDay(1)).param("until", last.plusMonths(1).atDay(1));
    }
}
