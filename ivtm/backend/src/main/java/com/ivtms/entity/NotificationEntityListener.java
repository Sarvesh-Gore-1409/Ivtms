package com.ivtms.entity;

import jakarta.persistence.PrePersist;
import java.time.LocalDateTime;

public class NotificationEntityListener {

    @PrePersist
    public void applyDefaults(Notification notification) {
        if (notification.getTitle() == null || notification.getTitle().isBlank()) {
            notification.setTitle(NotificationTitleSupport.derive(notification.getType(), notification.getMessage()));
        }
        if (notification.getCreatedAt() == null) {
            notification.setCreatedAt(LocalDateTime.now());
        }
        
        // Auto-classify notificationType based on type
        if (notification.getNotificationType() == null) {
            String type = notification.getType();
            if (type != null) {
                String upper = type.toUpperCase();
                if (upper.contains("EXPIRY") || upper.contains("WARNING")) {
                    notification.setNotificationType(NotificationType.WARNING);
                } else if (upper.contains("FRAUD") || upper.contains("ALERT") || upper.contains("REJECTED")) {
                    notification.setNotificationType(NotificationType.ALERT);
                } else if (upper.contains("APPROVED") || upper.contains("SUCCESS")) {
                    notification.setNotificationType(NotificationType.SUCCESS);
                } else {
                    notification.setNotificationType(NotificationType.INFO);
                }
            } else {
                notification.setNotificationType(NotificationType.INFO);
            }
        }
        
        // Set targetUserId from recipient if null
        if (notification.getTargetUserId() == null && notification.getRecipient() != null) {
            notification.setTargetUserId(notification.getRecipient().getId());
        }
    }
}
