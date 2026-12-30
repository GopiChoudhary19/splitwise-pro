package com.splitwisepro.group;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.splitwisepro.balance.BalanceService;
import com.splitwisepro.balance.DebtSimplifier;
import com.splitwisepro.balance.LedgerChanged;
import com.splitwisepro.common.ApiException;
import com.splitwisepro.group.GroupViews.Debt;
import com.splitwisepro.group.GroupViews.GroupDetail;
import com.splitwisepro.group.GroupViews.GroupListItem;
import com.splitwisepro.group.GroupViews.Member;
import com.splitwisepro.notification.NotificationService;
import com.splitwisepro.notification.NotificationType;
import com.splitwisepro.user.User;
import com.splitwisepro.user.UserRepository;
import com.splitwisepro.user.UserSummary;

@Service
public class GroupService {

    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private final ExpenseGroupRepository groups;
    private final GroupMemberRepository members;
    private final GroupAccess access;
    private final BalanceService balances;
    private final UserRepository users;
    private final NotificationService notifications;
    private final ApplicationEventPublisher events;

    public GroupService(ExpenseGroupRepository groups, GroupMemberRepository members, GroupAccess access,
            BalanceService balances, UserRepository users, NotificationService notifications,
            ApplicationEventPublisher events) {
        this.groups = groups;
        this.members = members;
        this.access = access;
        this.balances = balances;
        this.users = users;
        this.notifications = notifications;
        this.events = events;
    }

    @Transactional
    public UUID create(UUID userId, String name, String description, SupportedCurrency currency) {
        ExpenseGroup group = groups.save(new ExpenseGroup(name, description, currency, userId));
        members.save(new GroupMember(group.getId(), userId, GroupMember.Role.ADMIN));
        return group.getId();
    }

    @Transactional
    public void update(UUID groupId, UUID userId, String name, String description) {
        GroupAccess.Access current = access.write(groupId, userId);
        requireAdmin(current.member());
        current.group().rename(name, description);
        events.publishEvent(new LedgerChanged(access.memberIds(groupId)));
    }

    @Transactional(readOnly = true)
    public List<GroupListItem> list(UUID userId) {
        List<UUID> groupIds = members.findByUserId(userId).stream().map(GroupMember::getGroupId).toList();
        Map<UUID, Long> memberCounts = members.findByGroupIdIn(groupIds).stream()
                .collect(Collectors.groupingBy(GroupMember::getGroupId, Collectors.counting()));
        Map<UUID, BigDecimal> myBalances = balances.forUser(userId);
        return groups.findAllById(groupIds).stream()
                .sorted(Comparator.comparing(ExpenseGroup::getCreatedAt).reversed())
                .map(group -> new GroupListItem(group.getId(), group.getName(), group.getDescription(),
                        group.getCurrency(), memberCounts.get(group.getId()).intValue(),
                        myBalances.getOrDefault(group.getId(), ZERO)))
                .toList();
    }

    @Transactional(readOnly = true)
    public GroupDetail detail(UUID groupId, UUID userId) {
        GroupAccess.Access current = access.read(groupId, userId);
        List<GroupMember> groupMembers = members.findByGroupIdOrderByJoinedAt(groupId);
        Map<UUID, User> people = users.findAllById(groupMembers.stream().map(GroupMember::getUserId).toList()).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        Map<UUID, BigDecimal> net = balances.forGroup(groupId);

        List<Member> memberViews = groupMembers.stream().map(member -> {
            User user = people.get(member.getUserId());
            return new Member(user.getId(), user.getName(), user.getEmail(), member.getRole(),
                    net.getOrDefault(user.getId(), ZERO));
        }).toList();
        // Former members always have a zero balance, so every id here is a current member.
        List<Debt> debts = DebtSimplifier.simplify(net).stream()
                .map(transfer -> new Debt(UserSummary.of(people.get(transfer.from())),
                        UserSummary.of(people.get(transfer.to())), transfer.amount()))
                .toList();
        ExpenseGroup group = current.group();
        return new GroupDetail(group.getId(), group.getName(), group.getDescription(), group.getCurrency(),
                group.getCreatedAt(), current.member().getRole(), memberViews, debts);
    }

    /** Leaving (memberId is the caller) or being removed by an admin. Only possible with a settled balance. */
    @Transactional
    public void removeMember(UUID groupId, UUID userId, UUID memberId) {
        GroupAccess.Access current = access.write(groupId, userId);
        boolean leaving = userId.equals(memberId);
        if (!leaving) {
            requireAdmin(current.member());
        }
        GroupMember target = members.findByGroupIdAndUserId(groupId, memberId)
                .orElseThrow(() -> ApiException.notFound("That person is not in this group."));
        if (balances.forGroup(groupId).getOrDefault(memberId, ZERO).signum() != 0) {
            throw ApiException.conflict(leaving
                    ? "Settle your balance before leaving the group."
                    : "This member still has an open balance. Settle it before removing them.");
        }
        members.delete(target);
        members.flush();
        if (leaving) {
            keepAnAdmin(groupId);
        } else {
            notifications.send(memberId, null, NotificationType.MEMBER_REMOVED,
                    "You were removed from %s.".formatted(current.group().getName()));
        }
    }

    private void keepAnAdmin(UUID groupId) {
        List<GroupMember> remaining = members.findByGroupIdOrderByJoinedAt(groupId);
        if (!remaining.isEmpty() && remaining.stream().noneMatch(GroupMember::isAdmin)) {
            remaining.getFirst().promoteToAdmin();
        }
    }

    private static void requireAdmin(GroupMember member) {
        if (!member.isAdmin()) {
            throw ApiException.forbidden("Only a group admin can do this.");
        }
    }
}
