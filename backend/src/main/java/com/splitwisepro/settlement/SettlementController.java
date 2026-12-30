package com.splitwisepro.settlement;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.splitwisepro.common.CurrentUserId;
import com.splitwisepro.settlement.SettlementService.SettlementView;

@RestController
@RequestMapping("/api/groups/{groupId}")
public class SettlementController {

    public record SettlementRequest(
            @NotNull(message = "Choose who paid") UUID from,
            @NotNull(message = "Choose who received the money") UUID to,
            @NotNull(message = "Enter an amount") @Positive(message = "The amount must be more than zero")
            @Digits(integer = 9, fraction = 2, message = "Use at most 9 digits and 2 decimals") BigDecimal amount,
            @Size(max = 255, message = "Use at most 255 characters") String note) {
    }

    public record ReminderRequest(@NotNull(message = "Choose who to remind") UUID userId) {
    }

    private final SettlementService settlements;
    private final ReminderService reminders;

    public SettlementController(SettlementService settlements, ReminderService reminders) {
        this.settlements = settlements;
        this.reminders = reminders;
    }

    @GetMapping("/settlements")
    List<SettlementView> list(@CurrentUserId UUID userId, @PathVariable UUID groupId) {
        return settlements.list(groupId, userId);
    }

    @PostMapping("/settlements")
    @ResponseStatus(HttpStatus.CREATED)
    SettlementView record(@CurrentUserId UUID userId, @PathVariable UUID groupId,
            @Valid @RequestBody SettlementRequest request) {
        return settlements.record(groupId, userId, request.from(), request.to(), request.amount(), request.note());
    }

    @DeleteMapping("/settlements/{settlementId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@CurrentUserId UUID userId, @PathVariable UUID groupId, @PathVariable UUID settlementId) {
        settlements.delete(groupId, userId, settlementId);
    }

    @PostMapping("/reminders")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remind(@CurrentUserId UUID userId, @PathVariable UUID groupId, @Valid @RequestBody ReminderRequest request) {
        reminders.remind(groupId, userId, request.userId());
    }
}
