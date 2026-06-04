package com.ivtms.controller;

import com.ivtms.entity.Application;
import com.ivtms.entity.AuditLog;
import com.ivtms.repository.ApplicationRepository;
import com.ivtms.repository.UserRepository;
import com.ivtms.repository.VehicleRepository;
import com.ivtms.service.AuditLogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/rto")
@Transactional(readOnly = true)
public class RtoApiController {

    @Autowired
    private ApplicationRepository applicationRepository;

    @Autowired
    private VehicleRepository vehicleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AuditLogService auditLogService;

    @GetMapping("/queue")
    public ResponseEntity<?> getLiveQueue(@RequestParam(required = false) String status, 
                                          @RequestParam(required = false) String type) {
        List<Application> apps = applicationRepository.findAll();
        
        if (status != null && !status.isEmpty()) {
            apps = apps.stream().filter(a -> status.equalsIgnoreCase(a.getStatus())).collect(Collectors.toList());
        }
        if (type != null && !type.isEmpty()) {
            apps = apps.stream().filter(a -> type.equalsIgnoreCase(a.getType())).collect(Collectors.toList());
        }

        // Sort by submittedAt descending
        apps.sort((a, b) -> b.getSubmittedAt().compareTo(a.getSubmittedAt()));

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");

        List<Map<String, Object>> mappedApps = apps.stream().map(app -> {
            Map<String, Object> map = new HashMap<>();
            map.put("id", app.getId());
            map.put("appId", app.getAppId());
            map.put("applicantName", app.getApplicantName());
            map.put("type", app.getType());
            map.put("submittedAt", app.getSubmittedAt() != null ? app.getSubmittedAt().format(formatter) : "N/A");
            
            int score = app.getFraudRiskScore() != null ? app.getFraudRiskScore() : 0;
            String riskLevel = score >= 70 ? "HIGH" : score > 30 ? "MEDIUM" : "LOW";
            map.put("riskLevel", riskLevel);
            map.put("status", app.getStatus());
            return map;
        }).collect(Collectors.toList());

        return ResponseEntity.ok(Map.of(
            "applications", mappedApps,
            "totalCount", apps.size()
        ));
    }

    @GetMapping("/analytics")
    public ResponseEntity<?> getAnalytics() {
        List<Application> apps = applicationRepository.findAll();
        
        long pending = apps.stream().filter(a -> "PENDING_APPROVAL".equals(a.getStatus()) || "PENDING_REVIEW".equals(a.getStatus())).count();
        long approved = apps.stream().filter(a -> "APPROVED".equals(a.getStatus())).count();
        long rejected = apps.stream().filter(a -> "REJECTED".equals(a.getStatus())).count();
        long action = apps.stream().filter(a -> "ACTION_REQUIRED".equals(a.getStatus())).count();

        Map<String, Long> byType = apps.stream().collect(Collectors.groupingBy(Application::getType, Collectors.counting()));
        Map<String, Long> byStatus = apps.stream().collect(Collectors.groupingBy(Application::getStatus, Collectors.counting()));

        long highRisk = apps.stream().filter(a -> (a.getFraudRiskScore() != null ? a.getFraudRiskScore() : 0) >= 70).count();
        long mediumRisk = apps.stream().filter(a -> {
            int score = a.getFraudRiskScore() != null ? a.getFraudRiskScore() : 0;
            return score > 30 && score < 70;
        }).count();
        long lowRisk = apps.stream().filter(a -> (a.getFraudRiskScore() != null ? a.getFraudRiskScore() : 0) <= 30).count();

        Map<String, Object> riskDistribution = Map.of(
            "HIGH", highRisk,
            "MEDIUM", mediumRisk,
            "LOW", lowRisk
        );

        return ResponseEntity.ok(Map.of(
            "pendingCount", pending,
            "approvedCount", approved,
            "rejectedCount", rejected,
            "actionRequired", action,
            "totalVehicles", vehicleRepository.count(),
            "totalCitizens", userRepository.count(),
            "byType", byType,
            "byStatus", byStatus,
            "riskDistribution", riskDistribution
        ));
    }

    @GetMapping("/audit")
    public ResponseEntity<?> getAuditLogs(@RequestParam(defaultValue = "0") int page,
                                          @RequestParam(defaultValue = "25") int size) {
        List<AuditLog> logs = auditLogService.getAllLogs();
        
        List<Map<String, Object>> mappedLogs = logs.stream().map(log -> {
            Map<String, Object> map = new HashMap<>();
            map.put("timestamp", log.getTimestamp() != null ? log.getTimestamp().toString() : "");
            map.put("userEmail", log.getUserEmail());
            map.put("action", log.getAction());
            map.put("resource", log.getResource());
            map.put("status", log.getStatus());
            map.put("details", log.getDetails());
            map.put("ipAddress", log.getIpAddress());
            return map;
        }).collect(Collectors.toList());

        return ResponseEntity.ok(Map.of("logs", mappedLogs));
    }

    @PostMapping("/documents/{id}/verify")
    @Transactional
    public ResponseEntity<?> verifyDocument(@PathVariable Long id, @RequestBody Map<String, String> body, java.security.Principal principal) {
        String docType = body.get("docType");
        String verdict = body.get("verdict"); // VERIFIED, REJECTED, EXPIRED

        Application app = applicationRepository.findById(id).orElse(null);
        if (app == null) return ResponseEntity.notFound().build();

        // In a real system, you would update the specific document's status in the DB.
        // For simplicity, we just add a remark to the application.
        app.setRemarks((app.getRemarks() != null ? app.getRemarks() + " | " : "") + docType + " marked as " + verdict);
        applicationRepository.save(app);

        String email = principal != null ? principal.getName() : "SYSTEM";
        auditLogService.log(email, "DOCUMENT_VERIFY", "App:" + app.getAppId() + " Doc:" + docType, verdict, "0.0.0.0", "Officer verified document");

        return ResponseEntity.ok(Map.of("success", true));
    }
}
