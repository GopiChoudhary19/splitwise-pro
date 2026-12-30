package com.splitwisepro.balance;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.UUID;

/**
 * Turns net balances into a short list of payments that settles everyone. The biggest debtor always pays the biggest
 * creditor, which clears at least one person per payment: n people never need more than n - 1 payments.
 */
public final class DebtSimplifier {

    private record Entry(UUID userId, BigDecimal amount) {
    }

    private DebtSimplifier() {
    }

    public static List<Transfer> simplify(Map<UUID, BigDecimal> netBalances) {
        // Ties are broken by id so the same balances always give the same payments.
        Comparator<Entry> largestFirst = Comparator.comparing(Entry::amount).reversed().thenComparing(Entry::userId);
        PriorityQueue<Entry> creditors = new PriorityQueue<>(largestFirst);
        PriorityQueue<Entry> debtors = new PriorityQueue<>(largestFirst);
        netBalances.forEach((userId, net) -> {
            if (net.signum() > 0) {
                creditors.add(new Entry(userId, net));
            } else if (net.signum() < 0) {
                debtors.add(new Entry(userId, net.negate()));
            }
        });

        List<Transfer> transfers = new ArrayList<>();
        while (!creditors.isEmpty() && !debtors.isEmpty()) {
            Entry creditor = creditors.poll();
            Entry debtor = debtors.poll();
            BigDecimal paid = creditor.amount().min(debtor.amount());
            transfers.add(new Transfer(debtor.userId(), creditor.userId(), paid));
            if (creditor.amount().compareTo(paid) > 0) {
                creditors.add(new Entry(creditor.userId(), creditor.amount().subtract(paid)));
            }
            if (debtor.amount().compareTo(paid) > 0) {
                debtors.add(new Entry(debtor.userId(), debtor.amount().subtract(paid)));
            }
        }
        return transfers;
    }
}
