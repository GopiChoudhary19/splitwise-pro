package com.splitwisepro.balance;

import java.util.Set;
import java.util.UUID;

/** Published when expenses change, naming everyone whose spending figures are affected. */
public record LedgerChanged(Set<UUID> userIds) {
}
