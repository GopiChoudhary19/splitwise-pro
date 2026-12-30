package com.splitwisepro.expense;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.splitwisepro.user.UserSummary;

public record ExpenseView(UUID id, UUID groupId, String groupName, String currency, String description,
        ExpenseCategory category, BigDecimal amount, UserSummary paidBy, SplitType splitType, LocalDate date,
        UserSummary createdBy, List<Share> splits, boolean editable) {

    public record Share(UserSummary user, BigDecimal amount) {
    }
}
