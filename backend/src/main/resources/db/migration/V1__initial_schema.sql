CREATE TABLE users (
    id            UUID PRIMARY KEY,
    name          VARCHAR(80)  NOT NULL,
    email         VARCHAR(254) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL,
    CONSTRAINT users_email_lowercase CHECK (email = lower(email))
);

CREATE TABLE expense_groups (
    id          UUID PRIMARY KEY,
    name        VARCHAR(80)  NOT NULL,
    description VARCHAR(255) NOT NULL DEFAULT '',
    currency    VARCHAR(3)   NOT NULL,
    created_by  UUID         NOT NULL REFERENCES users (id),
    created_at  TIMESTAMPTZ  NOT NULL
);

CREATE TABLE group_members (
    id        UUID PRIMARY KEY,
    group_id  UUID        NOT NULL REFERENCES expense_groups (id) ON DELETE CASCADE,
    user_id   UUID        NOT NULL REFERENCES users (id),
    role      VARCHAR(10) NOT NULL CHECK (role IN ('ADMIN', 'MEMBER')),
    joined_at TIMESTAMPTZ NOT NULL,
    UNIQUE (group_id, user_id)
);
CREATE INDEX idx_group_members_user ON group_members (user_id);

CREATE TABLE group_invites (
    id         UUID PRIMARY KEY,
    group_id   UUID         NOT NULL REFERENCES expense_groups (id) ON DELETE CASCADE,
    email      VARCHAR(254) NOT NULL,
    invited_by UUID         NOT NULL REFERENCES users (id),
    status     VARCHAR(10)  NOT NULL CHECK (status IN ('PENDING', 'ACCEPTED', 'DECLINED')),
    created_at TIMESTAMPTZ  NOT NULL
);
-- Only one open invite per person per group.
CREATE UNIQUE INDEX uq_group_invites_pending ON group_invites (group_id, email) WHERE status = 'PENDING';
CREATE INDEX idx_group_invites_email ON group_invites (email) WHERE status = 'PENDING';

CREATE TABLE expenses (
    id           UUID PRIMARY KEY,
    group_id     UUID           NOT NULL REFERENCES expense_groups (id) ON DELETE CASCADE,
    description  VARCHAR(120)   NOT NULL,
    category     VARCHAR(20)    NOT NULL,
    amount       NUMERIC(12, 2) NOT NULL CHECK (amount > 0),
    paid_by      UUID           NOT NULL REFERENCES users (id),
    split_type   VARCHAR(10)    NOT NULL CHECK (split_type IN ('EQUAL', 'EXACT')),
    expense_date DATE           NOT NULL,
    created_by   UUID           NOT NULL REFERENCES users (id),
    created_at   TIMESTAMPTZ    NOT NULL
);
CREATE INDEX idx_expenses_group_date ON expenses (group_id, expense_date DESC, created_at DESC);
CREATE INDEX idx_expenses_paid_by ON expenses (paid_by, expense_date);

CREATE TABLE expense_splits (
    id         UUID PRIMARY KEY,
    expense_id UUID           NOT NULL REFERENCES expenses (id) ON DELETE CASCADE,
    user_id    UUID           NOT NULL REFERENCES users (id),
    amount     NUMERIC(12, 2) NOT NULL CHECK (amount >= 0)
);
-- Checked at commit so that editing an expense can swap its splits in one transaction.
ALTER TABLE expense_splits
    ADD CONSTRAINT uq_expense_splits_user UNIQUE (expense_id, user_id) DEFERRABLE INITIALLY DEFERRED;
CREATE INDEX idx_expense_splits_user ON expense_splits (user_id);

CREATE TABLE settlements (
    id         UUID PRIMARY KEY,
    group_id   UUID           NOT NULL REFERENCES expense_groups (id) ON DELETE CASCADE,
    from_user  UUID           NOT NULL REFERENCES users (id),
    to_user    UUID           NOT NULL REFERENCES users (id),
    amount     NUMERIC(12, 2) NOT NULL CHECK (amount > 0),
    note       VARCHAR(255)   NOT NULL DEFAULT '',
    created_by UUID           NOT NULL REFERENCES users (id),
    created_at TIMESTAMPTZ    NOT NULL,
    CHECK (from_user <> to_user)
);
CREATE INDEX idx_settlements_group ON settlements (group_id, created_at DESC);

CREATE TABLE notifications (
    id         UUID PRIMARY KEY,
    user_id    UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    group_id   UUID REFERENCES expense_groups (id) ON DELETE CASCADE,
    type       VARCHAR(30)  NOT NULL,
    message    VARCHAR(400) NOT NULL,
    is_read    BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ  NOT NULL
);
CREATE INDEX idx_notifications_user ON notifications (user_id, created_at DESC);
CREATE INDEX idx_notifications_unread ON notifications (user_id) WHERE NOT is_read;
