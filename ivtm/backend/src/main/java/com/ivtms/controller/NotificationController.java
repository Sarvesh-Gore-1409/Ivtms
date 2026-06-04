package com.ivtms.controller;

import com.ivtms.entity.Notification;
import com.ivtms.entity.User;
import com.ivtms.repository.UserRepository;
import com.ivtms.service.NotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/api/notifications", "/notifications"})
public class NotificationController {

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private com.ivtms.repository.NotificationRepository notificationRepository;

    @Autowired
    private UserRepository userRepository;

    @GetMapping("/unread")
    @ResponseBody
    public List<Notification> getUnreadNotifications(Authentication auth) {
        if (auth == null) return java.util.Collections.emptyList();
        User user = userRepository.findByUsername(auth.getName()).orElse(null);
        if (user == null) return java.util.Collections.emptyList();
        return notificationService.getUnreadNotificationsByUserId(user.getId());
    }

    @GetMapping("/count")
    @ResponseBody
    public ResponseEntity<Long> getUnreadCount(Authentication auth) {
        if (auth == null) return ResponseEntity.ok(0L);
        User user = userRepository.findByUsername(auth.getName()).orElse(null);
        if (user == null) return ResponseEntity.ok(0L);
        long count = notificationRepository.countByTargetUserIdAndIsReadFalse(user.getId());
        return ResponseEntity.ok(count);
    }

    @PostMapping("/{id}/read")
    @ResponseBody
    public ResponseEntity<?> markAsRead(@PathVariable Long id) {
        notificationService.markAsRead(id);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/read-all")
    @ResponseBody
    public ResponseEntity<?> markAllAsRead(Authentication auth) {
        if (auth == null) return ResponseEntity.status(401).build();
        User user = userRepository.findByUsername(auth.getName()).orElse(null);
        if (user == null) return ResponseEntity.status(401).build();
        notificationService.markAllAsRead(user.getId());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{userId}")
    public ResponseEntity<List<Notification>> getNotifications(@PathVariable Long userId) {
        return ResponseEntity.ok(notificationService.getNotifications(userId));
    }

    @GetMapping("/mine")
    public ResponseEntity<?> getMyNotifications(Principal principal) {
        if (principal == null) return ResponseEntity.status(401).build();
        User user = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (user == null) return ResponseEntity.status(401).build();
        return ResponseEntity.ok(notificationService.getNotifications(user.getId()));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<?> getUnreadCountOld(Principal principal) {
        if (principal == null) return ResponseEntity.ok(Map.of("count", 0));
        User user = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (user == null) return ResponseEntity.ok(Map.of("count", 0));
        long count = notificationRepository.countByRecipientIdAndRead(user.getId(), false);
        return ResponseEntity.ok(Map.of("count", count));
    }
}
