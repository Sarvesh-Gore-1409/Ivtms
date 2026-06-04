package com.ivtms.service;

import com.ivtms.controller.SseController;
import com.ivtms.entity.Notification;
import com.ivtms.entity.User;
import com.ivtms.repository.NotificationRepository;
import com.ivtms.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import java.util.HashMap;
import java.util.ArrayList;
import java.util.Optional;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.stream.Collectors;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.lang.management.ManagementFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.ivtms.entity.NotificationType;

@Service
public class NotificationService {

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private UserRepository userRepository;

    public void createNotification(Long userId, String title, String message, String notificationType) {
        NotificationType typeObj = NotificationType.INFO;
        if (notificationType != null) {
            try {
                typeObj = NotificationType.valueOf(notificationType.toUpperCase());
            } catch (Exception e) {
                // fallback to check mapping
                if (notificationType.toUpperCase().contains("EXPIRY") || notificationType.toUpperCase().contains("WARNING")) {
                    typeObj = NotificationType.WARNING;
                } else if (notificationType.toUpperCase().contains("FRAUD") || notificationType.toUpperCase().contains("ALERT") || notificationType.toUpperCase().contains("REJECTED")) {
                    typeObj = NotificationType.ALERT;
                } else if (notificationType.toUpperCase().contains("APPROVED") || notificationType.toUpperCase().contains("SUCCESS")) {
                    typeObj = NotificationType.SUCCESS;
                }
            }
        }
        createNotification(userId, title, message, typeObj, null, null);
    }

    public void createNotification(Long userId, String title, String message, String notificationType, Long relatedEntityId, String relatedEntityType) {
        NotificationType typeObj = NotificationType.INFO;
        if (notificationType != null) {
            try {
                typeObj = NotificationType.valueOf(notificationType.toUpperCase());
            } catch (Exception e) {
                // fallback
                if (notificationType.toUpperCase().contains("EXPIRY") || notificationType.toUpperCase().contains("WARNING")) {
                    typeObj = NotificationType.WARNING;
                } else if (notificationType.toUpperCase().contains("FRAUD") || notificationType.toUpperCase().contains("ALERT") || notificationType.toUpperCase().contains("REJECTED")) {
                    typeObj = NotificationType.ALERT;
                } else if (notificationType.toUpperCase().contains("APPROVED") || notificationType.toUpperCase().contains("SUCCESS")) {
                    typeObj = NotificationType.SUCCESS;
                }
            }
        }
        createNotification(userId, title, message, typeObj, relatedEntityId, relatedEntityType);
    }

    @org.springframework.transaction.annotation.Transactional
    public void createNotification(Long userId, String title, String message, NotificationType type, Long entityId, String entityType) {
        User user = userRepository.findById(userId).orElse(null);
        Notification notification = Notification.builder()
                .recipient(user)
                .targetUserId(userId)
                .title(title)
                .message(message)
                .notificationType(type)
                .type(type != null ? type.name() : "INFO")
                .relatedEntityId(entityId)
                .relatedEntityType(entityType)
                .createdAt(LocalDateTime.now())
                .read(false)
                .build();
        notificationRepository.save(notification);

        if (user != null && user.getEmail() != null) {
            SseController.pushToUser(user.getEmail(), "notification",
                    Map.of("message", message, 
                           "type", type != null ? type.name() : "INFO",
                           "title", title,
                           "id", notification.getId(),
                           "createdAt", notification.getCreatedAt().toString()));
        }
    }

    public List<Notification> getUnreadNotificationsByUserId(Long userId) {
        return notificationRepository.findByTargetUserIdAndIsReadFalseOrderByCreatedAtDesc(userId);
    }

    public void markAsRead(Long id) {
        notificationRepository.findById(id).ifPresent(n -> {
            n.setRead(true);
            notificationRepository.save(n);
        });
    }

    public void markAllAsRead(Long userId) {
        List<Notification> notifications = notificationRepository.findByRecipientIdOrderByCreatedAtDesc(userId);
        notifications.forEach(n -> n.setRead(true));
        notificationRepository.saveAll(notifications);
    }

    /**
     * Persist a notification and push it immediately to the recipient via SSE.
     */
    public void sendNotification(User recipient, String message, String type) {
        if (recipient == null) return;
        String notificationType = "INFO";
        if (type != null) {
            String upper = type.toUpperCase();
            if (upper.contains("EXPIRY") || upper.contains("WARNING")) {
                notificationType = "WARNING";
            } else if (upper.contains("FRAUD") || upper.contains("ALERT") || upper.contains("REJECTED")) {
                notificationType = "ALERT";
            } else if (upper.contains("APPROVED") || upper.contains("SUCCESS")) {
                notificationType = "SUCCESS";
            }
        }
        String title = type != null ? type.replace("_", " ") : "System Alert";
        // Title capitalization
        if (title.length() > 0) {
            title = Character.toUpperCase(title.charAt(0)) + title.substring(1).toLowerCase();
        }
        createNotification(recipient.getId(), title, message, notificationType);
    }

    /**
     * Push a status-update event to a citizen's SSE stream
     * (used after officer approves/rejects/holds etc.)
     */
    public void pushStatusUpdate(User citizen, String appId, String newStatus, String remarks) {
        if (citizen == null || citizen.getEmail() == null) return;
        SseController.pushToUser(citizen.getEmail(), "status_update",
                Map.of("appId", appId, "status", newStatus,
                       "remarks", remarks != null ? remarks : ""));
    }

    /**
     * Broadcast a new_application event to all connected RTO officers.
     * Called from ApplicationController after a new application is saved.
     */
    public void broadcastNewApplication(String appId, String applicantName, String type, int riskScore) {
        SseController.broadcastToRto("new_application",
                Map.of("appId", appId, "applicantName", applicantName,
                       "type", type, "riskScore", riskScore,
                       "riskLevel", riskScore >= 60 ? "HIGH" : riskScore >= 30 ? "MEDIUM" : "LOW"));
    }

    public List<Notification> getNotifications(Long userId) {
        return notificationRepository.findByRecipientIdOrderByCreatedAtDesc(userId);
    }
}
