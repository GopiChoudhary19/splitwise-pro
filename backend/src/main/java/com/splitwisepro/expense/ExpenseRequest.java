package com.splitwisepro.expense;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record ExpenseRequest(
        @NotBlank(message = "Enter a description")
        @Size(max = 120, message = "Use at most 120 characters") String description,
        @NotNull(message = "Choose a category") ExpenseCategory category,
        @NotNull(message = "Enter an amount") @Positive(message = "The amount must be more than zero")
        @Digits(integer = 9, fraction = 2, message = "Use at most 9 digits and 2 decimals") BigDecimal amount,
        @NotNull(message = "Choose who paid") UUID paidBy,
        @NotNull(message = "Choose how to split") SplitType splitType,
        @NotNull(message = "Choose a date") LocalDate date,
        @NotEmpty(message = "Include at least one person")
        @Size(max = 100, message = "Include at most 100 people") List<@Valid @NotNull Share> splits) {

    /** The amount is only used when splitType is EXACT. */
    public record Share(
            @NotNull(message = "Choose a person") UUID userId,
            @PositiveOrZero(message = "A share can't be negative")
            @Digits(integer = 9, fraction = 2, message = "Use at most 9 digits and 2 decimals") BigDecimal amount) {
    }
}
