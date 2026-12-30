package com.splitwisepro.common;

import java.math.BigDecimal;

public final class Money {

    private Money() {
    }

    public static String format(String currency, BigDecimal amount) {
        return "%s %,.2f".formatted(currency, amount);
    }
}
