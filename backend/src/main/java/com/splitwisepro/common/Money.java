package com.splitwisepro.common;

import java.math.BigDecimal;
import java.util.Locale;

public final class Money {

    private Money() {
    }

    public static String format(String currency, BigDecimal amount) {
        return String.format(Locale.ENGLISH, "%s %,.2f", currency, amount);
    }
}
