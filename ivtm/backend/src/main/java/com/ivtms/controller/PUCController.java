package com.ivtms.controller;

import com.ivtms.dto.InspectorStatsDTO;
import com.ivtms.dto.PUCCertificateSummaryDTO;
import com.ivtms.dto.PUCStatusDTO;
import com.ivtms.entity.PUCCertificate;
import com.ivtms.service.PUCService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/puc")
public class PUCController {

    @Autowired
    private PUCService pucService;

    @PostMapping("/book/{registrationNumber}")
    public ResponseEntity<com.ivtms.entity.PUCAppointment> bookAppointment(
            @PathVariable String registrationNumber,
            @RequestBody com.ivtms.entity.PUCAppointment appointment,
            java.security.Principal principal) {
        return ResponseEntity.ok(pucService.bookAppointment(principal.getName(), registrationNumber, appointment));
    }

    @GetMapping("/appointments")
    public ResponseEntity<List<com.ivtms.entity.PUCAppointment>> getMyAppointments(java.security.Principal principal) {
        return ResponseEntity.ok(pucService.getUserAppointments(principal.getName()));
    }

    @PostMapping("/{registrationNumber}")
    public ResponseEntity<PUCCertificate> addPUC(@PathVariable String registrationNumber, 
                                                 @RequestBody PUCCertificate certificate,
                                                 java.security.Principal principal) {
        String email = principal != null ? principal.getName() : null;
        return ResponseEntity.ok(pucService.addPUCCertificate(registrationNumber, certificate, email));
    }

    @GetMapping("/history/{registrationNumber}")
    public ResponseEntity<List<PUCCertificate>> getHistory(@PathVariable String registrationNumber) {
        return ResponseEntity.ok(pucService.getPUCHistory(registrationNumber));
    }

    @GetMapping("/download/{certificateNumber}")
    public ResponseEntity<byte[]> downloadPUC(@PathVariable String certificateNumber) {
        byte[] pdf = pucService.generatePucPdf(certificateNumber);
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=puc_" + certificateNumber + ".pdf")
                .header("Content-Type", "application/pdf")
                .body(pdf);
    }

    @GetMapping("/download-by-rc/{registrationNumber}")
    public ResponseEntity<byte[]> downloadPUCByRc(@PathVariable String registrationNumber) {
        byte[] pdf = pucService.generateLatestPucPdfForVehicle(registrationNumber);
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=puc_" + registrationNumber + ".pdf")
                .header("Content-Type", "application/pdf")
                .body(pdf);
    }

    @GetMapping("/inspector/stats")
    public ResponseEntity<InspectorStatsDTO> getInspectorStats(java.security.Principal principal) {
        requireRole(principal, "ROLE_INSPECTOR");
        return ResponseEntity.ok(pucService.getInspectorStats(principal.getName()));
    }

    @GetMapping("/inspector/history")
    public ResponseEntity<List<PUCCertificateSummaryDTO>> getInspectorHistory(
            @RequestParam(required = false) String rc,
            java.security.Principal principal) {
        requireRole(principal, "ROLE_INSPECTOR");
        return ResponseEntity.ok(pucService.getInspectorHistory(principal.getName(), rc));
    }

    @GetMapping("/status/{registrationNumber}")
    public ResponseEntity<PUCStatusDTO> getPucStatus(
            @PathVariable String registrationNumber,
            java.security.Principal principal) {
        if (hasRole(principal, "ROLE_CITIZEN")) {
            return ResponseEntity.ok(pucService.getCitizenPucStatus(principal.getName(), registrationNumber));
        }
        if (hasRole(principal, "ROLE_INSPECTOR") || hasRole(principal, "ROLE_RTO") || hasRole(principal, "ROLE_ADMIN")) {
            return ResponseEntity.ok(pucService.getPucStatusByRegistration(registrationNumber));
        }
        return ResponseEntity.status(403).build();
    }

    @GetMapping("/my-status")
    public ResponseEntity<List<PUCStatusDTO>> getMyFleetPucStatus(java.security.Principal principal) {
        requireRole(principal, "ROLE_CITIZEN");
        return ResponseEntity.ok(pucService.getCitizenFleetPucStatus(principal.getName()));
    }

    @PostMapping("/override/{pucId}")
    public ResponseEntity<PUCCertificate> overridePUCStatus(
            @PathVariable Long pucId,
            @RequestBody java.util.Map<String, String> payload,
            java.security.Principal principal) {
        String newStatus = payload.get("status");
        String result = payload.get("result");
        String officerEmail = principal != null ? principal.getName() : "rto@ivtms.gov.in";
        return ResponseEntity.ok(pucService.overridePUCStatus(pucId, newStatus, result, officerEmail));
    }

    private void requireRole(java.security.Principal principal, String role) {
        if (principal == null || !hasRole(principal, role)) {
            throw new org.springframework.security.access.AccessDeniedException("Insufficient privileges");
        }
    }

    private boolean hasRole(java.security.Principal principal, String role) {
        if (!(principal instanceof Authentication auth)) {
            return false;
        }
        return auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(role::equals);
    }
}
