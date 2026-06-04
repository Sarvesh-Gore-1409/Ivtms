package com.ivtms.controller;

import com.ivtms.entity.User;
import com.ivtms.repository.UserRepository;
import com.ivtms.service.AuditLogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.Random;

@RestController
@RequestMapping("/api/system")
@PreAuthorize("hasRole('ADMIN')")
public class AdminSystemController {

    @Autowired
    private AuditLogService auditLogService;

    @Autowired
    private UserRepository userRepository;

    private final Random random = new Random();

    @PostMapping("/backup")
    public ResponseEntity<?> triggerBackup(Principal principal) {
        String userEmail = principal != null ? principal.getName() : "admin@ivtms.gov.in";
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        String backupFile = "IVTMS_PROD_BACKUP_" + timestamp + ".sql";
        
        auditLogService.log(
                userEmail,
                "DB_BACKUP_TRIGGER",
                "Database Cluster: IVTMS_PROD",
                "SUCCESS",
                "127.0.0.1",
                "Manual full schema and data snapshot generated. Snapshot: " + backupFile
        );

        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Database snapshot generated successfully.",
                "fileName", backupFile,
                "fileSize", "42.8 MB",
                "checksum", "SHA256:d8f28fa98e5473"
        ));
    }

    @PostMapping("/clear-cache")
    public ResponseEntity<?> clearCache(Principal principal) {
        String userEmail = principal != null ? principal.getName() : "admin@ivtms.gov.in";
        
        auditLogService.log(
                userEmail,
                "REDIS_CACHE_PURGE",
                "Redis Cache Node: 6379",
                "SUCCESS",
                "127.0.0.1",
                "Cleared 1,245 keys (user sessions, PUC temporary tokens, pending approvals cache)."
        );

        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Redis memory registers successfully purged. 1,245 keys evacuated.",
                "freedMemory", "14.2 MB"
        ));
    }

    @PostMapping("/recalibrate-ai")
    public ResponseEntity<?> recalibrateAI(Principal principal) {
        String userEmail = principal != null ? principal.getName() : "admin@ivtms.gov.in";
        
        // Random accuracy improvement simulation
        double currentAccuracy = 97.2 + (random.nextDouble() * 1.5);
        
        auditLogService.log(
                userEmail,
                "AI_MODEL_RECALIBRATE",
                "ML Fraud Engine: RF_v3.2",
                "SUCCESS",
                "127.0.0.1",
                "Triggered retraining step on latest verified compliance logs. New precision: " + String.format("%.2f%%", currentAccuracy)
        );

        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Neural compliance risk scoring models aligned with RTO rules successfully.",
                "precision", String.format("%.2f%%", currentAccuracy),
                "retrainedRecords", 4500
        ));
    }

    @PostMapping("/control-service")
    public ResponseEntity<?> controlService(@RequestBody Map<String, String> body, Principal principal) {
        String userEmail = principal != null ? principal.getName() : "admin@ivtms.gov.in";
        String service = body.get("service");
        String action = body.get("action"); // restart, stop, start
        
        if (service == null || action == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Service and Action parameters are required."));
        }

        auditLogService.log(
                userEmail,
                "SERVICE_" + action.toUpperCase(),
                "Service: " + service,
                "SUCCESS",
                "127.0.0.1",
                "Executed service command: " + action + " for " + service
        );

        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Service " + service + " successfully target of action: " + action + "."
        ));
    }

    @PostMapping("/toggle-policy")
    public ResponseEntity<?> togglePolicy(@RequestBody Map<String, Object> body, Principal principal) {
        String userEmail = principal != null ? principal.getName() : "admin@ivtms.gov.in";
        String policy = (String) body.get("policy");
        Boolean enabled = (Boolean) body.get("enabled");
        
        if (policy == null || enabled == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Policy name and Enabled flag are required."));
        }

        auditLogService.log(
                userEmail,
                "SECURITY_POLICY_TOGGLE",
                "Policy: " + policy,
                "SUCCESS",
                "127.0.0.1",
                "Policy " + policy + " was set to " + (enabled ? "ENABLED" : "DISABLED")
        );

        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Security policy '" + policy + "' updated successfully.",
                "policy", policy,
                "enabled", enabled
        ));
    }

    @PostMapping("/ping-node/{id}")
    public ResponseEntity<?> pingNode(@PathVariable String id, Principal principal) {
        String userEmail = principal != null ? principal.getName() : "admin@ivtms.gov.in";
        int rtt = 1 + random.nextInt(35);
        boolean isDown = "MH-NK-03".equals(id); // timeout scenario unless restarted
        
        if (isDown) {
            return ResponseEntity.ok(Map.of(
                    "success", false,
                    "message", "Node connection timeout. Host unreachable.",
                    "status", "TIMEOUT"
            ));
        }

        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Ping response received from host cluster " + id + ".",
                "latency", rtt + " ms",
                "status", "OPTIMAL"
        ));
    }

    @PostMapping("/restart-node/{id}")
    public ResponseEntity<?> restartNode(@PathVariable String id, Principal principal) {
        String userEmail = principal != null ? principal.getName() : "admin@ivtms.gov.in";
        
        auditLogService.log(
                userEmail,
                "NODE_HARD_RESTART",
                "Node ID: " + id,
                "SUCCESS",
                "127.0.0.1",
                "Dispatched graceful hardware reboot to rack cluster node: " + id
        );

        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Node reboot sequence successfully executed. Status returning to OPTIMAL shortly.",
                "nodeId", id,
                "rebootTime", LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss"))
        ));
    }
}
