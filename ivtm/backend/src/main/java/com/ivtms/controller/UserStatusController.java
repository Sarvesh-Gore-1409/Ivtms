package com.ivtms.controller;

import com.ivtms.entity.Application;
import com.ivtms.entity.Notification;
import com.ivtms.entity.User;
import com.ivtms.repository.ApplicationRepository;
import com.ivtms.repository.NotificationRepository;
import com.ivtms.repository.UserRepository;
import com.ivtms.repository.VehicleRepository;
import com.ivtms.service.NotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Citizen-facing REST API for real-time dashboard updates.
 * All endpoints require ROLE_CITIZEN.
 */
@RestController
@RequestMapping("/api/user")
public class UserStatusController {

    @Autowired private UserRepository userRepository;
    @Autowired private ApplicationRepository applicationRepository;
    @Autowired private VehicleRepository vehicleRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private NotificationService notificationService;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");

    /** Citizen's applications with full status info */
    @GetMapping("/applications")
    public ResponseEntity<?> getMyApplications(Principal principal) {
        if (principal == null) return ResponseEntity.status(401).build();
        User user = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (user == null) return ResponseEntity.status(401).build();

        List<Application> apps = applicationRepository.findByUser(user);
        apps.sort(Comparator.comparing(Application::getSubmittedAt,
                Comparator.nullsLast(Comparator.reverseOrder())));

        List<Map<String, Object>> result = apps.stream().map(a -> {
            int score = a.getFraudRiskScore() != null ? a.getFraudRiskScore() : 0;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", a.getId());
            m.put("appId", a.getAppId());
            m.put("type", a.getType());
            m.put("status", a.getStatus());
            m.put("submittedAt", a.getSubmittedAt() != null ? a.getSubmittedAt().format(FMT) : "N/A");
            m.put("remarks", a.getRemarks());
            m.put("rejectionReason", a.getRejectionReason());
            m.put("riskLevel", score >= 60 ? "HIGH" : score >= 30 ? "MEDIUM" : "LOW");
            m.put("vehicleModel", a.getVehicleModel());
            m.put("vehicleNumber", a.getVehicleNumber());
            m.put("manufacturer", a.getManufacturer());
            m.put("fuelType", a.getFuelType());
            m.put("complianceStatus", a.getComplianceStatus());
            m.put("insuranceStatus", a.getInsuranceStatus());
            m.put("pucStatus", a.getPucStatus());
            // Estimated processing time
            String eta = switch (a.getStatus()) {
                case "PENDING_APPROVAL", "PENDING_REVIEW" -> "3-5 business days";
                case "UNDER_REVIEW" -> "1-2 business days";
                case "ACTION_REQUIRED" -> "Awaiting your documents";
                case "HOLD" -> "Under senior review";
                case "APPROVED" -> "Completed";
                case "REJECTED" -> "Closed";
                default -> "5-7 business days";
            };
            m.put("estimatedProcessingTime", eta);
            return m;
        }).collect(Collectors.toList());

        return ResponseEntity.ok(result);
    }

    /** Citizen's registered vehicles */
    @GetMapping("/vehicles")
    public ResponseEntity<?> getMyVehicles(Principal principal) {
        if (principal == null) return ResponseEntity.status(401).build();
        User user = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (user == null) return ResponseEntity.status(401).build();

        var vehicles = vehicleRepository.findByOwnerEmailIgnoreCase(user.getEmail());
        return ResponseEntity.ok(vehicles);
    }

    /** Citizen's notifications */
    @GetMapping("/notifications")
    public ResponseEntity<?> getMyNotifications(Principal principal) {
        if (principal == null) return ResponseEntity.status(401).build();
        User user = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (user == null) return ResponseEntity.status(401).build();

        List<Notification> notifs = notificationService.getNotifications(user.getId());
        long unreadCount = notifs.stream().filter(n -> !n.isRead()).count();

        return ResponseEntity.ok(Map.of(
                "notifications", notifs,
                "unreadCount", unreadCount
        ));
    }
}
