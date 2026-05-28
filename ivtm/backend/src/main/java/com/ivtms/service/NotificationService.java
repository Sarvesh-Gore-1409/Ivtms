package com.ivtms.service;

import com.ivtms.controller.SseController;
import com.ivtms.entity.Notification;
import com.ivtms.entity.User;
import com.ivtms.repository.NotificationRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
public class NotificationService {

    @Autowired
    private NotificationRepository notificationRepository;

    /**
     * Persist a notification and push it immediately to the recipient via SSE.
     */
    public void sendNotification(User recipient, String message, String type) {
        Notification notification = Notification.builder()
                .recipient(recipient)
                .message(message)
                .type(type)
                .createdAt(LocalDateTime.now())
                .read(false)
                .build();
        notificationRepository.save(notification);

        // Real-time push to citizen
        if (recipient != null && recipient.getEmail() != null) {
            SseController.pushToUser(recipient.getEmail(), "notification",
                    Map.of("message", message, "type", type,
                           "id", notification.getId(),
                           "createdAt", notification.getCreatedAt().toString()));
        }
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
