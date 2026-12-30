package com.splitwisepro.settlement;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.splitwisepro.common.ApiException;
import com.splitwisepro.common.Money;
import com.splitwisepro.group.ExpenseGroup;
import com.splitwisepro.group.GroupAccess;
import com.splitwisepro.notification.NotificationService;
import com.splitwisepro.notification.NotificationType;
import com.splitwisepro.user.UserDirectory;
import com.splitwisepro.user.UserSummary;

@Service
public class SettlementService {

    public record SettlementView(UUID id, UserSummary from, UserSummary to, BigDecimal amount, String note,
            Instant createdAt, boolean deletable) {
    }

    private final SettlementRepository settlements;
    private final GroupAccess access;
    private final UserDirectory directory;
    private final NotificationService notifications;

    public SettlementService(SettlementRepository settlements, GroupAccess access, UserDirectory directory,
            NotificationService notifications) {
        this.settlements = settlements;
        this.access = access;
        this.directory = directory;
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public List<SettlementView> list(UUID groupId, UUID userId) {
        GroupAccess.Access current = access.read(groupId, userId);
        List<Settlement> found = settlements.findByGroupIdOrderByCreatedAtDesc(groupId);
        Map<UUID, UserSummary> people = directory.summaries(
                found.stream().flatMap(s -> Stream.of(s.getFromUser(), s.getToUser())).toList());
        return found.stream().map(s -> toView(s, people, current)).toList();
    }

    @Transactional
    public SettlementView record(UUID groupId, UUID userId, UUID from, UUID to, BigDecimal amount, String note) {
        GroupAccess.Access current = access.write(groupId, userId);
        if (from.equals(to)) {
            throw ApiException.badRequest("The payer and the receiver must be different people.");
        }
        if (!userId.equals(from) && !userId.equals(to)) {
            throw ApiException.forbidden("You can only record payments you made or received.");
        }
        if (!access.memberIds(groupId).containsAll(Set.of(from, to))) {
            throw ApiException.badRequest("Both people must be current group members.");
        }
        Settlement settlement = settlements.save(new Settlement(groupId, from, to, amount, note, userId));
        Map<UUID, UserSummary> people = directory.summaries(List.of(from, to));
        String money = Money.format(current.group().getCurrency(), amount);
        String message = userId.equals(from)
                ? "%s paid you %s in %s.".formatted(people.get(from).name(), money, current.group().getName())
                : "%s recorded your payment of %s in %s.".formatted(people.get(to).name(), money,
                        current.group().getName());
        notifications.send(userId.equals(from) ? to : from, groupId, NotificationType.PAYMENT_RECORDED, message);
        return toView(settlement, people, current);
    }

    @Transactional
    public void delete(UUID groupId, UUID userId, UUID settlementId) {
        GroupAccess.Access current = access.write(groupId, userId);
        Settlement settlement = settlements.findByIdAndGroupId(settlementId, groupId)
                .orElseThrow(() -> ApiException.notFound("Payment not found."));
        if (!canDelete(settlement, current)) {
            throw ApiException.forbidden("Only the person who recorded this payment, or an admin, can delete it.");
        }
        Set<UUID> involved = Set.of(settlement.getFromUser(), settlement.getToUser());
        if (!access.memberIds(groupId).containsAll(involved)) {
            throw ApiException.conflict("This payment includes someone who has left the group, so it can't be deleted.");
        }
        settlements.delete(settlement);
        ExpenseGroup group = current.group();
        String message = "%s deleted a payment of %s in %s.".formatted(directory.nameOf(userId),
                Money.format(group.getCurrency(), settlement.getAmount()), group.getName());
        involved.stream().filter(id -> !id.equals(userId))
                .forEach(id -> notifications.send(id, groupId, NotificationType.PAYMENT_DELETED, message));
    }

    private static SettlementView toView(Settlement s, Map<UUID, UserSummary> people, GroupAccess.Access viewer) {
        return new SettlementView(s.getId(), people.get(s.getFromUser()), people.get(s.getToUser()), s.getAmount(),
                s.getNote(), s.getCreatedAt(), canDelete(s, viewer));
    }

    private static boolean canDelete(Settlement settlement, GroupAccess.Access viewer) {
        return viewer.member().isAdmin() || settlement.getCreatedBy().equals(viewer.member().getUserId());
    }
}
