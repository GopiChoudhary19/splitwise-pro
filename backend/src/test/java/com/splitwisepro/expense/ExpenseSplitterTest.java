package com.splitwisepro.expense;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.splitwisepro.common.ApiException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ExpenseSplitterTest {

    @ParameterizedTest
    @CsvSource({"100.00,3", "0.01,3", "10,4", "999999999.99,7", "1234.5,11", "50.00,1"})
    void equalSharesAddUpExactlyAndDifferByAtMostOneCent(BigDecimal amount, int people) {
        var shares = ExpenseSplitter.equal(amount, ids(people)).values();
        assertThat(shares).hasSize(people);
        assertThat(shares.stream().reduce(BigDecimal.ZERO, BigDecimal::add)).isEqualByComparingTo(amount);
        BigDecimal spread = shares.stream().max(BigDecimal::compareTo).orElseThrow()
                .subtract(shares.stream().min(BigDecimal::compareTo).orElseThrow());
        assertThat(spread).isLessThanOrEqualTo(new BigDecimal("0.01"));
    }

    @Test
    void exactSharesMustMatchTheTotal() {
        List<UUID> two = ids(2);
        assertThat(ExpenseSplitter.exact(new BigDecimal("10"), two,
                List.of(new BigDecimal("7.50"), new BigDecimal("2.5")))).hasSize(2);
        assertThatThrownBy(() -> ExpenseSplitter.exact(new BigDecimal("10"), two,
                List.of(new BigDecimal("7.50"), new BigDecimal("2.49"))))
                .isInstanceOf(ApiException.class).hasMessageContaining("9.99");
    }

    @Test
    void rejectsTheSamePersonTwice() {
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> ExpenseSplitter.equal(BigDecimal.TEN, List.of(id, id)))
                .isInstanceOf(ApiException.class);
    }

    private static List<UUID> ids(int count) {
        return Stream.generate(UUID::randomUUID).limit(count).toList();
    }
}
