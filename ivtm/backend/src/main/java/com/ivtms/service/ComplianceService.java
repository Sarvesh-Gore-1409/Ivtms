package com.ivtms.service;

import com.ivtms.dto.ComplianceRecordDTO;
import com.ivtms.dto.ComplianceSummaryDTO;
import com.ivtms.entity.*;
import com.ivtms.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.ArrayList;
import java.util.Optional;
import java.util.Collections;
import java.util.Map;
import java.util.HashMap;
import java.util.*;
import java.util.stream.Collectors;
import java.util.Map;
import java.util.HashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.Optional;
import java.util.Collections;
import java.util.LinkedHashMap;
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
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class ComplianceService {

    private static final int EXPIRY_WARNING_DAYS = 30;
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy");

    @Autowired private InsurancePolicyRepository insuranceRepository;
    @Autowired private PUCCertificateRepository pucRepository;
    @Autowired private VehicleRepository vehicleRepository;
    @Autowired private FraudCaseRepository fraudCaseRepository;
    @Autowired private PermitRepository permitRepository;
    @Autowired private ApplicationRepository applicationRepository;
    @Autowired private AQIReadingRepository aqiRepository;
    @Autowired private NotificationService notificationService;
    @Autowired private AuditLogService auditLogService;
    @Autowired private ComplianceCaseRepository complianceCaseRepository;
    @Autowired private TaxRecordRepository taxRecordRepository;

    // ─────────────────────────────────────────────────────────────────────────
    // PUBLIC API
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Returns the full compliance record list for every registered vehicle.
     */
    @Transactional(readOnly = true)
    public List<ComplianceRecordDTO> getAllComplianceRecords() {
        return vehicleRepository.findAll().stream()
                .map(this::buildRecord)
                .collect(Collectors.toList());
    }

    /**
     * Returns the compliance record for a single vehicle by registration number.
     */
    @Transactional(readOnly = true)
    public Optional<ComplianceRecordDTO> getRecordByRegistration(String regNo) {
        return vehicleRepository.findByRegistrationNumber(regNo)
                .map(this::buildRecord);
    }

    /**
     * Returns aggregated summary counts for the dashboard top cards.
     */
    @Transactional(readOnly = true)
    public ComplianceSummaryDTO getSummary() {
        List<ComplianceRecordDTO> records = getAllComplianceRecords();
        long total = records.size();

        long compliant    = records.stream().filter(r -> "COMPLIANT".equals(r.getOverallStatus())).count();
        long nonCompliant = records.stream().filter(r -> "NON_COMPLIANT".equals(r.getOverallStatus())).count();
        long expiredIns   = records.stream().filter(r -> "EXPIRED".equalsIgnoreCase(r.getInsuranceStatus())).count();
        long expiredPuc   = records.stream().filter(r -> "EXPIRED".equalsIgnoreCase(r.getPucStatus())
                                                      || "NON_COMPLIANT".equalsIgnoreCase(r.getPucStatus())).count();
        long pending      = records.stream().filter(r -> "PENDING_VERIFICATION".equalsIgnoreCase(r.getInsuranceStatus())
                                                      || "PENDING_APPROVAL".equalsIgnoreCase(r.getApplicationStatus())
                                                      || "PENDING_REVIEW".equalsIgnoreCase(r.getApplicationStatus())).count();
        long fraud        = records.stream().filter(r -> r.getFraudStatus() != null
                                                      && !"NONE".equals(r.getFraudStatus())
                                                      && !"Resolved".equalsIgnoreCase(r.getFraudStatus())).count();
        long blocked      = records.stream().filter(r -> "BLOCKED".equalsIgnoreCase(r.getPermitStatus())
                                                      || "EXPIRED".equalsIgnoreCase(r.getPermitStatus())).count();
        long aqiRestrict  = records.stream().filter(r -> r.getAqiZone() != null
                                                      && ("SEVERE".equalsIgnoreCase(r.getAqiZone())
                                                          || "VERY_POOR".equalsIgnoreCase(r.getAqiZone()))).count();
        long expiringSoon = records.stream().filter(r -> "EXPIRING_SOON".equals(r.getOverallStatus())).count();

        double rate = total == 0 ? 0.0 : (compliant * 100.0) / total;

        return ComplianceSummaryDTO.builder()
                .totalVehicles(total)
                .compliantVehicles(compliant)
                .nonCompliantVehicles(nonCompliant)
                .expiredInsurance(expiredIns)
                .expiredPUC(expiredPuc)
                .pendingVerification(pending)
                .fraudFlagged(fraud)
                .blockedPermits(blocked)
                .aqiRestricted(aqiRestrict)
                .expiringSoon(expiringSoon)
                .complianceRate(Math.round(rate * 10.0) / 10.0)
                .build();
    }

    /**
     * Generates a CSV string of all compliance records.
     */
    @Transactional(readOnly = true)
    public String exportComplianceReport() {
        List<ComplianceRecordDTO> records = getAllComplianceRecords();
        StringBuilder csv = new StringBuilder();
        
        // Header
        csv.append("Registration No,Owner,Score,Status,Insurance,PUC,Permit,Fraud,AQI Zone\n");
        
        for (ComplianceRecordDTO r : records) {
            csv.append(String.format("%s,%s,%d%%,%s,%s,%s,%s,%s,%s\n",
                r.getRegistrationNumber(),
                r.getOwnerName(),
                r.getComplianceScore(),
                r.getOverallStatus(),
                r.getInsuranceStatus(),
                r.getPucStatus(),
                r.getPermitStatus(),
                r.getFraudStatus(),
                r.getAqiZone() != null ? r.getAqiZone() : "N/A"
            ));
        }
        
        return csv.toString();
    }

    /**
     * Officer action: verify a vehicle's compliance and mark it COMPLIANT.
     * Sends a notification to the citizen.
     */
    @Transactional
    public Map<String, Object> verifyCompliance(Long vehicleId, String officerEmail, String ip) {
        Vehicle vehicle = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new RuntimeException("Vehicle not found: " + vehicleId));

        vehicle.setStatus("COMPLIANT");
        vehicleRepository.save(vehicle);

        if (vehicle.getOwner() != null) {
            notificationService.sendNotification(vehicle.getOwner(),
                    "Your vehicle " + vehicle.getRegistrationNumber() + " has been verified and marked COMPLIANT by the RTO Officer.",
                    "COMPLIANCE_VERIFIED");
        }

        auditLogService.log(officerEmail, "VERIFY_COMPLIANCE",
                "Vehicle:" + vehicle.getRegistrationNumber(), "COMPLIANT", ip,
                "Officer verified compliance for vehicle " + vehicle.getRegistrationNumber());

        return Map.of("message", "Vehicle marked COMPLIANT", "regNo", vehicle.getRegistrationNumber());
    }

    /**
     * Officer action: block a vehicle (mark NON_COMPLIANT).
     */
    @Transactional
    public Map<String, Object> blockVehicle(Long vehicleId, String reason, String officerEmail, String ip) {
        Vehicle vehicle = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new RuntimeException("Vehicle not found: " + vehicleId));

        vehicle.setStatus("NON_COMPLIANT");
        vehicleRepository.save(vehicle);

        if (vehicle.getOwner() != null) {
            notificationService.sendNotification(vehicle.getOwner(),
                    "Your vehicle " + vehicle.getRegistrationNumber() + " has been blocked due to non-compliance. Reason: " + reason,
                    "VEHICLE_BLOCKED");
        }

        auditLogService.log(officerEmail, "BLOCK_VEHICLE",
                "Vehicle:" + vehicle.getRegistrationNumber(), "NON_COMPLIANT", ip,
                "Vehicle blocked. Reason: " + reason);

        return Map.of("message", "Vehicle blocked", "regNo", vehicle.getRegistrationNumber());
    }

    /**
     * Officer action: request document re-upload from citizen.
     */
    @Transactional
    public Map<String, Object> requestReupload(Long vehicleId, String docType, String officerEmail, String ip) {
        Vehicle vehicle = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new RuntimeException("Vehicle not found: " + vehicleId));

        if (vehicle.getOwner() != null) {
            notificationService.sendNotification(vehicle.getOwner(),
                    "The RTO Officer has requested re-upload of your " + docType
                            + " for vehicle " + vehicle.getRegistrationNumber() + ". Please log in and re-upload.",
                    "DOCUMENT_REUPLOAD_REQUESTED");
        }

        auditLogService.log(officerEmail, "REQUEST_REUPLOAD",
                "Vehicle:" + vehicle.getRegistrationNumber(), "PENDING", ip,
                "Re-upload requested for: " + docType);

        return Map.of("message", "Re-upload notification sent", "docType", docType);
    }

    /**
     * Legacy method kept for backward compatibility with HomeController.
     */
    public boolean isVehicleCompliant(Long vehicleId) {
        Vehicle vehicle = vehicleRepository.findById(vehicleId).orElse(null);
        if (vehicle == null) return false;

        boolean hasValidInsurance = insuranceRepository.findByVehicleId(vehicleId).stream()
                .anyMatch(p -> "VERIFIED".equalsIgnoreCase(p.getStatus())
                            && p.getExpiryDate() != null
                            && p.getExpiryDate().isAfter(LocalDate.now()));

        Optional<PUCCertificate> latestPuc = pucRepository.findTopByVehicleIdOrderByTestDateDesc(vehicleId);
        boolean hasValidPuc = latestPuc.isPresent()
                && "PASS".equalsIgnoreCase(latestPuc.get().getResult())
                && latestPuc.get().getExpiryDate() != null
                && latestPuc.get().getExpiryDate().isAfter(LocalDate.now());

        return hasValidInsurance && hasValidPuc;
    }

    /**
     * Legacy method kept for backward compatibility with HomeController.
     */
    public Map<String, Double> getGlobalComplianceMetrics() {
        long totalVehicles = vehicleRepository.count();
        if (totalVehicles == 0) {
            return Map.of("insurance", 0.0, "puc", 0.0, "tax", 0.0, "permit", 0.0);
        }

        long validInsurance = vehicleRepository.findAll().stream()
                .filter(v -> insuranceRepository.findByVehicleId(v.getId()).stream()
                        .anyMatch(p -> "VERIFIED".equalsIgnoreCase(p.getStatus())
                                    && p.getExpiryDate() != null
                                    && p.getExpiryDate().isAfter(LocalDate.now())))
                .count();

        long validPuc = vehicleRepository.findAll().stream()
                .filter(v -> pucRepository.findTopByVehicleIdOrderByTestDateDesc(v.getId())
                        .map(p -> "PASS".equalsIgnoreCase(p.getResult())
                               && p.getExpiryDate() != null
                               && p.getExpiryDate().isAfter(LocalDate.now()))
                        .orElse(false))
                .count();

        return Map.of(
                "insurance", (validInsurance * 100.0) / totalVehicles,
                "puc",       (validPuc * 100.0) / totalVehicles,
                "tax",       75.5,
                "permit",    82.0
        );
    }

    // ─────────────────────────────────────────────────────────────────────────
    // PRIVATE HELPERS
    // ─────────────────────────────────────────────────────────────────────────

    private ComplianceRecordDTO buildRecord(Vehicle v) {
        LocalDate today = LocalDate.now();
        LocalDate warnDate = today.plusDays(EXPIRY_WARNING_DAYS);

        ComplianceRecordDTO.ComplianceRecordDTOBuilder b = ComplianceRecordDTO.builder()
                .vehicleId(v.getId())
                .registrationNumber(v.getRegistrationNumber())
                .manufacturer(v.getManufacturer())
                .model(v.getModel())
                .manufacturingYear(v.getManufacturingYear())
                .vehicleType(v.getFuelType())
                .ownerName(v.getOwner() != null ? v.getOwner().getFullName() : "N/A")
                .ownerEmail(v.getOwner() != null ? v.getOwner().getEmail() : null)
                .ownerPhone(v.getOwner() != null ? v.getOwner().getPhone() : null)
                .ownerAadhaar(v.getOwner() != null ? v.getOwner().getAadhaarNumber() : null)
                .officerAssigned("RTO Officer");

        // ── Insurance ──────────────────────────────────────────────────────
        List<InsurancePolicy> policies = insuranceRepository.findByVehicleId(v.getId());
        InsurancePolicy bestPolicy = policies.stream()
                .filter(p -> p.getExpiryDate() != null)
                .max(Comparator.comparing(InsurancePolicy::getExpiryDate))
                .orElse(null);

        if (bestPolicy != null) {
            b.insurancePolicyNumber(bestPolicy.getPolicyNumber())
             .insuranceProvider(bestPolicy.getInsuranceProvider())
             .insuranceExpiry(bestPolicy.getExpiryDate());

            if ("VERIFIED".equalsIgnoreCase(bestPolicy.getStatus()) && bestPolicy.getExpiryDate().isAfter(today)) {
                b.insuranceStatus("VERIFIED");
            } else if (bestPolicy.getExpiryDate().isBefore(today)) {
                b.insuranceStatus("EXPIRED");
            } else {
                b.insuranceStatus(bestPolicy.getStatus());
            }
        } else {
            b.insuranceStatus("NONE");
        }

        // ── PUC ───────────────────────────────────────────────────────────
        Optional<PUCCertificate> latestPuc = pucRepository.findTopByVehicleIdOrderByTestDateDesc(v.getId());
        if (latestPuc.isPresent()) {
            PUCCertificate puc = latestPuc.get();
            b.pucCertificateNumber(puc.getCertificateNumber())
             .pucResult(puc.getResult())
             .pucTestDate(puc.getTestDate())
             .pucExpiry(puc.getExpiryDate())
             .aqiZone(puc.getAqiZone());

            if ("FAIL".equalsIgnoreCase(puc.getResult())) {
                b.pucStatus("NON_COMPLIANT");
            } else if (puc.getExpiryDate() != null && puc.getExpiryDate().isBefore(today)) {
                b.pucStatus("EXPIRED");
            } else {
                b.pucStatus(puc.getStatus() != null ? puc.getStatus() : "ACTIVE");
            }
        } else {
            b.pucStatus("NONE");
        }

        // ── Permit ────────────────────────────────────────────────────────
        List<Permit> permits = permitRepository.findByVehicleId(v.getId());
        Permit latestPermit = permits.stream()
                .filter(p -> p.getExpiryDate() != null)
                .max(Comparator.comparing(Permit::getExpiryDate))
                .orElse(null);

        if (latestPermit != null) {
            b.permitNumber(latestPermit.getPermitNumber())
             .permitType(latestPermit.getPermitType())
             .permitExpiry(latestPermit.getExpiryDate());

            if (latestPermit.getExpiryDate().isBefore(today)) {
                b.permitStatus("EXPIRED");
            } else {
                b.permitStatus(latestPermit.getStatus() != null ? latestPermit.getStatus() : "ACTIVE");
            }
        } else {
            b.permitStatus("NONE");
        }

        // ── Fraud ─────────────────────────────────────────────────────────
        List<FraudCase> fraudCases = fraudCaseRepository.findByVehicleNo(v.getRegistrationNumber());
        FraudCase activeFraud = fraudCases.stream()
                .filter(f -> !"Resolved".equalsIgnoreCase(f.getStatus()))
                .max(Comparator.comparing(FraudCase::getReportedDate, Comparator.nullsLast(Comparator.naturalOrder())))
                .orElse(null);

        if (activeFraud != null) {
            b.fraudStatus(activeFraud.getStatus())
             .fraudFlagType(activeFraud.getFlagType())
             .fraudSeverity(activeFraud.getSeverity());
        } else {
            b.fraudStatus("NONE");
        }

        // ── Application ───────────────────────────────────────────────────
        if (v.getOwner() != null) {
            applicationRepository.findByUser(v.getOwner()).stream()
                    .filter(a -> v.getEngineNumber() != null && v.getEngineNumber().equals(a.getEngineNumber()))
                    .max(Comparator.comparing(Application::getSubmittedAt, Comparator.nullsLast(Comparator.naturalOrder())))
                    .ifPresent(app -> b.applicationId(app.getAppId()).applicationStatus(app.getStatus()));
        }

        // ── Compliance Score & Overall Status ─────────────────────────────
        ComplianceRecordDTO record = b.build();
        int score = computeScore(record, today, warnDate);
        record.setComplianceScore(score);
        record.setOverallStatus(computeOverallStatus(record, score, today, warnDate));
        record.setLastVerificationDate(today.format(DATE_FMT));

        return record;
    }

    private int computeScore(ComplianceRecordDTO r, LocalDate today, LocalDate warnDate) {
        int score = 100;

        // Insurance (-25 if expired/none, -10 if pending)
        if ("EXPIRED".equals(r.getInsuranceStatus()) || "NONE".equals(r.getInsuranceStatus())) score -= 25;
        else if ("PENDING_VERIFICATION".equals(r.getInsuranceStatus()) || "REJECTED".equals(r.getInsuranceStatus())) score -= 10;
        else if (r.getInsuranceExpiry() != null && r.getInsuranceExpiry().isBefore(warnDate)) score -= 5;

        // PUC (-25 if expired/fail/none)
        if ("EXPIRED".equals(r.getPucStatus()) || "NON_COMPLIANT".equals(r.getPucStatus()) || "NONE".equals(r.getPucStatus())) score -= 25;
        else if (r.getPucExpiry() != null && r.getPucExpiry().isBefore(warnDate)) score -= 5;

        // Fraud (-30 if open/escalated, -15 if blacklisted)
        if ("Open".equals(r.getFraudStatus()) || "Escalated".equals(r.getFraudStatus())) score -= 30;
        else if ("Blacklisted".equals(r.getFraudStatus())) score -= 15;

        // Permit (-10 if expired)
        if ("EXPIRED".equals(r.getPermitStatus())) score -= 10;

        // Application (-5 if rejected)
        if ("REJECTED".equals(r.getApplicationStatus())) score -= 5;

        return Math.max(0, score);
    }

    private String computeOverallStatus(ComplianceRecordDTO r, int score, LocalDate today, LocalDate warnDate) {
        // Hard non-compliant conditions
        if ("EXPIRED".equals(r.getInsuranceStatus())
                || "EXPIRED".equals(r.getPucStatus())
                || "NON_COMPLIANT".equals(r.getPucStatus())
                || "Open".equals(r.getFraudStatus())
                || "Escalated".equals(r.getFraudStatus())
                || "Blacklisted".equals(r.getFraudStatus())
                || "REJECTED".equals(r.getApplicationStatus())) {
            return "NON_COMPLIANT";
        }

        // Under review
        if ("PENDING_VERIFICATION".equals(r.getInsuranceStatus())
                || "PENDING_APPROVAL".equals(r.getApplicationStatus())
                || "PENDING_REVIEW".equals(r.getApplicationStatus())) {
            return "UNDER_REVIEW";
        }

        // Expiring soon
        boolean insExpiringSoon = r.getInsuranceExpiry() != null
                && r.getInsuranceExpiry().isAfter(today)
                && r.getInsuranceExpiry().isBefore(warnDate);
        boolean pucExpiringSoon = r.getPucExpiry() != null
                && r.getPucExpiry().isAfter(today)
                && r.getPucExpiry().isBefore(warnDate);
        if (insExpiringSoon || pucExpiringSoon) {
            return "EXPIRING_SOON";
        }

        return score >= 80 ? "COMPLIANT" : "NON_COMPLIANT";
    }

    @Transactional
    public Map<String, Object> verifyAllMinor(String officerEmail, String ip) {
        List<ComplianceRecordDTO> records = getAllComplianceRecords();
        List<Long> toVerify = records.stream()
                .filter(r -> !"COMPLIANT".equals(r.getOverallStatus()) && r.getComplianceScore() >= 80)
                .map(ComplianceRecordDTO::getVehicleId)
                .collect(Collectors.toList());

        int count = 0;
        for (Long id : toVerify) {
            verifyCompliance(id, officerEmail, ip);
            count++;
        }

        return Map.of("success", true, "verifiedCount", count, "message", "Verified " + count + " vehicles with minor issues.");
    }

    @Transactional
    public List<ComplianceCase> updateAndGetAllComplianceCases() {
        List<Vehicle> vehicles = vehicleRepository.findAll();
        List<InsurancePolicy> allPolicies = insuranceRepository.findAll();
        List<PUCCertificate> allPucs = pucRepository.findAll();
        List<TaxRecord> allTaxes = taxRecordRepository.findAll();

        Map<Long, List<InsurancePolicy>> policyMap = allPolicies.stream()
                .filter(p -> p.getVehicle() != null)
                .collect(Collectors.groupingBy(p -> p.getVehicle().getId()));

        Map<Long, List<PUCCertificate>> pucMap = allPucs.stream()
                .filter(p -> p.getVehicle() != null)
                .collect(Collectors.groupingBy(p -> p.getVehicle().getId()));

        Map<Long, List<TaxRecord>> taxMap = allTaxes.stream()
                .filter(p -> p.getVehicle() != null)
                .collect(Collectors.groupingBy(p -> p.getVehicle().getId()));

        List<ComplianceCase> cases = new ArrayList<>();
        for (Vehicle v : vehicles) {
            List<InsurancePolicy> policies = policyMap.getOrDefault(v.getId(), List.of());
            List<PUCCertificate> pucs = pucMap.getOrDefault(v.getId(), List.of());
            List<TaxRecord> taxes = taxMap.getOrDefault(v.getId(), List.of());

            ComplianceCase compCase = computeComplianceForVehicle(v, policies, pucs, taxes);
            cases.add(compCase);
        }
        return cases;
    }

    @Transactional
    public ComplianceCase recomputeComplianceForVehicle(Long vehicleId) {
        Vehicle v = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new RuntimeException("Vehicle not found: " + vehicleId));
        List<InsurancePolicy> policies = insuranceRepository.findByVehicleId(v.getId());
        List<PUCCertificate> pucs = pucRepository.findByVehicleId(v.getId());
        List<TaxRecord> taxes = taxRecordRepository.findByVehicleId(v.getId());

        return computeComplianceForVehicle(v, policies, pucs, taxes);
    }

    private ComplianceCase computeComplianceForVehicle(Vehicle v, List<InsurancePolicy> policies, List<PUCCertificate> pucs, List<TaxRecord> taxes) {
        LocalDate today = LocalDate.now();

        // 1. Insurance
        String insStatus = "EXPIRED";
        InsurancePolicy bestPolicy = policies.stream()
                .filter(p -> p.getExpiryDate() != null)
                .max(Comparator.comparing(InsurancePolicy::getExpiryDate))
                .orElse(null);
        if (bestPolicy != null) {
            if ("VERIFIED".equalsIgnoreCase(bestPolicy.getStatus()) && bestPolicy.getExpiryDate().isAfter(today)) {
                insStatus = "VALID";
            } else if ("PENDING".equalsIgnoreCase(bestPolicy.getStatus()) || "PENDING_VERIFICATION".equalsIgnoreCase(bestPolicy.getStatus())) {
                insStatus = "PENDING";
            } else if ("REJECTED".equalsIgnoreCase(bestPolicy.getStatus())) {
                insStatus = "REJECTED";
            } else {
                insStatus = "EXPIRED";
            }
        }

        // 2. PUC
        String pucStatus = "EXPIRED";
        PUCCertificate latestPuc = pucs.stream()
                .filter(c -> c.getTestDate() != null)
                .max(Comparator.comparing(PUCCertificate::getTestDate))
                .orElse(null);
        if (latestPuc != null) {
            if ("PASS".equalsIgnoreCase(latestPuc.getResult())) {
                if (latestPuc.getExpiryDate() != null && latestPuc.getExpiryDate().isAfter(today)) {
                    pucStatus = "VALID";
                } else {
                    pucStatus = "EXPIRED";
                }
            } else if ("FAIL".equalsIgnoreCase(latestPuc.getResult())) {
                pucStatus = "FAIL";
            } else {
                pucStatus = "PENDING";
            }
        }

        // 3. Tax
        String taxStatus = "EXPIRED";
        TaxRecord latestTax = taxes.stream()
                .filter(t -> t.getValidUntil() != null)
                .max(Comparator.comparing(TaxRecord::getValidUntil))
                .orElse(null);
        if (latestTax != null) {
            if (latestTax.getValidUntil().isAfter(today)) {
                taxStatus = "VALID";
            } else {
                taxStatus = "EXPIRED";
            }
        }

        // 4. Fitness (VALID if vehicle age <= 15 years, else EXPIRED)
        String fitnessStatus = "VALID";
        if (v.getManufacturingYear() != null && (today.getYear() - v.getManufacturingYear()) > 15) {
            fitnessStatus = "EXPIRED";
        }

        // Compute overall status and issues list
        String overallStatus = "COMPLIANT";
        List<String> issues = new ArrayList<>();

        if (!"VALID".equals(insStatus)) {
            issues.add("Insurance is " + insStatus);
        }
        if (!"VALID".equals(pucStatus)) {
            issues.add("PUC is " + pucStatus);
        }
        if (!"VALID".equals(taxStatus)) {
            issues.add("Tax is " + taxStatus);
        }
        if (!"VALID".equals(fitnessStatus)) {
            issues.add("Fitness is " + fitnessStatus);
        }

        // Check for open/escalated fraud cases - if present, mark NON_COMPLIANT
        List<FraudCase> fraudCases = fraudCaseRepository.findByVehicleNo(v.getRegistrationNumber());
        boolean hasActiveFraud = fraudCases.stream()
                .anyMatch(f -> "Open".equalsIgnoreCase(f.getStatus()) || "Escalated".equalsIgnoreCase(f.getStatus()));
        if (hasActiveFraud) {
            issues.add("Active Fraud Review Case");
        }

        if (hasActiveFraud || "FAIL".equals(pucStatus) || "REJECTED".equals(insStatus) || issues.size() > 1) {
            overallStatus = "NON_COMPLIANT";
        } else if (issues.size() == 1) {
            overallStatus = "PARTIAL";
        } else {
            overallStatus = "COMPLIANT";
        }

        // Find or create ComplianceCase
        ComplianceCase compCase = complianceCaseRepository.findByVehicleRegistrationNumber(v.getRegistrationNumber())
                .orElse(new ComplianceCase());

        compCase.setVehicleRegistrationNumber(v.getRegistrationNumber());
        compCase.setVehicleId(v.getId());
        compCase.setOwnerName(v.getOwner() != null ? v.getOwner().getFullName() : "N/A");
        compCase.setInsuranceStatus(insStatus);
        compCase.setPucStatus(pucStatus);
        compCase.setTaxStatus(taxStatus);
        compCase.setFitnessStatus(fitnessStatus);
        compCase.setOverallStatus(overallStatus);
        compCase.setLastChecked(LocalDateTime.now());
        compCase.setOpenIssues(issues);

        return complianceCaseRepository.save(compCase);
    }
}
