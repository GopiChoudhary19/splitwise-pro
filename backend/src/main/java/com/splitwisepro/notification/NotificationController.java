package com.splitwisepro.notification;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.splitwisepro.common.CurrentUserId;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    public record NotificationView(UUID id, UUID groupId, NotificationType type, String message, boolean read,
            Instant createdAt) {
    }

    public record Inbox(long unreadCount, List<NotificationView> items) {
    }

    private final NotificationService notifications;

    public NotificationController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    Inbox inbox(@CurrentUserId UUID userId) {
        List<NotificationView> items = notifications.latest(userId).stream()
                .map(n -> new NotificationView(n.getId(), n.getGroupId(), n.getType(), n.getMessage(), n.isRead(),
                        n.getCreatedAt()))
                .toList();
        return new Inbox(notifications.unreadCount(userId), items);
    }

    @PostMapping("/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void readAll(@CurrentUserId UUID userId) {
        notifications.markAllRead(userId);
    }

    @PostMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void read(@CurrentUserId UUID userId, @PathVariable UUID id) {
        notifications.markRead(id, userId);
    }
}
