package com.splitwisepro.balance;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * Net balances: positive means the group owes the user, negative means the user owes the group. They are always
 * calculated from the expenses and settlements themselves, never stored, so they can't drift out of step.
 */
@Service
public class BalanceService {

    public record Debt(UUID groupId, String groupName, String currency, UUID userId, BigDecimal amount) {
    }

    private static final String LEDGER = """
            SELECT group_id, paid_by AS user_id, amount FROM expenses
            UNION ALL
            SELECT e.group_id, s.user_id, -s.amount FROM expense_splits s JOIN expenses e ON e.id = s.expense_id
            UNION ALL
            SELECT group_id, from_user, amount FROM settlements
            UNION ALL
            SELECT group_id, to_user, -amount FROM settlements
            """;

    private final JdbcClient jdbc;

    public BalanceService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Net balance of everyone who ever took part in the group. */
    public Map<UUID, BigDecimal> forGroup(UUID groupId) {
        return toMap("SELECT user_id AS id, SUM(amount) AS net FROM (" + LEDGER
                + ") ledger WHERE group_id = :id GROUP BY user_id", groupId);
    }

    /** The user's own net balance in each group. */
    public Map<UUID, BigDecimal> forUser(UUID userId) {
        return toMap("SELECT group_id AS id, SUM(amount) AS net FROM (" + LEDGER
                + ") ledger WHERE user_id = :id GROUP BY group_id", userId);
    }

    /** Everyone who currently owes money, in any group. */
    public List<Debt> allDebts() {
        return jdbc.sql("SELECT g.id AS group_id, g.name AS group_name, g.currency, l.user_id, -SUM(l.amount) AS amount"
                        + " FROM (" + LEDGER + ") l JOIN expense_groups g ON g.id = l.group_id"
                        + " GROUP BY g.id, g.name, g.currency, l.user_id HAVING SUM(l.amount) < 0")
                .query(Debt.class).list();
    }

    private Map<UUID, BigDecimal> toMap(String sql, UUID id) {
        Map<UUID, BigDecimal> result = new HashMap<>();
        jdbc.sql(sql).param("id", id).query(row -> {
            result.put(row.getObject("id", UUID.class), row.getBigDecimal("net"));
        });
        return result;
    }
}
