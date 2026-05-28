package com.ivtms.controller;

import com.ivtms.dto.ComplianceRecordDTO;
import com.ivtms.dto.ComplianceSummaryDTO;
import com.ivtms.service.ComplianceService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.Map;

/**
 * REST endpoints consumed by the RTO dashboard compliance section via fetch/AJAX.
 */
@RestController
@RequestMapping("/api/compliance")
public class ComplianceController {

    @Autowired
    private ComplianceService complianceService;

    /** GET /api/compliance/summary — top-card counts */
    @GetMapping("/summary")
    public ResponseEntity<ComplianceSummaryDTO> getSummary() {
        return ResponseEntity.ok(complianceService.getSummary());
    }

    /** GET /api/compliance/records — full vehicle compliance table */
    @GetMapping("/records")
    public ResponseEntity<List<ComplianceRecordDTO>> getAllRecords() {
        return ResponseEntity.ok(complianceService.getAllComplianceRecords());
    }

    /** GET /api/compliance/report — download CSV report */
    @GetMapping("/report")
    public ResponseEntity<String> getReport() {
        String csv = complianceService.exportComplianceReport();
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=compliance_report.csv")
                .header("Content-Type", "text/csv")
                .body(csv);
    }

    /** GET /api/compliance/records/{regNo} — single vehicle detail */
    @GetMapping("/records/{regNo}")
    public ResponseEntity<?> getRecord(@PathVariable String regNo) {
        return complianceService.getRecordByRegistration(regNo)
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /** POST /api/compliance/{vehicleId}/verify — mark vehicle COMPLIANT */
    @PostMapping("/{vehicleId}/verify")
    public ResponseEntity<Map<String, Object>> verify(
            @PathVariable Long vehicleId,
            Principal principal,
            HttpServletRequest request) {
        String officer = principal != null ? principal.getName() : "SYSTEM";
        return ResponseEntity.ok(complianceService.verifyCompliance(vehicleId, officer, request.getRemoteAddr()));
    }

    /** POST /api/compliance/{vehicleId}/block — mark vehicle NON_COMPLIANT */
    @PostMapping("/{vehicleId}/block")
    public ResponseEntity<Map<String, Object>> block(
            @PathVariable Long vehicleId,
            @RequestBody Map<String, String> body,
            Principal principal,
            HttpServletRequest request) {
        String reason = body.getOrDefault("reason", "Non-compliance detected");
        String officer = principal != null ? principal.getName() : "SYSTEM";
        return ResponseEntity.ok(complianceService.blockVehicle(vehicleId, reason, officer, request.getRemoteAddr()));
    }

    /** POST /api/compliance/{vehicleId}/reupload — request document re-upload */
    @PostMapping("/{vehicleId}/reupload")
    public ResponseEntity<Map<String, Object>> requestReupload(
            @PathVariable Long vehicleId,
            @RequestBody Map<String, String> body,
            Principal principal,
            HttpServletRequest request) {
        String docType = body.getOrDefault("docType", "document");
        String officer = principal != null ? principal.getName() : "SYSTEM";
        return ResponseEntity.ok(complianceService.requestReupload(vehicleId, docType, officer, request.getRemoteAddr()));
    }

    /** POST /api/compliance/verify-all — bulk verify minor cases */
    @PostMapping("/verify-all")
    public ResponseEntity<Map<String, Object>> verifyAll(
            Principal principal,
            HttpServletRequest request) {
        String officer = principal != null ? principal.getName() : "SYSTEM";
        return ResponseEntity.ok(complianceService.verifyAllMinor(officer, request.getRemoteAddr()));
    }
}
