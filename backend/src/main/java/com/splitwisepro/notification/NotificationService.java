package com.splitwisepro.notification;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.splitwisepro.common.ApiException;

@Service
public class NotificationService {

    private static final int INBOX_SIZE = 50;

    private final NotificationRepository notifications;

    public NotificationService(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    /** Joins the caller's transaction: a change that is rolled back notifies nobody. */
    @Transactional
    public void send(UUID userId, UUID groupId, NotificationType type, String message) {
        notifications.save(new Notification(userId, groupId, type, message));
    }

    public List<Notification> latest(UUID userId) {
        return notifications.findByUserIdOrderByCreatedAtDesc(userId, Limit.of(INBOX_SIZE));
    }

    public long unreadCount(UUID userId) {
        return notifications.countByUserIdAndReadFalse(userId);
    }

    @Transactional
    public void markAllRead(UUID userId) {
        notifications.markAllRead(userId);
    }

    @Transactional
    public void markRead(UUID id, UUID userId) {
        if (notifications.markRead(id, userId) == 0) {
            throw ApiException.notFound("Notification not found.");
        }
    }
}
