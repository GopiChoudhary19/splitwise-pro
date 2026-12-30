package com.splitwisepro.balance;

import java.util.Set;
import java.util.UUID;

/** Published when something in spending reports changes, naming everyone whose reports are affected. */
public record LedgerChanged(Set<UUID> userIds) {
}
