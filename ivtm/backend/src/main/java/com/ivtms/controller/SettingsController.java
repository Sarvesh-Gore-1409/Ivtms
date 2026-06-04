package com.ivtms.controller;

import com.ivtms.service.SettingsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/settings")
@PreAuthorize("hasAnyRole('ADMIN', 'RTO')")
public class SettingsController {

    @Autowired
    private SettingsService settingsService;

    @Autowired
    private com.ivtms.service.AuditLogService auditLogService;

    @GetMapping
    public ResponseEntity<Map<String, String>> getSettings() {
        return ResponseEntity.ok(settingsService.getSettingsAsMap());
    }

    @PutMapping("/update")
    public ResponseEntity<?> updateSettings(@RequestBody Map<String, String> settings, java.security.Principal principal, jakarta.servlet.http.HttpServletRequest request) {
        settingsService.updateSettings(settings);
        String username = principal != null ? principal.getName() : "anonymous";
        String ip = request != null ? request.getRemoteAddr() : "127.0.0.1";
        auditLogService.log(username, "UPDATE", "SystemSettings", "SUCCESS", ip, "System settings updated successfully: " + settings.keySet());
        return ResponseEntity.ok(Map.of("message", "Settings updated successfully"));
    }
}
