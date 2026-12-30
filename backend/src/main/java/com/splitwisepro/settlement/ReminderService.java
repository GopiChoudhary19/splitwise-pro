package com.splitwisepro.settlement;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.splitwisepro.balance.BalanceService;
import com.splitwisepro.balance.DebtSimplifier;
import com.splitwisepro.balance.Transfer;
import com.splitwisepro.common.ApiException;
import com.splitwisepro.common.Money;
import com.splitwisepro.group.ExpenseGroup;
import com.splitwisepro.group.GroupAccess;
import com.splitwisepro.notification.NotificationService;
import com.splitwisepro.notification.NotificationType;
import com.splitwisepro.user.UserDirectory;

/** Reminders about money still owed: one a member sends by hand, and one for everybody each week. */
@Service
public class ReminderService {

    private static final Logger log = LoggerFactory.getLogger(ReminderService.class);
    private static final Duration REMINDER_COOLDOWN = Duration.ofDays(1);

    private final GroupAccess access;
    private final BalanceService balances;
    private final UserDirectory directory;
    private final NotificationService notifications;
    private final StringRedisTemplate redis;

    public ReminderService(GroupAccess access, BalanceService balances, UserDirectory directory,
            NotificationService notifications, StringRedisTemplate redis) {
        this.access = access;
        this.balances = balances;
        this.directory = directory;
        this.notifications = notifications;
        this.redis = redis;
    }

    @Transactional
    public void remind(UUID groupId, UUID userId, UUID debtorId) {
        ExpenseGroup group = access.read(groupId, userId).group();
        Transfer debt = DebtSimplifier.simplify(balances.forGroup(groupId)).stream()
                .filter(transfer -> transfer.from().equals(debtorId) && transfer.to().equals(userId))
                .findFirst()
                .orElseThrow(() -> ApiException.badRequest("This person doesn't owe you anything in this group."));
        String key = "reminder:%s:%s:%s".formatted(groupId, debtorId, userId);
        if (!Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key, "1", REMINDER_COOLDOWN))) {
            throw ApiException.tooManyRequests("You already reminded this person today.");
        }
        notifications.send(debtorId, groupId, NotificationType.PAYMENT_REMINDER,
                "%s reminded you to pay %s in %s.".formatted(directory.nameOf(userId),
                        Money.format(group.getCurrency(), debt.amount()), group.getName()));
    }

    @Scheduled(cron = "${app.reminders.cron}")
    @Transactional
    public void sendScheduledReminders() {
        // With several servers running, only the first one to get here sends them.
        String key = "scheduled-reminders:" + LocalDate.now(ZoneOffset.UTC);
        if (!Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key, "1", REMINDER_COOLDOWN))) {
            return;
        }
        var debts = balances.allDebts();
        for (BalanceService.Debt debt : debts) {
            notifications.send(debt.userId(), debt.groupId(), NotificationType.PAYMENT_REMINDER,
                    "You still owe %s in %s.".formatted(Money.format(debt.currency(), debt.amount()),
                            debt.groupName()));
        }
        log.info("Sent {} payment reminders", debts.size());
    }
}
