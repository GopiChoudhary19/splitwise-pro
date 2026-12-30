package com.splitwisepro.expense;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;

import com.splitwisepro.common.ApiException;

/** Works out each person's share. The shares always add up to exactly the expense amount. */
public final class ExpenseSplitter {

    private ExpenseSplitter() {
    }

    /**
     * Splits evenly. When the amount doesn't divide evenly, the leftover cents go one each to the first people in id
     * order, so 100.00 between three is 33.34 + 33.33 + 33.33.
     */
    public static Map<UUID, BigDecimal> equal(BigDecimal amount, List<UUID> participants) {
        requireDistinct(participants);
        long cents = amount.movePointRight(2).longValueExact();
        long share = cents / participants.size();
        long leftover = cents % participants.size();
        Map<UUID, BigDecimal> shares = new LinkedHashMap<>();
        for (UUID participant : new TreeSet<>(participants)) {
            shares.put(participant, BigDecimal.valueOf(leftover > 0 ? share + 1 : share, 2));
            leftover--;
        }
        return shares;
    }

    public static Map<UUID, BigDecimal> exact(BigDecimal amount, List<UUID> participants, List<BigDecimal> amounts) {
        requireDistinct(participants);
        Map<UUID, BigDecimal> shares = new TreeMap<>();
        BigDecimal total = BigDecimal.ZERO;
        for (int i = 0; i < participants.size(); i++) {
            BigDecimal share = amounts.get(i);
            if (share == null) {
                throw ApiException.badRequest("Enter an amount for everyone included in the split.");
            }
            shares.put(participants.get(i), share);
            total = total.add(share);
        }
        if (total.compareTo(amount) != 0) {
            throw ApiException.badRequest("The shares add up to %s, but the expense is %s."
                    .formatted(total.setScale(2).toPlainString(), amount.setScale(2).toPlainString()));
        }
        return shares;
    }

    private static void requireDistinct(List<UUID> participants) {
        if (new TreeSet<>(participants).size() != participants.size()) {
            throw ApiException.badRequest("Each person can only appear once in a split.");
        }
    }
}
