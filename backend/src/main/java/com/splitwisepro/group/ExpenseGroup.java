package com.splitwisepro.group;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "expense_groups")
public class ExpenseGroup {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    private String name;
    private String description;
    private String currency;
    private UUID createdBy;
    private Instant createdAt;

    protected ExpenseGroup() {
    }

    public ExpenseGroup(String name, String description, SupportedCurrency currency, UUID createdBy) {
        rename(name, description);
        this.currency = currency.name();
        this.createdBy = createdBy;
        this.createdAt = Instant.now();
    }

    public void rename(String name, String description) {
        this.name = name.strip();
        this.description = description == null ? "" : description.strip();
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getCurrency() {
        return currency;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
