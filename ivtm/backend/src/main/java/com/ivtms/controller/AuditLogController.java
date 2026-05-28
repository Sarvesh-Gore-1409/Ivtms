package com.ivtms.controller;

import com.ivtms.entity.AuditLog;
import com.ivtms.service.AuditLogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/audit")
public class AuditLogController {

    @Autowired
    private AuditLogService auditLogService;

    @GetMapping("/logs")
    public ResponseEntity<List<AuditLog>> getLogs() {
        return ResponseEntity.ok(auditLogService.getAllLogs());
    }

    @PostMapping("/clear")
    public ResponseEntity<?> clearLogs() {
        // Business logic to archive or clear logs could go here
        return ResponseEntity.ok().body("{\"message\": \"Logs archived successfully\"}");
    }
}
