package com.splitwisepro.expense;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.splitwisepro.common.CurrentUserId;
import com.splitwisepro.common.PageView;

@RestController
public class ExpenseController {

    private final ExpenseService expenses;

    public ExpenseController(ExpenseService expenses) {
        this.expenses = expenses;
    }

    @GetMapping("/api/expenses")
    PageView<ExpenseView> search(@CurrentUserId UUID userId,
            @RequestParam(required = false) UUID groupId,
            @RequestParam(required = false) ExpenseCategory category,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page) {
        return expenses.search(userId, new ExpenseService.Filter(groupId, category, from, to, q), page);
    }

    @PostMapping("/api/groups/{groupId}/expenses")
    @ResponseStatus(HttpStatus.CREATED)
    ExpenseView add(@CurrentUserId UUID userId, @PathVariable UUID groupId,
            @Valid @RequestBody ExpenseRequest request) {
        return expenses.add(groupId, userId, request);
    }

    @PutMapping("/api/groups/{groupId}/expenses/{expenseId}")
    ExpenseView update(@CurrentUserId UUID userId, @PathVariable UUID groupId, @PathVariable UUID expenseId,
            @Valid @RequestBody ExpenseRequest request) {
        return expenses.update(groupId, userId, expenseId, request);
    }

    @DeleteMapping("/api/groups/{groupId}/expenses/{expenseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@CurrentUserId UUID userId, @PathVariable UUID groupId, @PathVariable UUID expenseId) {
        expenses.delete(groupId, userId, expenseId);
    }
}
