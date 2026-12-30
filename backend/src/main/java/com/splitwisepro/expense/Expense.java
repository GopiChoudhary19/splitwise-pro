package com.splitwisepro.expense;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

@Entity
@Table(name = "expenses")
public class Expense {

    /** The fields a user can fill in, already validated, with the calculated shares. */
    public record Details(String description, ExpenseCategory category, BigDecimal amount, UUID paidBy,
            SplitType splitType, LocalDate date, Map<UUID, BigDecimal> shares) {
    }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    private UUID groupId;
    private String description;
    @Enumerated(EnumType.STRING)
    private ExpenseCategory category;
    private BigDecimal amount;
    private UUID paidBy;
    @Enumerated(EnumType.STRING)
    private SplitType splitType;
    private LocalDate expenseDate;
    private UUID createdBy;
    private Instant createdAt;
    @OneToMany(mappedBy = "expense", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ExpenseSplit> splits = new ArrayList<>();

    protected Expense() {
    }

    public Expense(UUID groupId, UUID createdBy, Details details) {
        this.groupId = groupId;
        this.createdBy = createdBy;
        this.createdAt = Instant.now();
        update(details);
    }

    public final void update(Details details) {
        this.description = details.description().strip();
        this.category = details.category();
        this.amount = details.amount();
        this.paidBy = details.paidBy();
        this.splitType = details.splitType();
        this.expenseDate = details.date();
        this.splits.clear();
        details.shares().forEach((userId, share) -> this.splits.add(new ExpenseSplit(this, userId, share)));
    }

    /** Everyone whose balance this expense affects. */
    public Set<UUID> involvedUserIds() {
        Set<UUID> ids = new HashSet<>();
        ids.add(paidBy);
        splits.forEach(split -> ids.add(split.getUserId()));
        return ids;
    }

    public BigDecimal shareOf(UUID userId) {
        return splits.stream().filter(split -> split.getUserId().equals(userId))
                .map(ExpenseSplit::getAmount).findFirst().orElse(BigDecimal.ZERO);
    }

    public UUID getId() {
        return id;
    }

    public UUID getGroupId() {
        return groupId;
    }

    public String getDescription() {
        return description;
    }

    public ExpenseCategory getCategory() {
        return category;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public UUID getPaidBy() {
        return paidBy;
    }

    public SplitType getSplitType() {
        return splitType;
    }

    public LocalDate getExpenseDate() {
        return expenseDate;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public List<ExpenseSplit> getSplits() {
        return splits;
    }
}
