package com.splitwisepro.balance;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.RepetitionInfo;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DebtSimplifierTest {

    @Test
    void aChainOfDebtsCollapsesIntoOnePayment() {
        // A owes B and B owes C the same amount: B nets to zero and A pays C directly.
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID c = UUID.randomUUID();
        List<Transfer> transfers = DebtSimplifier.simplify(
                Map.of(a, new BigDecimal("-50.00"), b, new BigDecimal("0.00"), c, new BigDecimal("50.00")));
        assertThat(transfers).containsExactly(new Transfer(a, c, new BigDecimal("50.00")));
    }

    @RepeatedTest(50)
    void paymentsAlwaysSettleEveryoneWithFewerPaymentsThanPeople(RepetitionInfo info) {
        Random random = new Random(info.getCurrentRepetition());
        int people = 2 + random.nextInt(12);
        Map<UUID, BigDecimal> net = new HashMap<>();
        BigDecimal sum = BigDecimal.ZERO;
        for (int i = 1; i < people; i++) {
            BigDecimal amount = BigDecimal.valueOf(random.nextInt(200_001) - 100_000, 2);
            net.put(UUID.randomUUID(), amount);
            sum = sum.add(amount);
        }
        net.put(UUID.randomUUID(), sum.negate());

        List<Transfer> transfers = DebtSimplifier.simplify(net);

        assertThat(transfers).hasSizeLessThan(people);
        for (Transfer transfer : transfers) {
            assertThat(transfer.amount()).isPositive();
            net.merge(transfer.from(), transfer.amount(), BigDecimal::add);
            net.merge(transfer.to(), transfer.amount().negate(), BigDecimal::add);
        }
        assertThat(net.values()).allMatch(balance -> balance.signum() == 0);
    }
}
