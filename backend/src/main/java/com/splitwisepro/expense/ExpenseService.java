package com.splitwisepro.expense;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.splitwisepro.balance.LedgerChanged;
import com.splitwisepro.common.ApiException;
import com.splitwisepro.common.Money;
import com.splitwisepro.common.PageView;
import com.splitwisepro.group.ExpenseGroup;
import com.splitwisepro.group.ExpenseGroupRepository;
import com.splitwisepro.group.GroupAccess;
import com.splitwisepro.group.GroupMember;
import com.splitwisepro.group.GroupMemberRepository;
import com.splitwisepro.notification.NotificationService;
import com.splitwisepro.notification.NotificationType;
import com.splitwisepro.user.UserDirectory;
import com.splitwisepro.user.UserSummary;

@Service
public class ExpenseService {

    public record Filter(UUID groupId, ExpenseCategory category, LocalDate from, LocalDate to, String text) {
    }

    private static final int PAGE_SIZE = 20;
    private static final LocalDate EARLIEST_DATE = LocalDate.of(2000, 1, 1);

    private final ExpenseRepository expenses;
    private final GroupAccess access;
    private final ExpenseGroupRepository groups;
    private final GroupMemberRepository members;
    private final UserDirectory directory;
    private final NotificationService notifications;
    private final ApplicationEventPublisher events;

    public ExpenseService(ExpenseRepository expenses, GroupAccess access, ExpenseGroupRepository groups,
            GroupMemberRepository members, UserDirectory directory, NotificationService notifications,
            ApplicationEventPublisher events) {
        this.expenses = expenses;
        this.access = access;
        this.groups = groups;
        this.members = members;
        this.directory = directory;
        this.notifications = notifications;
        this.events = events;
    }

    @Transactional
    public ExpenseView add(UUID groupId, UUID userId, ExpenseRequest request) {
        GroupAccess.Access current = access.write(groupId, userId);
        Expense expense = expenses.save(new Expense(groupId, userId, validate(groupId, request)));
        publish(expense, expense.involvedUserIds(), current.group(), userId, NotificationType.EXPENSE_ADDED, "added");
        return toViews(List.of(expense), userId).getFirst();
    }

    @Transactional
    public ExpenseView update(UUID groupId, UUID userId, UUID expenseId, ExpenseRequest request) {
        GroupAccess.Access current = access.write(groupId, userId);
        Expense expense = findEditable(current, expenseId);
        Set<UUID> affected = new HashSet<>(expense.involvedUserIds());
        expense.update(validate(groupId, request));
        affected.addAll(expense.involvedUserIds());
        publish(expense, affected, current.group(), userId, NotificationType.EXPENSE_UPDATED, "updated");
        return toViews(List.of(expense), userId).getFirst();
    }

    @Transactional
    public void delete(UUID groupId, UUID userId, UUID expenseId) {
        GroupAccess.Access current = access.write(groupId, userId);
        Expense expense = findEditable(current, expenseId);
        publish(expense, expense.involvedUserIds(), current.group(), userId, NotificationType.EXPENSE_DELETED,
                "deleted");
        expenses.delete(expense);
    }

    /** Expenses from every group the user belongs to, newest first. */
    @Transactional(readOnly = true)
    public PageView<ExpenseView> search(UUID userId, Filter filter, int page) {
        Set<UUID> groupIds = members.findByUserId(userId).stream()
                .map(GroupMember::getGroupId)
                .filter(id -> filter.groupId() == null || filter.groupId().equals(id))
                .collect(Collectors.toSet());
        if (groupIds.isEmpty()) {
            return new PageView<>(List.of(), 0, 0, 0);
        }
        Sort newestFirst = Sort.by(Sort.Direction.DESC, "expenseDate", "createdAt", "id");
        PageRequest wanted = PageRequest.of(Math.max(page, 0), PAGE_SIZE, newestFirst);
        Page<Expense> found = expenses.findAll(matching(groupIds, filter), wanted);
        if (found.isEmpty() && found.getTotalPages() > 0) {
            // The page is gone, for example because its last expense was just deleted: show the last one there is.
            found = expenses.findAll(matching(groupIds, filter), wanted.withPage(found.getTotalPages() - 1));
        }
        return new PageView<>(toViews(found.getContent(), userId), found.getNumber(), found.getTotalPages(),
                found.getTotalElements());
    }

    private static Specification<Expense> matching(Set<UUID> groupIds, Filter filter) {
        List<Specification<Expense>> conditions = new ArrayList<>();
        conditions.add((root, query, cb) -> root.get("groupId").in(groupIds));
        if (filter.category() != null) {
            conditions.add((root, query, cb) -> cb.equal(root.get("category"), filter.category()));
        }
        if (filter.from() != null) {
            conditions.add((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("expenseDate"), filter.from()));
        }
        if (filter.to() != null) {
            conditions.add((root, query, cb) -> cb.lessThanOrEqualTo(root.get("expenseDate"), filter.to()));
        }
        if (filter.text() != null && !filter.text().isBlank()) {
            String literal = filter.text().strip().toLowerCase(Locale.ROOT)
                    .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
            conditions.add((root, query, cb) ->
                    cb.like(cb.lower(root.get("description")), "%" + literal + "%", '\\'));
        }
        return Specification.allOf(conditions);
    }

    private Expense.Details validate(UUID groupId, ExpenseRequest request) {
        // One day of slack, because the user's calendar may already be ahead of UTC.
        LocalDate latestDate = LocalDate.now(ZoneOffset.UTC).plusDays(1);
        if (request.date().isAfter(latestDate) || request.date().isBefore(EARLIEST_DATE)) {
            throw ApiException.badRequest("Choose a date between 2000 and today.");
        }
        List<UUID> participants = request.splits().stream().map(ExpenseRequest.Share::userId).toList();
        Set<UUID> memberIds = access.memberIds(groupId);
        if (!memberIds.contains(request.paidBy()) || !memberIds.containsAll(participants)) {
            throw ApiException.badRequest("Only current group members can be part of an expense.");
        }
        Map<UUID, BigDecimal> shares = switch (request.splitType()) {
            case EQUAL -> ExpenseSplitter.equal(request.amount(), participants);
            case EXACT -> ExpenseSplitter.exact(request.amount(), participants,
                    request.splits().stream().map(ExpenseRequest.Share::amount).toList());
        };
        return new Expense.Details(request.description(), request.category(), request.amount(), request.paidBy(),
                request.splitType(), request.date(), shares);
    }

    private Expense findEditable(GroupAccess.Access current, UUID expenseId) {
        Expense expense = expenses.findByIdAndGroupId(expenseId, current.group().getId())
                .orElseThrow(() -> ApiException.notFound("Expense not found."));
        if (!canEdit(expense, current.member())) {
            throw ApiException.forbidden("Only the person who added or paid this expense, or an admin, can change it.");
        }
        if (!access.memberIds(expense.getGroupId()).containsAll(expense.involvedUserIds())) {
            // Changing it would give someone who already settled up and left a new balance.
            throw ApiException.conflict("This expense includes someone who has left the group, so it can't be changed.");
        }
        return expense;
    }

    private static boolean canEdit(Expense expense, GroupMember member) {
        return member.isAdmin() || member.getUserId().equals(expense.getCreatedBy())
                || member.getUserId().equals(expense.getPaidBy());
    }

    private void publish(Expense expense, Set<UUID> affected, ExpenseGroup group, UUID actorId, NotificationType type,
            String verb) {
        String actor = directory.nameOf(actorId);
        for (UUID userId : affected) {
            if (!userId.equals(actorId)) {
                String message = "%s %s \"%s\" (%s) in %s.".formatted(actor, verb, expense.getDescription(),
                        Money.format(group.getCurrency(), expense.getAmount()), group.getName());
                if (type != NotificationType.EXPENSE_DELETED) {
                    message += " Your share: %s.".formatted(
                            Money.format(group.getCurrency(), expense.shareOf(userId)));
                }
                notifications.send(userId, group.getId(), type, message);
            }
        }
        events.publishEvent(new LedgerChanged(affected));
    }

    private List<ExpenseView> toViews(List<Expense> found, UUID viewerId) {
        Set<UUID> userIds = new HashSet<>();
        found.forEach(expense -> {
            userIds.addAll(expense.involvedUserIds());
            userIds.add(expense.getCreatedBy());
        });
        Map<UUID, UserSummary> people = directory.summaries(userIds);
        Map<UUID, ExpenseGroup> groupsById = groups
                .findAllById(found.stream().map(Expense::getGroupId).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(ExpenseGroup::getId, Function.identity()));
        Map<UUID, GroupMember> memberships = members.findByUserId(viewerId).stream()
                .collect(Collectors.toMap(GroupMember::getGroupId, Function.identity()));

        return found.stream().map(expense -> {
            ExpenseGroup group = groupsById.get(expense.getGroupId());
            List<ExpenseView.Share> shares = expense.getSplits().stream()
                    .map(split -> new ExpenseView.Share(people.get(split.getUserId()), split.getAmount()))
                    .sorted(Comparator.comparing(share -> share.user().name()))
                    .toList();
            return new ExpenseView(expense.getId(), group.getId(), group.getName(), group.getCurrency(),
                    expense.getDescription(), expense.getCategory(), expense.getAmount(),
                    people.get(expense.getPaidBy()), expense.getSplitType(), expense.getExpenseDate(),
                    people.get(expense.getCreatedBy()), shares, canEdit(expense, memberships.get(group.getId())));
        }).toList();
    }
}
