package com.ivtms.controller;

import com.ivtms.service.ComplianceService;
import com.ivtms.service.VehicleService;
import com.ivtms.repository.FraudCaseRepository;
import com.ivtms.repository.AuditLogRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

import java.util.List;
import java.util.ArrayList;
import java.util.Optional;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.stream.Collectors;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.lang.management.ManagementFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/reports")
public class ReportsController {

    @Autowired
    private ComplianceService complianceService;

    @Autowired
    private VehicleService vehicleService;

    @Autowired
    private FraudCaseRepository fraudCaseRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getDashboardStats() {
        Map<String, Object> stats = new HashMap<>();
        
        // Compliance stats
        var complianceSummary = complianceService.getSummary();
        stats.put("compliance", complianceSummary);
        
        // Fraud stats
        stats.put("totalFraudCases", fraudCaseRepository.count());
        stats.put("openFraudCases", fraudCaseRepository.countByStatus("Open"));
        stats.put("escalatedFraudCases", fraudCaseRepository.countByStatus("Escalated"));
        stats.put("resolvedFraudCases", fraudCaseRepository.countByStatus("Resolved"));
        
        // Fleet stats
        stats.put("totalVehicles", vehicleService.getTotalVehiclesCount());
        
        // System activity
        stats.put("totalLogs", auditLogRepository.count());
        
        return ResponseEntity.ok(stats);
    }

    @GetMapping("/export/compliance")
    public ResponseEntity<String> exportCompliance() {
        String csv = complianceService.exportComplianceReport();
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=compliance_report.csv")
                .header("Content-Type", "text/csv")
                .body(csv);
    }

    @GetMapping("/export/fraud")
    public ResponseEntity<String> exportFraud() {
        StringBuilder csv = new StringBuilder();
        csv.append("Case No,Vehicle No,Flag Type,Severity,Status,Reported Date,Details\n");
        fraudCaseRepository.findAll().forEach(f -> {
            csv.append(String.format("%s,%s,%s,%s,%s,%s,%s\n",
                f.getCaseNumber(), f.getVehicleNo(), f.getFlagType(), f.getSeverity(), f.getStatus(), f.getReportedDate(), f.getDetails()));
        });
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=fraud_report.csv")
                .header("Content-Type", "text/csv")
                .body(csv.toString());
    }

    @GetMapping("/export/audit")
    public ResponseEntity<String> exportAudit() {
        StringBuilder csv = new StringBuilder();
        csv.append("Timestamp,User,Action,Resource,Status,Details\n");
        auditLogRepository.findAllByOrderByTimestampDesc().forEach(l -> {
            csv.append(String.format("%s,%s,%s,%s,%s,%s\n",
                l.getTimestamp(), l.getUserEmail(), l.getAction(), l.getResource(), l.getStatus(), l.getDetails()));
        });
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=audit_report.csv")
                .header("Content-Type", "text/csv")
                .body(csv.toString());
    }

    @GetMapping("/export/fleet")
    public ResponseEntity<String> exportFleet() {
        StringBuilder csv = new StringBuilder();
        csv.append("Registration No,Manufacturer,Model,Vehicle Type,Owner,Status\n");
        vehicleService.getAllVehicles().forEach(v -> {
            csv.append(String.format("%s,%s,%s,%s,%s,%s\n",
                v.getRegistrationNumber(), v.getManufacturer(), v.getModel(), v.getVehicleType(), v.getOwnerName(), v.getTaxStatus()));
        });
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=fleet_report.csv")
                .header("Content-Type", "text/csv")
                .body(csv.toString());
    }
}
