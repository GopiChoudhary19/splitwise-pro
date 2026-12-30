package com.splitwisepro.balance;

import java.math.BigDecimal;
import java.util.UUID;

/** "from" owes "to" this amount. */
public record Transfer(UUID from, UUID to, BigDecimal amount) {
}
