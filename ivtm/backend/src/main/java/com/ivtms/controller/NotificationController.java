package com.ivtms.controller;

import com.ivtms.entity.Notification;
import com.ivtms.entity.User;
import com.ivtms.repository.UserRepository;
import com.ivtms.service.NotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private com.ivtms.repository.NotificationRepository notificationRepository;

    @Autowired
    private UserRepository userRepository;

    @GetMapping("/{userId}")
    public ResponseEntity<List<Notification>> getNotifications(@PathVariable Long userId) {
        return ResponseEntity.ok(notificationService.getNotifications(userId));
    }

    /** Notifications for the currently logged-in user (used by both citizen & RTO) */
    @GetMapping("/mine")
    public ResponseEntity<?> getMyNotifications(Principal principal) {
        if (principal == null) return ResponseEntity.status(401).build();
        User user = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (user == null) return ResponseEntity.status(401).build();
        return ResponseEntity.ok(notificationService.getNotifications(user.getId()));
    }

    /** Unread count for the badge in the sidebar */
    @GetMapping("/unread-count")
    public ResponseEntity<?> getUnreadCount(Principal principal) {
        if (principal == null) return ResponseEntity.ok(Map.of("count", 0));
        User user = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (user == null) return ResponseEntity.ok(Map.of("count", 0));
        long count = notificationRepository.countByRecipientIdAndRead(user.getId(), false);
        return ResponseEntity.ok(Map.of("count", count));
    }

    @PostMapping("/read/{id}")
    public ResponseEntity<?> markAsRead(@PathVariable Long id) {
        return notificationRepository.findById(id).map(n -> {
            n.setRead(true);
            notificationRepository.save(n);
            return ResponseEntity.ok(Map.of("message", "Notification marked as read"));
        }).orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/read-all/{userId}")
    public ResponseEntity<?> markAllAsRead(@PathVariable Long userId) {
        List<Notification> notifications = notificationRepository.findByRecipientIdOrderByCreatedAtDesc(userId);
        notifications.forEach(n -> n.setRead(true));
        notificationRepository.saveAll(notifications);
        return ResponseEntity.ok(Map.of("message", "All notifications marked as read"));
    }

    @PostMapping("/read-all")
    public ResponseEntity<?> markAllMyNotificationsAsRead(Principal principal) {
        if (principal == null) return ResponseEntity.status(401).build();
        User user = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (user == null) return ResponseEntity.status(401).build();
        List<Notification> notifications = notificationRepository.findByRecipientIdOrderByCreatedAtDesc(user.getId());
        notifications.forEach(n -> n.setRead(true));
        notificationRepository.saveAll(notifications);
        return ResponseEntity.ok(Map.of("message", "All notifications marked as read"));
    }
}
