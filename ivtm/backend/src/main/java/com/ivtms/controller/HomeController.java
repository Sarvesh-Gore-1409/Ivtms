package com.ivtms.controller;

import com.ivtms.entity.Application;
import com.ivtms.entity.PUCCertificate;
import com.ivtms.entity.User;
import com.ivtms.repository.*;
import com.ivtms.security.RoleUtils;
import com.ivtms.dto.ApplicationDTO;
import jakarta.validation.Valid;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import com.ivtms.entity.Vehicle;
import com.ivtms.entity.Permit;
import com.ivtms.entity.Document;
import com.ivtms.entity.AuditLog;
import java.time.LocalDateTime;

import java.security.Principal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import org.springframework.data.domain.Page;
import java.util.Map;
import java.util.HashMap;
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
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Controller
public class HomeController {

    private static final Logger log = LoggerFactory.getLogger(HomeController.class);

    @Autowired
    private com.ivtms.service.RiskEngineService riskEngineService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private com.ivtms.repository.ComplianceCaseRepository complianceCaseRepository;

    @Autowired
    private com.ivtms.repository.AqiRecordRepository aqiRecordRepository;

    @Autowired
    private VehicleRepository vehicleRepository;

    @Autowired
    private PermitRepository permitRepository;

    @Autowired
    private ApplicationRepository applicationRepository;

    @Autowired
    private FraudCaseRepository fraudCaseRepository;

    @Autowired
    private TaxRecordRepository taxRecordRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private com.ivtms.service.AuditLogService auditLogService;

    @Autowired
    private InsurancePolicyRepository insuranceRepository;

    @Autowired
    private PUCCertificateRepository pucRepository;

    @Autowired
    private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;


    @GetMapping("/")
    public String index() {
        return "index";
    }

    @GetMapping("/home")
    public String home() {
        return "index";
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/register")
    public String register() {
        return "register";
    }

    @GetMapping("/about")
    public String about() {
        return "about";
    }

    @GetMapping("/contact")
    public String contact() {
        return "contact";
    }

    @GetMapping("/services")
    public String services() {
        return "services";
    }

    @GetMapping("/vehicle-registration")
    public String vehicleRegistration() {
        return "vehicle-registration";
    }

    @GetMapping("/insurance-tracking")
    public String insuranceTracking() {
        return "insurance-tracking";
    }

    @GetMapping("/puc-eco-status")
    public String pucEcoStatus() {
        return "puc-eco-status";
    }

    @GetMapping("/road-tax")
    public String roadTax() {
        return "road-tax";
    }

    @Autowired
    private com.ivtms.service.InsuranceService insuranceService;

    @Autowired
    private com.ivtms.service.PUCService pucService;

    @GetMapping("/insurance-mgmt")
    public String insuranceMgmt(Model model, Principal principal) {
        return "redirect:/citizen/insurance";
    }

    @GetMapping("/puc-mgmt")
    public String pucMgmt(Model model, Principal principal) {
        return "redirect:/citizen/puc-status";
    }

    @GetMapping("/dashboard/admin")
    public String adminDashboard(Model model, Principal principal) {
        if (principal == null) return "redirect:/login";
        User user = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (user == null) return "redirect:/login";
        if (!"admin".equals(RoleUtils.toPathSegment(user.getRole()))) {
            return "redirect:/dashboard/" + RoleUtils.toPathSegment(user.getRole());
        }
        
        model.addAttribute("user", user);
        model.addAttribute("totalVehicles", vehicleRepository.count());
        model.addAttribute("totalCitizens", userRepository.countByRole("CITIZEN"));
        model.addAttribute("pendingApplications", applicationRepository.countByStatus("PENDING_APPROVAL"));
        model.addAttribute("pendingFraud", fraudCaseRepository.countByStatus("Open"));
        model.addAttribute("allUsers", userRepository.findAll());
        model.addAttribute("systemLogs", auditLogService.getAllLogs());
        model.addAttribute("allApplications", applicationRepository.findAll());
        model.addAttribute("allFraudCases", fraudCaseRepository.findAll());
        
        double totalRevenue = taxRecordRepository.findAll().stream()
                .mapToDouble(tr -> tr.getAmountPaid() != null ? tr.getAmountPaid() : 0.0)
                .sum();
        model.addAttribute("totalRevenue", String.format("%.2f", totalRevenue));

        return "redirect:/management/overview";
    }

    @Autowired
    private com.ivtms.service.VehicleService vehicleService;

    @Autowired
    private com.ivtms.service.DocumentService documentService;

    @Autowired
    private com.ivtms.service.NotificationService notificationService;

    @Autowired
    private com.ivtms.service.FileStorageService fileStorageService;

    @Autowired
    private com.ivtms.repository.DocumentRepository documentRepository;

    @GetMapping("/citizen/{section}")
    public String citizenDashboard(@PathVariable String section, Model model, Principal principal) {
        if (principal == null) return "redirect:/login";
        User user = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (user == null) return "redirect:/login";
        String roleSegment = RoleUtils.toPathSegment(user.getRole());
        if (!"user".equals(roleSegment) && !"citizen".equals(roleSegment)) {
            return "redirect:/dashboard/" + roleSegment;
        }

        model.addAttribute("user", user);
        model.addAttribute("citizen", user);
        model.addAttribute("activeMenu", section);

        try {
            var vehicles = vehicleService.getVehiclesByOwnerId(user.getId());
            model.addAttribute("vehicles", vehicles);
            model.addAttribute("totalVehicles", vehicles.size());

            // Get user's applications
            List<Application> applications = applicationRepository.findByUser(user);
            applications.sort(Comparator.comparing(Application::getSubmittedAt, Comparator.nullsLast(Comparator.reverseOrder())));
            model.addAttribute("applications", applications);
            model.addAttribute("recentApplications", applications.stream().limit(5).toList());

            // Get user's permits and taxes
            java.util.List<com.ivtms.entity.Permit> permits = new java.util.ArrayList<>();
            java.util.List<com.ivtms.entity.TaxRecord> taxes = new java.util.ArrayList<>();
            for (com.ivtms.dto.VehicleDTO v : vehicles) {
                permits.addAll(permitRepository.findByVehicleId(v.getId()));
                taxes.addAll(taxRecordRepository.findByVehicleId(v.getId()));
            }
            model.addAttribute("permits", permits);
            model.addAttribute("taxes", taxes);
            model.addAttribute("taxRecords", taxes);

            // Get user's documents
            var documents = documentService.getUserDocuments(user.getId());
            model.addAttribute("documents", documents);

            // Summary stats
            long activeInsurances = insuranceRepository.findByVehicle_Owner_EmailIgnoreCase(user.getEmail()).stream()
                    .filter(p -> "VERIFIED".equals(p.getStatus()) && p.getExpiryDate().isAfter(java.time.LocalDate.now()))
                    .count();

            long validPUC = vehicles.stream()
                    .map(v -> pucRepository.findTopByVehicleIdOrderByTestDateDesc(v.getId()))
                    .filter(java.util.Optional::isPresent)
                    .map(java.util.Optional::get)
                    .filter(p -> "PASS".equalsIgnoreCase(p.getResult())
                            && "ACTIVE".equals(p.getStatus())
                            && p.getExpiryDate() != null
                            && p.getExpiryDate().isAfter(java.time.LocalDate.now()))
                    .count();

            model.addAttribute("activeInsurances", activeInsurances);
            model.addAttribute("validPUC", validPUC);
            model.addAttribute("validPucs", validPUC);

            long pendingApplications = applications.stream()
                    .filter(a -> a.getStatus() != null && (a.getStatus().toUpperCase(Locale.ROOT).contains("PENDING") || "ACTION_REQUIRED".equalsIgnoreCase(a.getStatus())))
                    .count();
            model.addAttribute("pendingApplications", pendingApplications);

            // Add notifications
            model.addAttribute("notifications", notificationService.getNotifications(user.getId()));

            // Section specific data
            if ("insurance".equals(section)) {
                var policies = insuranceService.getCitizenPolicies(user.getEmail());
                model.addAttribute("policies", policies);
                
                long activePoliciesCount = policies.stream().filter(p -> "VERIFIED".equals(p.getStatus())).count();
                long expiringSoonCount = policies.stream().filter(p -> p.getExpiryDate() != null && 
                        p.getExpiryDate().isBefore(java.time.LocalDate.now().plusDays(30)) && 
                        p.getExpiryDate().isAfter(java.time.LocalDate.now())).count();
                double totalPremiumPaid = policies.stream().mapToDouble(p -> p.getPremiumAmount() != null ? p.getPremiumAmount() : 0).sum();
                
                model.addAttribute("activePoliciesCount", activePoliciesCount);
                model.addAttribute("expiringSoonCount", expiringSoonCount);
                model.addAttribute("totalPremiumPaid", totalPremiumPaid);
                
                var claims = insuranceService.getCitizenClaims(user.getEmail());
                model.addAttribute("claims", claims);
            } else if ("puc-status".equals(section)) {
                java.util.List<com.ivtms.entity.PUCCertificate> allCerts = new java.util.ArrayList<>();
                java.util.Map<String, com.ivtms.entity.PUCCertificate> latestCertMap = new java.util.HashMap<>();
                
                for (var v : vehicles) {
                    var certs = pucService.getPUCHistory(v.getRegistrationNumber());
                    allCerts.addAll(certs);
                    
                    com.ivtms.entity.PUCCertificate latest = certs.stream()
                        .max(java.util.Comparator.comparing(com.ivtms.entity.PUCCertificate::getTestDate))
                        .orElse(null);
                    if (latest != null) {
                        latestCertMap.put(v.getRegistrationNumber(), latest);
                    }
                }
                
                model.addAttribute("certificates", allCerts);
                model.addAttribute("latestCertMap", latestCertMap);
                model.addAttribute("appointments", pucService.getUserAppointments(user.getEmail()));
            } else if ("pay-taxes".equals(section)) {
                long pendingTaxesCount = taxes.stream()
                        .filter(t -> !"PAID".equalsIgnoreCase(t.getStatus()))
                        .count();
                model.addAttribute("pendingTaxes", pendingTaxesCount);
            } else if ("apply-permit".equals(section)) {
                model.addAttribute("permitTypes", List.of("National Permit", "Tourist Permit", "State Goods Permit"));
            }

        } catch (Exception e) {
            model.addAttribute("vehicles", java.util.Collections.emptyList());
            model.addAttribute("applications", java.util.Collections.emptyList());
            model.addAttribute("permits", java.util.Collections.emptyList());
            model.addAttribute("taxes", java.util.Collections.emptyList());
            model.addAttribute("error", "Could not fetch dashboard data: " + e.getMessage());
        }

        return "citizen/" + section;
    }

    @GetMapping("/dashboard/user")
    public String userDashboard(Model model, Principal principal) {
        return "redirect:/citizen/overview";
    }

    @PostMapping("/citizen/apply-permit")
    @Transactional
    public String handleApplyPermit(
            @RequestParam("vehicleId") Long vehicleId,
            @RequestParam("permitType") String permitType,
            @RequestParam("purpose") String purpose,
            @RequestParam("startDate") String startDateStr,
            @RequestParam("endDate") String endDateStr,
            @RequestParam(value = "supportingDoc", required = false) org.springframework.web.multipart.MultipartFile supportingDoc,
            Principal principal
    ) {
        if (principal == null) return "redirect:/login";
        User user = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (user == null) return "redirect:/login";

        Vehicle vehicle = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new RuntimeException("Vehicle not found"));

        // Generate permit number
        String permitNumber = "PRM-" + java.util.UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        LocalDate startDate = LocalDate.parse(startDateStr);
        LocalDate endDate = LocalDate.parse(endDateStr);

        Permit permit = Permit.builder()
                .permitType(permitType)
                .permitNumber(permitNumber)
                .issueDate(startDate)
                .expiryDate(endDate)
                .areaOfOperation(permitType.contains("National") ? "All India" : "State Area")
                .status("Active")
                .vehicle(vehicle)
                .build();

        permitRepository.save(permit);

        // Upload supporting doc if exists
        if (supportingDoc != null && !supportingDoc.isEmpty()) {
            try {
                String docUrl = fileStorageService.storeFile(supportingDoc);
                com.ivtms.entity.Document d = new com.ivtms.entity.Document();
                d.setOwner(user);
                d.setVehicle(vehicle);
                d.setDocumentType("PERMIT_SUPPORTING_DOC");
                d.setDocumentNumber(permitNumber);
                d.setProvider("Citizen Upload");
                d.setUploadDate(LocalDateTime.now());
                d.setUploadedAt(LocalDateTime.now());
                d.setStatus("PENDING");
                d.setFileUrl(docUrl);
                d.setFileName(supportingDoc.getOriginalFilename());
                d.setFilePath("uploads/" + docUrl);
                d.setFileSize(supportingDoc.getSize());
                d.setActive(true);
                documentRepository.save(d);
            } catch (Exception e) {
                // Non-blocking upload failure
            }
        }

        // Audit Log
        auditLogService.log(
                user.getEmail(),
                "APPLY_PERMIT",
                "Permit:" + permitNumber,
                "ACTIVE",
                "127.0.0.1",
                "Applied for permit: " + permitType + " for vehicle: " + vehicle.getRegistrationNumber()
        );

        // Notification
        try {
            notificationService.sendNotification(
                    user,
                    "Your permit " + permitNumber + " for vehicle " + vehicle.getRegistrationNumber() + " has been successfully issued.",
                    "PERMIT_ISSUED"
            );
        } catch (Exception e) {
            // ignore
        }

        return "redirect:/citizen/apply-permit?success=true";
    }

    @Autowired
    private com.ivtms.service.ComplianceService complianceService;

    @GetMapping("/dashboard/rto")
    public String rtoDashboard(Model model, Principal principal) {
        if (principal == null) return "redirect:/login";
        User user = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (user == null) return "redirect:/login";
        if (!"rto".equals(RoleUtils.toPathSegment(user.getRole()))) {
            return "redirect:/dashboard/" + RoleUtils.toPathSegment(user.getRole());
        }

        model.addAttribute("user", user);
        model.addAttribute("pendingCount", applicationRepository.countByStatus("PENDING_APPROVAL") + applicationRepository.countByStatus("PENDING_REVIEW"));
        model.addAttribute("approvedCount", applicationRepository.countByStatus("APPROVED"));
        model.addAttribute("rejectedCount", applicationRepository.countByStatus("REJECTED"));
        model.addAttribute("actionRequiredCount", applicationRepository.countByStatus("ACTION_REQUIRED"));
        model.addAttribute("allApplications", applicationRepository.findAll());
        model.addAttribute("pendingApplications", applicationRepository.findByStatusIn(java.util.Arrays.asList("PENDING_APPROVAL", "PENDING_REVIEW", "ACTION_REQUIRED")));
        model.addAttribute("allFraudCases", fraudCaseRepository.findAll());
        model.addAttribute("allVehicles", vehicleRepository.findAll());
        model.addAttribute("allComplianceCases", complianceCaseRepository.findAll());
        model.addAttribute("allAqiRecords", aqiRecordRepository.findAll());
        model.addAttribute("permits", permitRepository.findAll());
        model.addAttribute("allAuditLogs", auditLogRepository.findAllByOrderByTimestampDesc());
        List<?> pendingIns = insuranceService.getPendingPolicies();
        model.addAttribute("pendingInsurancesCount", pendingIns != null ? pendingIns.size() : 0);
        model.addAttribute("complianceCasesCount", complianceCaseRepository.count());
        model.addAttribute("aqiAlertCount", aqiRecordRepository.findAll().stream().filter(a -> a.getAlertTriggered() != null && a.getAlertTriggered()).count());
        model.addAttribute("fleetVehiclesCount", vehicleRepository.count());
        model.addAttribute("recentApplicationsCount", applicationRepository.count());
        
        model.addAttribute("pendingPucCount", pucRepository.findByStatus("PENDING").size());
        model.addAttribute("activeUsersCount", userRepository.findAll().stream().filter(u -> "Active".equalsIgnoreCase(u.getStatus())).count());
        model.addAttribute("allInsurances", insuranceRepository.findAll());
        model.addAttribute("allPucs", pucRepository.findAll());
        
        // Fraud Analytics
        List<com.ivtms.entity.FraudCase> allCases = fraudCaseRepository.findAll();
        model.addAttribute("openFraudCount", allCases.stream().filter(c -> "Open".equalsIgnoreCase(c.getStatus())).count());
        model.addAttribute("escalatedFraudCount", allCases.stream().filter(c -> "Escalated".equalsIgnoreCase(c.getStatus())).count());
        model.addAttribute("resolvedFraudCount", allCases.stream().filter(c -> "Resolved".equalsIgnoreCase(c.getStatus())).count());
        model.addAttribute("blacklistedFraudCount", allCases.stream().filter(c -> "Blacklisted".equalsIgnoreCase(c.getStatus())).count());
        
        // Fraud Category Analytics (for Chart)
        model.addAttribute("stolenCount", allCases.stream().filter(c -> "Stolen Vehicle".equalsIgnoreCase(c.getFlagType())).count());
        model.addAttribute("fakeInsuranceCount", allCases.stream().filter(c -> "Fake Insurance".equalsIgnoreCase(c.getFlagType())).count());
        model.addAttribute("duplicateRCCount", allCases.stream().filter(c -> "Duplicate RC".equalsIgnoreCase(c.getFlagType())).count());
        model.addAttribute("otherFraudCount", allCases.stream().filter(c -> "Other".equalsIgnoreCase(c.getFlagType())).count());

        // Compliance Analytics (legacy metrics for charts)
        try {
            model.addAttribute("compliance", complianceService.getGlobalComplianceMetrics());
        } catch (Exception e) {
            model.addAttribute("compliance", java.util.Map.of("insurance", 0.0, "puc", 0.0, "tax", 0.0, "permit", 0.0));
        }

        // Full compliance summary for the Compliance section top cards
        try {
            model.addAttribute("complianceSummary", complianceService.getSummary());
        } catch (Exception e) {
            model.addAttribute("complianceSummary", null);
        }

        double totalRevenue = taxRecordRepository.findAll().stream()
                .mapToDouble(tr -> tr.getAmountPaid() != null ? tr.getAmountPaid() : 0.0)
                .sum();
        model.addAttribute("totalRevenue", totalRevenue);

        // PUC Compliance details for RTO
        List<com.ivtms.entity.PUCCertificate> allPuc = pucCertificateRepository.findAll();
        // Sort by test date descending
        allPuc.sort((c1, c2) -> {
            if (c1.getTestDate() == null) return 1;
            if (c2.getTestDate() == null) return -1;
            return c2.getTestDate().compareTo(c1.getTestDate());
        });
        model.addAttribute("allPucCertificates", allPuc);
        
        LocalDate todayVal = LocalDate.now();
        long expiredPuc = allPuc.stream()
                .filter(c -> c.getExpiryDate() != null && c.getExpiryDate().isBefore(todayVal))
                .count();
        long failedPuc = allPuc.stream()
                .filter(c -> "FAIL".equalsIgnoreCase(c.getResult()))
                .count();
        long soonToExpirePuc = allPuc.stream()
                .filter(c -> c.getExpiryDate() != null && c.getExpiryDate().isAfter(todayVal) && c.getExpiryDate().isBefore(todayVal.plusDays(30)))
                .count();
                
        model.addAttribute("expiredPucCount", expiredPuc);
        model.addAttribute("failedPucCount", failedPuc);
        model.addAttribute("soonToExpirePucCount", soonToExpirePuc);
        
        model.addAttribute("activeSection", "dashboard");
        return "dashboard-rto";
    }

    private User populateRtoBaseModel(Model model, Principal principal) {
        if (principal == null) return null;
        User user = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        model.addAttribute("user", user);
        
        long pendingIns = insuranceRepository.countPendingInsurances();
        model.addAttribute("pendingInsurancesCount", pendingIns);
        
        long pendingPuc = pucRepository.countByStatus("PENDING");
        model.addAttribute("pendingPucCount", pendingPuc);
        
        long openFraud = fraudCaseRepository.countByStatus("Open");
        model.addAttribute("openFraudCount", openFraud);
        
        return user;
    }

    @GetMapping("/dashboard")
    public String dashboardRedirect(org.springframework.security.core.Authentication auth) {
        if (auth == null) return "redirect:/login";
        
        java.util.Collection<? extends org.springframework.security.core.GrantedAuthority> authorities = 
            auth.getAuthorities();
        
        boolean isAdmin = authorities.stream()
            .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || 
                           a.getAuthority().equals("ROLE_SUPER_ADMIN"));
        boolean isRtoOfficer = authorities.stream()
            .anyMatch(a -> a.getAuthority().equals("ROLE_RTO") || 
                           a.getAuthority().equals("ROLE_RTO_OFFICER"));
        boolean isCitizen = authorities.stream()
            .anyMatch(a -> a.getAuthority().equals("ROLE_CITIZEN"));
        boolean isInspector = authorities.stream()
            .anyMatch(a -> a.getAuthority().equals("ROLE_PUC_INSPECTOR") || 
                           a.getAuthority().equals("ROLE_INSPECTOR"));
        
        if (isAdmin) return "redirect:/management/overview";
        if (isRtoOfficer) return "redirect:/dashboard/rto";
        if (isCitizen) return "redirect:/dashboard/user";
        if (isInspector) return "redirect:/inspector/dashboard";
        
        return "redirect:/login?error=no-role";
    }

    @org.springframework.web.bind.annotation.RequestMapping(value = "/access-denied", method = {org.springframework.web.bind.annotation.RequestMethod.GET, org.springframework.web.bind.annotation.RequestMethod.POST})
    public String accessDenied(Model model, org.springframework.security.core.Authentication auth) {
        model.addAttribute("username", 
            auth != null ? auth.getName() : "Unknown");
        model.addAttribute("requiredRole", "RTO_OFFICER or ADMIN");
        return "error/access-denied";
    }

    @GetMapping("/insurance-verification")
    public String insuranceVerification(
            @org.springframework.web.bind.annotation.RequestParam(value = "status", required = false) String status,
            @org.springframework.web.bind.annotation.RequestParam(value = "search", required = false) String search,
            Model model, Principal principal) {
        User user = populateRtoBaseModel(model, principal);
        if (user == null) return "redirect:/login";
        
        // Default to PENDING if status is not provided
        String activeStatus = (status == null) ? "PENDING" : status;
        
        model.addAttribute("status", activeStatus);
        model.addAttribute("search", search);
        
        List<com.ivtms.entity.InsurancePolicy> list = insuranceRepository.searchPoliciesWithVehicleAndOwner(
                activeStatus.isEmpty() ? null : activeStatus, 
                (search == null || search.isBlank()) ? null : search);
                
        model.addAttribute("allInsurances", list);
        model.addAttribute("activeSection", "insurance-verification");
        return "insurance-verification";
    }

    @PostMapping("/insurance-verification/{id}/verify")
    public String verifyInsurancePolicy(@PathVariable("id") Long id, Principal principal, org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes) {
        if (principal == null) return "redirect:/login";
        insuranceService.verifyPolicy(id, true, null);
        redirectAttributes.addFlashAttribute("successMessage", "Insurance policy verified successfully.");
        return "redirect:/insurance-verification";
    }

    @PostMapping("/insurance-verification/{id}/reject")
    public String rejectInsurancePolicy(@PathVariable("id") Long id, @RequestParam("reason") String reason, Principal principal, org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes) {
        if (principal == null) return "redirect:/login";
        insuranceService.verifyPolicy(id, false, reason);
        redirectAttributes.addFlashAttribute("successMessage", "Insurance policy rejected.");
        return "redirect:/insurance-verification";
    }

    @PostMapping("/insurance-verification/{id}/flag")
    public String flagInsurancePolicy(@PathVariable("id") Long id, @RequestParam("reason") String reason, Principal principal, org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes) {
        if (principal == null) return "redirect:/login";
        insuranceService.flagPolicy(id, reason);
        redirectAttributes.addFlashAttribute("successMessage", "Insurance policy flagged as suspicious.");
        return "redirect:/insurance-verification";
    }

    @GetMapping("/puc-verification")
    public String pucVerification(
            @org.springframework.web.bind.annotation.RequestParam(value = "result", required = false) String result,
            @org.springframework.web.bind.annotation.RequestParam(value = "status", required = false) String status,
            @org.springframework.web.bind.annotation.RequestParam(value = "fromDate", required = false) String fromDateStr,
            @org.springframework.web.bind.annotation.RequestParam(value = "toDate", required = false) String toDateStr,
            Model model, Principal principal) {
        User user = populateRtoBaseModel(model, principal);
        if (user == null) return "redirect:/login";
        
        LocalDate fromDate = null;
        LocalDate toDate = null;
        try {
            if (fromDateStr != null && !fromDateStr.isBlank()) fromDate = LocalDate.parse(fromDateStr);
            if (toDateStr != null && !toDateStr.isBlank()) toDate = LocalDate.parse(toDateStr);
        } catch (Exception e) {
            // ignore
        }
        
        model.addAttribute("result", result);
        model.addAttribute("status", status);
        model.addAttribute("fromDate", fromDateStr);
        model.addAttribute("toDate", toDateStr);
        
        List<com.ivtms.entity.PUCCertificate> list = pucRepository.searchCertificatesWithVehicleAndOwner(
                (result == null || result.isBlank()) ? null : result,
                (status == null || status.isBlank()) ? null : status,
                fromDate,
                toDate);
                
        model.addAttribute("allPucCertificates", list);
        
        LocalDate todayVal = LocalDate.now();
        long expiredPuc = pucRepository.countByStatus("EXPIRED");
        long failedPuc = pucRepository.countByResult("FAIL");
        long pendingPuc = pucRepository.countByStatus("PENDING");
        long soonToExpirePuc = pucRepository.countByExpiryDateBetween(todayVal.plusDays(1), todayVal.plusDays(30));
        
        model.addAttribute("expiredPucCount", expiredPuc);
        model.addAttribute("failedPucCount", failedPuc);
        model.addAttribute("soonToExpirePucCount", soonToExpirePuc);
        model.addAttribute("pendingPucCount", pendingPuc);
        model.addAttribute("activeSection", "puc-verification");
        return "puc-verification";
    }

    @PostMapping("/puc-verification/{id}/verify")
    public String verifyPucCertificate(@PathVariable("id") Long id, Principal principal, org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes) {
        if (principal == null) return "redirect:/login";
        pucService.overridePUCStatus(id, "ACTIVE", "PASS", principal.getName());
        redirectAttributes.addFlashAttribute("successMessage", "PUC certificate verified successfully.");
        return "redirect:/puc-verification";
    }

    @PostMapping("/puc-verification/{id}/reject")
    public String rejectPucCertificate(@PathVariable("id") Long id, @RequestParam("reason") String reason, Principal principal, org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes) {
        if (principal == null) return "redirect:/login";
        var cert = pucService.overridePUCStatus(id, "NON_COMPLIANT", "FAIL", principal.getName());
        cert.setRejectionReason(reason);
        pucRepository.save(cert);
        redirectAttributes.addFlashAttribute("successMessage", "PUC certificate rejected. Reason: " + reason);
        return "redirect:/puc-verification";
    }

    @PostMapping("/puc-verification/{id}/expire")
    public String expirePucCertificate(@PathVariable("id") Long id, Principal principal, org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes) {
        if (principal == null) return "redirect:/login";
        pucService.overridePUCStatus(id, "EXPIRED", "FAIL", principal.getName());
        redirectAttributes.addFlashAttribute("successMessage", "PUC certificate marked as expired.");
        return "redirect:/puc-verification";
    }

    @GetMapping("/compliance")
    public String compliance(
            @org.springframework.web.bind.annotation.RequestParam(value = "status", required = false) String status,
            Model model, Principal principal) {
        User user = populateRtoBaseModel(model, principal);
        if (user == null) return "redirect:/login";
        
        List<com.ivtms.entity.ComplianceCase> list = complianceService.updateAndGetAllComplianceCases();
        
        if (status != null && !status.isBlank()) {
            list = list.stream().filter(c -> status.equalsIgnoreCase(c.getOverallStatus())).toList();
        }
        
        model.addAttribute("allComplianceCases", list);
        model.addAttribute("complianceCasesCount", list.size());
        
        long totalCompliant = list.stream().filter(c -> "COMPLIANT".equalsIgnoreCase(c.getOverallStatus())).count();
        long totalNonCompliant = list.stream().filter(c -> "NON_COMPLIANT".equalsIgnoreCase(c.getOverallStatus())).count();
        long totalPartial = list.stream().filter(c -> "PARTIAL".equalsIgnoreCase(c.getOverallStatus())).count();
        
        model.addAttribute("totalCompliant", totalCompliant);
        model.addAttribute("totalNonCompliant", totalNonCompliant);
        model.addAttribute("totalPartial", totalPartial);

        try {
            model.addAttribute("compliance", complianceService.getGlobalComplianceMetrics());
        } catch (Exception e) {
            model.addAttribute("compliance", java.util.Map.of("insurance", 0.0, "puc", 0.0, "tax", 0.0, "permit", 0.0));
        }

        try {
            model.addAttribute("complianceSummary", complianceService.getSummary());
        } catch (Exception e) {
            model.addAttribute("complianceSummary", null);
        }

        if (status != null && "NON_COMPLIANT".equalsIgnoreCase(status)) {
            model.addAttribute("activeSection", "compliance-noncompliant");
        } else {
            model.addAttribute("activeSection", "compliance");
        }
        
        return "compliance";
    }

    @PostMapping("/compliance/{vehicleId}/check")
    public String runComplianceCheck(@PathVariable("vehicleId") Long vehicleId, Principal principal, org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes) {
        if (principal == null) return "redirect:/login";
        try {
            complianceService.recomputeComplianceForVehicle(vehicleId);
            redirectAttributes.addFlashAttribute("successMessage", "Compliance check completed successfully.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Error running compliance check: " + e.getMessage());
        }
        return "redirect:/compliance";
    }

    @GetMapping("/fraud-claims")
    public String fraudClaims(
            @org.springframework.web.bind.annotation.RequestParam(value = "fraudType", required = false) String fraudType,
            @org.springframework.web.bind.annotation.RequestParam(value = "minRiskScore", required = false) Integer minRiskScore,
            @org.springframework.web.bind.annotation.RequestParam(value = "status", required = false) String status,
            Model model, Principal principal) {
        User user = populateRtoBaseModel(model, principal);
        if (user == null) return "redirect:/login";
        
        model.addAttribute("fraudType", fraudType);
        model.addAttribute("minRiskScore", minRiskScore);
        model.addAttribute("status", status);
        
        Specification<com.ivtms.entity.FraudCase> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null && !status.isBlank()) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (fraudType != null && !fraudType.isBlank()) {
                predicates.add(cb.equal(root.get("flagType"), fraudType));
            }
            if (minRiskScore != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("riskScore"), minRiskScore));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        
        List<com.ivtms.entity.FraudCase> filteredList = fraudCaseRepository.findAll(spec);
        
        model.addAttribute("allFraudCases", filteredList);

        model.addAttribute("escalatedFraudCount", filteredList.stream().filter(c -> "Escalated".equalsIgnoreCase(c.getStatus())).count());
        model.addAttribute("resolvedFraudCount", filteredList.stream().filter(c -> "Resolved".equalsIgnoreCase(c.getStatus())).count());
        model.addAttribute("blacklistedFraudCount", filteredList.stream().filter(c -> "Blacklisted".equalsIgnoreCase(c.getStatus())).count());
        
        model.addAttribute("stolenCount", filteredList.stream().filter(c -> "Stolen Vehicle".equalsIgnoreCase(c.getFlagType())).count());
        model.addAttribute("fakeInsuranceCount", filteredList.stream().filter(c -> "Fake Insurance".equalsIgnoreCase(c.getFlagType())).count());
        model.addAttribute("duplicateRCCount", filteredList.stream().filter(c -> "Duplicate RC".equalsIgnoreCase(c.getFlagType())).count());
        model.addAttribute("otherFraudCount", filteredList.stream().filter(c -> "Other".equalsIgnoreCase(c.getFlagType())).count());

        model.addAttribute("activeSection", "fraud");
        return "fraud-claims";
    }

    @GetMapping("/aqi-monitoring")
    public String aqiMonitoring(Model model, Principal principal) {
        User user = populateRtoBaseModel(model, principal);
        if (user == null) return "redirect:/login";
        
        List<com.ivtms.entity.AqiRecord> list = java.util.Optional.ofNullable(aqiRecordRepository.findAll())
            .orElse(java.util.Collections.emptyList());
        model.addAttribute("allAqiRecords", list);
        model.addAttribute("aqiAlertCount", list.stream().filter(a -> a.getAlertTriggered() != null && a.getAlertTriggered()).count());
        
        model.addAttribute("activeSection", "aqi");
        return "aqi-monitoring";
    }

    @GetMapping("/fleet-registry")
    public String fleetRegistry(
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "fuelType", required = false) String fuelType,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "vehicleType", required = false) String vehicleType,
            Model model, Principal principal) {
        User user = populateRtoBaseModel(model, principal);
        if (user == null) return "redirect:/login";

        Pageable pageable = PageRequest.of(page, 20);

        Specification<com.ivtms.entity.Vehicle> spec = (root, query, cb) -> {
            if (query.getResultType() != Long.class && query.getResultType() != long.class) {
                root.fetch("owner", jakarta.persistence.criteria.JoinType.LEFT);
            }
            List<Predicate> predicates = new ArrayList<>();
            if (search != null && !search.isBlank()) {
                String searchPattern = "%" + search.toLowerCase() + "%";
                predicates.add(cb.or(
                    cb.like(cb.lower(root.get("registrationNumber")), searchPattern),
                    cb.like(cb.lower(root.get("manufacturer")), searchPattern),
                    cb.like(cb.lower(root.get("model")), searchPattern),
                    cb.like(cb.lower(root.join("owner", jakarta.persistence.criteria.JoinType.LEFT).get("fullName")), searchPattern)
                ));
            }
            if (fuelType != null && !fuelType.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("fuelType")), fuelType.toLowerCase()));
            }
            if (status != null && !status.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("operationalStatus")), status.toLowerCase()));
            }
            if (vehicleType != null && !vehicleType.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("vehicleType")), vehicleType.toLowerCase()));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<com.ivtms.entity.Vehicle> vehiclePage = vehicleRepository.findAll(spec, pageable);
        List<com.ivtms.entity.Vehicle> content = vehiclePage.getContent();

        List<Long> vehicleIds = content.stream().map(com.ivtms.entity.Vehicle::getId).collect(java.util.stream.Collectors.toList());
        List<com.ivtms.entity.InsurancePolicy> policies = vehicleIds.isEmpty() ? List.of() : insuranceRepository.findByVehicleIdIn(vehicleIds);
        List<com.ivtms.entity.PUCCertificate> pucs = vehicleIds.isEmpty() ? List.of() : pucRepository.findByVehicleIdIn(vehicleIds);

        Map<Long, com.ivtms.entity.InsurancePolicy> latestPolicyMap = new java.util.HashMap<>();
        for (com.ivtms.entity.InsurancePolicy p : policies) {
            if (p.getVehicle() != null) {
                Long vId = p.getVehicle().getId();
                latestPolicyMap.merge(vId, p, (existing, newP) -> 
                    newP.getExpiryDate() != null && (existing.getExpiryDate() == null || newP.getExpiryDate().isAfter(existing.getExpiryDate())) ? newP : existing);
            }
        }

        Map<Long, com.ivtms.entity.PUCCertificate> latestPucMap = new java.util.HashMap<>();
        for (com.ivtms.entity.PUCCertificate c : pucs) {
            if (c.getVehicle() != null) {
                Long vId = c.getVehicle().getId();
                latestPucMap.merge(vId, c, (existing, newC) -> {
                    if (newC.getTestDate() == null) return existing;
                    if (existing.getTestDate() == null) return newC;
                    return newC.getTestDate().isAfter(existing.getTestDate()) ? newC : existing;
                });
            }
        }

        List<VehicleRowDto> dtoList = new ArrayList<>();
        for (com.ivtms.entity.Vehicle v : content) {
            VehicleRowDto dto = new VehicleRowDto();
            dto.setId(v.getId());
            dto.setRegistrationNumber(v.getRegistrationNumber());
            dto.setManufacturerAndModel(v.getManufacturer() + " " + (v.getModel() != null ? v.getModel() : ""));
            dto.setFuelType(v.getFuelType());
            dto.setVehicleType(v.getVehicleType() != null ? v.getVehicleType() : "N/A");
            dto.setColor(v.getColor() != null ? v.getColor() : "N/A");
            dto.setManufacturingYear(v.getManufacturingYear());
            dto.setOwnerName(v.getOwner() != null ? v.getOwner().getFullName() : "N/A");
            dto.setOperationalStatus(v.getOperationalStatus() != null ? v.getOperationalStatus() : "ACTIVE");
            dto.setAssignedDepot(v.getAssignedDepot() != null ? v.getAssignedDepot() : "N/A");
            dto.setChassisNumber(v.getChassisNumber());

            // Insurance Status
            com.ivtms.entity.InsurancePolicy policy = latestPolicyMap.get(v.getId());
            String insStatus = "MISSING";
            if (policy != null) {
                if (policy.getExpiryDate() != null && policy.getExpiryDate().isBefore(java.time.LocalDate.now())) {
                    insStatus = "EXPIRED";
                } else if ("VERIFIED".equalsIgnoreCase(policy.getStatus())) {
                    insStatus = "VALID";
                }
            }
            dto.setInsuranceStatus(insStatus);

            // PUC Status
            com.ivtms.entity.PUCCertificate puc = latestPucMap.get(v.getId());
            String pStatus = "MISSING";
            if (puc != null) {
                if (puc.getExpiryDate() != null && puc.getExpiryDate().isBefore(java.time.LocalDate.now())) {
                    pStatus = "EXPIRED";
                } else if ("PASS".equalsIgnoreCase(puc.getResult()) && "ACTIVE".equalsIgnoreCase(puc.getStatus())) {
                    pStatus = "VALID";
                }
            }
            dto.setPucStatus(pStatus);

            dtoList.add(dto);
        }

        // Summary Statistics (unfiltered)
        long totalVehicles = vehicleRepository.count();
        long totalActive = vehicleRepository.countActiveVehicles();
        long totalSuspended = vehicleRepository.countSuspendedVehicles();
        long totalExpiredDocs = vehicleRepository.countVehiclesWithExpiredDocs(java.time.LocalDate.now());

        model.addAttribute("vehicles", dtoList);
        model.addAttribute("vehiclesPage", vehiclePage);
        model.addAttribute("currentPage", page);
        model.addAttribute("totalPages", vehiclePage.getTotalPages());
        model.addAttribute("totalCount", vehiclePage.getTotalElements());
        model.addAttribute("search", search);
        model.addAttribute("fuelType", fuelType);
        model.addAttribute("status", status);
        model.addAttribute("vehicleType", vehicleType);
        model.addAttribute("fuelTypeOptions", List.of("Petrol", "Diesel", "CNG", "Electric", "Hybrid"));
        model.addAttribute("vehicleTypeOptions", List.of("Two Wheeler", "Four Wheeler", "Commercial", "Heavy Vehicle"));
        model.addAttribute("statusOptions", List.of("ACTIVE", "INACTIVE", "SUSPENDED"));
        model.addAttribute("totalActive", totalActive);
        model.addAttribute("totalSuspended", totalSuspended);
        model.addAttribute("totalExpiredDocs", totalExpiredDocs);
        model.addAttribute("totalVehicles", totalVehicles);
        model.addAttribute("activeSection", "registry");
        return "fleet-registry";
    }

    @GetMapping("/fleet-registry/{id}")
    public String fleetDetails(@PathVariable("id") Long id, Model model, Principal principal) {
        User user = populateRtoBaseModel(model, principal);
        if (user == null) return "redirect:/login";

        com.ivtms.entity.Vehicle vehicle = vehicleRepository.findById(id)
                .orElseThrow(() -> new com.ivtms.exception.ResourceNotFoundException("Vehicle not found with id: " + id));

        // compute statuses
        com.ivtms.entity.InsurancePolicy policy = vehicle.getInsurancePolicies() != null && !vehicle.getInsurancePolicies().isEmpty() ? 
            vehicle.getInsurancePolicies().stream().max(Comparator.comparing(com.ivtms.entity.InsurancePolicy::getExpiryDate)).orElse(null) : null;
        
        String insStatus = "MISSING";
        if (policy != null) {
            if (policy.getExpiryDate() != null && policy.getExpiryDate().isBefore(LocalDate.now())) {
                insStatus = "EXPIRED";
            } else if ("VERIFIED".equalsIgnoreCase(policy.getStatus())) {
                insStatus = "VALID";
            }
        }

        com.ivtms.entity.PUCCertificate puc = vehicle.getPucCertificates() != null && !vehicle.getPucCertificates().isEmpty() ? 
            vehicle.getPucCertificates().stream().max((c1, c2) -> {
                if (c2.getTestDate() == null) return 1;
                if (c1.getTestDate() == null) return -1;
                return c1.getTestDate().compareTo(c2.getTestDate());
            }).orElse(null) : null;
            
        String pStatus = "MISSING";
        if (puc != null) {
            if (puc.getExpiryDate() != null && puc.getExpiryDate().isBefore(LocalDate.now())) {
                pStatus = "EXPIRED";
            } else if ("PASS".equalsIgnoreCase(puc.getResult()) && "ACTIVE".equalsIgnoreCase(puc.getStatus())) {
                pStatus = "VALID";
            }
        }

        model.addAttribute("vehicle", vehicle);
        model.addAttribute("insuranceStatus", insStatus);
        model.addAttribute("pucStatus", pStatus);
        model.addAttribute("latestPolicy", policy);
        model.addAttribute("latestPuc", puc);
        model.addAttribute("activeSection", "registry");
        return "fleet-detail";
    }

    @GetMapping("/fleet-registry/{id}/edit")
    public String fleetEditForm(@PathVariable("id") Long id, Model model, Principal principal) {
        User user = populateRtoBaseModel(model, principal);
        if (user == null) return "redirect:/login";

        com.ivtms.entity.Vehicle vehicle = vehicleRepository.findById(id)
                .orElseThrow(() -> new com.ivtms.exception.ResourceNotFoundException("Vehicle not found with id: " + id));

        model.addAttribute("vehicle", vehicle);
        model.addAttribute("fuelTypeOptions", List.of("Petrol", "Diesel", "CNG", "Electric", "Hybrid"));
        model.addAttribute("vehicleTypeOptions", List.of("Two Wheeler", "Four Wheeler", "Commercial", "Heavy Vehicle"));
        model.addAttribute("statusOptions", List.of("ACTIVE", "INACTIVE", "SUSPENDED"));
        model.addAttribute("activeSection", "registry");
        return "fleet-edit";
    }

    @PostMapping("/fleet-registry/{id}/edit")
    public String fleetEditSubmit(@PathVariable("id") Long id,
                                  @RequestParam("color") String color,
                                  @RequestParam("model") String modelName,
                                  @RequestParam("manufacturer") String manufacturer,
                                  @RequestParam("manufacturingYear") Integer manufacturingYear,
                                  @RequestParam("fuelType") String fuelType,
                                  @RequestParam("vehicleType") String vehicleType,
                                  @RequestParam("operationalStatus") String operationalStatus,
                                  @RequestParam("assignedDepot") String assignedDepot,
                                  @RequestParam("chassisNumber") String chassisNumber,
                                  @RequestParam("engineNumber") String engineNumber,
                                  org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes,
                                  Principal principal) {
        User user = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (user == null) return "redirect:/login";

        com.ivtms.entity.Vehicle vehicle = vehicleRepository.findById(id)
                .orElseThrow(() -> new com.ivtms.exception.ResourceNotFoundException("Vehicle not found with id: " + id));

        vehicle.setColor(color);
        vehicle.setModel(modelName);
        vehicle.setManufacturer(manufacturer);
        vehicle.setManufacturingYear(manufacturingYear);
        vehicle.setFuelType(fuelType);
        vehicle.setVehicleType(vehicleType);
        vehicle.setOperationalStatus(operationalStatus);
        vehicle.setAssignedDepot(assignedDepot);
        vehicle.setChassisNumber(chassisNumber);
        vehicle.setEngineNumber(engineNumber);

        vehicleRepository.save(vehicle);

        auditLogService.log(user.getEmail(), "UPDATE_VEHICLE", "Vehicle: " + vehicle.getRegistrationNumber(), "SUCCESS", "127.0.0.1", "Updated vehicle details from Fleet Registry");

        redirectAttributes.addFlashAttribute("successMessage", "Vehicle " + vehicle.getRegistrationNumber() + " updated successfully!");
        return "redirect:/fleet-registry";
    }

    @PostMapping("/fleet-registry/{id}/suspend")
    public String fleetSuspend(@PathVariable("id") Long id,
                               org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes,
                               Principal principal) {
        User user = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (user == null) return "redirect:/login";

        com.ivtms.entity.Vehicle vehicle = vehicleRepository.findById(id)
                .orElseThrow(() -> new com.ivtms.exception.ResourceNotFoundException("Vehicle not found with id: " + id));

        vehicle.setOperationalStatus("SUSPENDED");
        vehicleRepository.save(vehicle);

        auditLogService.log(user.getEmail(), "SUSPEND_VEHICLE", "Vehicle: " + vehicle.getRegistrationNumber(), "SUCCESS", "127.0.0.1", "Suspended vehicle operations via Fleet Registry");

        redirectAttributes.addFlashAttribute("successMessage", "Vehicle " + vehicle.getRegistrationNumber() + " suspended successfully!");
        return "redirect:/fleet-registry";
    }

    @GetMapping("/user-management")
    public String userManagement(
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "role", required = false) String role,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "page", defaultValue = "0") int page,
            Model model, Principal principal) {
        User currentUser = populateRtoBaseModel(model, principal);
        if (currentUser == null) return "redirect:/login";

        Pageable pageable = PageRequest.of(page, 20);

        Specification<User> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (search != null && !search.isBlank()) {
                String searchPattern = "%" + search.toLowerCase() + "%";
                predicates.add(cb.or(
                    cb.like(cb.lower(root.get("fullName")), searchPattern),
                    cb.like(cb.lower(root.get("email")), searchPattern)
                ));
            }
            if (role != null && !role.isBlank()) {
                predicates.add(cb.equal(root.get("role"), role));
            }
            if (status != null && !status.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("status")), status.toLowerCase()));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<User> usersPage = userRepository.findAll(spec, pageable);

        long activeCount = userRepository.countByStatus("Active") + userRepository.countByStatus("ACTIVE");
        long totalCount = userRepository.count();

        java.util.Map<String, Long> roleCounts = new java.util.HashMap<>();
        for (String r : List.of("ADMIN", "SUPER_ADMIN", "RTO_OFFICER", "CITIZEN", "PUC_INSPECTOR", "AUDITOR")) {
            long count = userRepository.countByRole(r);
            if ("RTO_OFFICER".equals(r)) {
                count += userRepository.countByRole("RTO");
            } else if ("PUC_INSPECTOR".equals(r)) {
                count += userRepository.countByRole("INSPECTOR");
            }
            roleCounts.put(r, count);
        }

        model.addAttribute("users", usersPage.getContent());
        model.addAttribute("usersPage", usersPage);
        model.addAttribute("currentPage", page);
        model.addAttribute("totalPages", usersPage.getTotalPages());
        model.addAttribute("totalCount", totalCount);
        model.addAttribute("activeCount", activeCount);
        model.addAttribute("roleCounts", roleCounts);
        model.addAttribute("search", search);
        model.addAttribute("role", role);
        model.addAttribute("status", status);
        model.addAttribute("roleOptions", List.of("ADMIN", "SUPER_ADMIN", "RTO_OFFICER", "CITIZEN", "PUC_INSPECTOR", "AUDITOR"));
        model.addAttribute("statusOptions", List.of("ACTIVE", "INACTIVE", "SUSPENDED"));
        model.addAttribute("activeSection", "users");
        return "user-management";
    }

    @GetMapping("/user-management/{id}")
    public String userDetails(@PathVariable("id") Long id, Model model, Principal principal) {
        User user = populateRtoBaseModel(model, principal);
        if (user == null) return "redirect:/login";

        User targetUser = userRepository.findById(id)
                .orElseThrow(() -> new com.ivtms.exception.ResourceNotFoundException("User not found with id: " + id));

        model.addAttribute("targetUser", targetUser);
        model.addAttribute("activeSection", "users");
        return "user-detail";
    }

    @GetMapping("/user-management/{id}/edit")
    public String userEditForm(@PathVariable("id") Long id, Model model, Principal principal) {
        User user = populateRtoBaseModel(model, principal);
        if (user == null) return "redirect:/login";

        User targetUser = userRepository.findById(id)
                .orElseThrow(() -> new com.ivtms.exception.ResourceNotFoundException("User not found with id: " + id));

        model.addAttribute("targetUser", targetUser);
        model.addAttribute("roleOptions", List.of("ADMIN", "SUPER_ADMIN", "RTO_OFFICER", "CITIZEN", "PUC_INSPECTOR", "AUDITOR"));
        model.addAttribute("activeSection", "users");
        return "user-edit";
    }

    @PostMapping("/user-management/{id}/edit")
    public String userEditSubmit(@PathVariable("id") Long id,
                                 @RequestParam("role") String role,
                                 @RequestParam("department") String department,
                                 @RequestParam("fullName") String fullName,
                                 @RequestParam("phone") String phone,
                                 org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes,
                                 Principal principal) {
        User user = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (user == null) return "redirect:/login";

        User targetUser = userRepository.findById(id)
                .orElseThrow(() -> new com.ivtms.exception.ResourceNotFoundException("User not found with id: " + id));

        targetUser.setRole(role);
        targetUser.setDepartment(department);
        targetUser.setFullName(fullName);
        targetUser.setPhone(phone);
        userRepository.save(targetUser);

        auditLogService.log(user.getEmail(), "UPDATE_USER_ROLE", "User: " + targetUser.getEmail(), "SUCCESS", "127.0.0.1", "Updated user " + targetUser.getEmail() + " details, assigned role: " + role);

        redirectAttributes.addFlashAttribute("successMessage", "User profile updated successfully!");
        return "redirect:/user-management";
    }

    @PostMapping("/user-management/{id}/deactivate")
    public String userDeactivate(@PathVariable("id") Long id,
                                 org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes,
                                 Principal principal) {
        User user = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (user == null) return "redirect:/login";

        User targetUser = userRepository.findById(id)
                .orElseThrow(() -> new com.ivtms.exception.ResourceNotFoundException("User not found with id: " + id));

        targetUser.setAccountStatus("INACTIVE");
        userRepository.save(targetUser);

        auditLogService.log(user.getEmail(), "DEACTIVATE_USER", "User: " + targetUser.getEmail(), "SUCCESS", "127.0.0.1", "Deactivated user account: " + targetUser.getEmail());

        redirectAttributes.addFlashAttribute("successMessage", "User account " + targetUser.getEmail() + " deactivated successfully.");
        return "redirect:/user-management";
    }

    @PostMapping("/user-management/{id}/activate")
    public String userActivate(@PathVariable("id") Long id,
                               org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes,
                               Principal principal) {
        User user = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (user == null) return "redirect:/login";

        User targetUser = userRepository.findById(id)
                .orElseThrow(() -> new com.ivtms.exception.ResourceNotFoundException("User not found with id: " + id));

        targetUser.setAccountStatus("ACTIVE");
        userRepository.save(targetUser);

        auditLogService.log(user.getEmail(), "ACTIVATE_USER", "User: " + targetUser.getEmail(), "SUCCESS", "127.0.0.1", "Reactivated user account: " + targetUser.getEmail());

        redirectAttributes.addFlashAttribute("successMessage", "User account " + targetUser.getEmail() + " reactivated successfully.");
        return "redirect:/user-management";
    }

    @PostMapping("/user-management/{id}/reset-password")
    public String userResetPassword(@PathVariable("id") Long id,
                                    org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes,
                                    Principal principal) {
        User user = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (user == null) return "redirect:/login";

        User targetUser = userRepository.findById(id)
                .orElseThrow(() -> new com.ivtms.exception.ResourceNotFoundException("User not found with id: " + id));

        String tempPassword = java.util.UUID.randomUUID().toString().substring(0, 8);
        targetUser.setPassword(passwordEncoder.encode(tempPassword));
        userRepository.save(targetUser);

        auditLogService.log(user.getEmail(), "RESET_PASSWORD", "User: " + targetUser.getEmail(), "SUCCESS", "127.0.0.1", "Reset password for user account: " + targetUser.getEmail());

        redirectAttributes.addFlashAttribute("successMessage", "Password reset successfully!");
        redirectAttributes.addFlashAttribute("tempPassword", tempPassword);
        redirectAttributes.addFlashAttribute("resetEmail", targetUser.getEmail());

        return "redirect:/user-management";
    }

    @GetMapping("/user-management/new")
    public String userCreateForm(Model model, Principal principal) {
        User user = populateRtoBaseModel(model, principal);
        if (user == null) return "redirect:/login";

        model.addAttribute("newUser", new User());
        model.addAttribute("roleOptions", List.of("ADMIN", "SUPER_ADMIN", "RTO_OFFICER", "CITIZEN", "PUC_INSPECTOR", "AUDITOR"));
        model.addAttribute("activeSection", "users");
        return "user-create";
    }

    @PostMapping("/user-management/new")
    public String userCreateSubmit(@RequestParam("fullName") String fullName,
                                   @RequestParam("email") String email,
                                   @RequestParam("password") String password,
                                   @RequestParam("role") String role,
                                   @RequestParam("department") String department,
                                   @RequestParam("phone") String phone,
                                   org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes,
                                   Principal principal) {
        User user = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (user == null) return "redirect:/login";

        if (fullName.isBlank() || email.isBlank() || password.isBlank() || role.isBlank()) {
            redirectAttributes.addFlashAttribute("errorMessage", "All required fields must be filled!");
            return "redirect:/user-management/new";
        }

        if (userRepository.existsByEmail(email)) {
            redirectAttributes.addFlashAttribute("errorMessage", "Email / Username already exists!");
            return "redirect:/user-management/new";
        }

        User newUser = User.builder()
                .fullName(fullName)
                .email(email)
                .password(passwordEncoder.encode(password))
                .role(role)
                .department(department)
                .phone(phone)
                .status("ACTIVE")
                .createdAt(LocalDateTime.now())
                .build();

        userRepository.save(newUser);

        auditLogService.log(user.getEmail(), "CREATE_USER", "User: " + email, "SUCCESS", "127.0.0.1", "Created new user account: " + email + " with role: " + role);

        redirectAttributes.addFlashAttribute("successMessage", "New user " + email + " created successfully!");
        return "redirect:/user-management";
    }

    @GetMapping("/audit-logs")
    public String auditLogs(
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "action", required = false) String action,
            @RequestParam(value = "user", required = false) String user,
            @RequestParam(value = "startDate", required = false) String startDate,
            @RequestParam(value = "endDate", required = false) String endDate,
            Model model, Principal principal) {
        User currentUser = populateRtoBaseModel(model, principal);
        if (currentUser == null) return "redirect:/login";

        Pageable pageable = PageRequest.of(page, 20, Sort.by("timestamp").descending());

        Specification<AuditLog> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (action != null && !action.isBlank()) {
                predicates.add(cb.equal(root.get("action"), action));
            }
            if (user != null && !user.isBlank()) {
                String userPattern = "%" + user.toLowerCase() + "%";
                predicates.add(cb.or(
                    cb.like(cb.lower(root.get("userEmail")), userPattern),
                    cb.like(cb.lower(root.get("performedBy")), userPattern)
                ));
            }
            if (startDate != null && !startDate.isBlank()) {
                try {
                    LocalDateTime start = LocalDate.parse(startDate).atStartOfDay();
                    predicates.add(cb.greaterThanOrEqualTo(root.get("timestamp"), start));
                } catch (Exception e) {
                    // ignore
                }
            }
            if (endDate != null && !endDate.isBlank()) {
                try {
                    LocalDateTime end = LocalDate.parse(endDate).atTime(23, 59, 59);
                    predicates.add(cb.lessThanOrEqualTo(root.get("timestamp"), end));
                } catch (Exception e) {
                    // ignore
                }
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<AuditLog> logPage = auditLogRepository.findAll(spec, pageable);

        model.addAttribute("logsPage", logPage);
        model.addAttribute("logs", logPage.getContent());
        model.addAttribute("currentPage", page);
        model.addAttribute("totalPages", logPage.getTotalPages());
        model.addAttribute("totalCount", logPage.getTotalElements());

        model.addAttribute("action", action);
        model.addAttribute("userFilter", user);
        model.addAttribute("startDate", startDate);
        model.addAttribute("endDate", endDate);

        model.addAttribute("actionTypes", List.of("CREATE", "UPDATE", "DELETE", "APPROVE", "REJECT", "LOGIN", "LOGOUT", "UPDATE_SETTINGS", "APPLY_PERMIT"));
        model.addAttribute("activeSection", "audit");
        return "audit-logs";
    }

    @GetMapping("/applications")
    public String applications(
            @org.springframework.web.bind.annotation.RequestParam(value = "status", required = false) String status,
            @org.springframework.web.bind.annotation.RequestParam(value = "riskLevel", required = false) String riskLevel,
            @org.springframework.web.bind.annotation.RequestParam(value = "fromDate", required = false) String fromDate,
            @org.springframework.web.bind.annotation.RequestParam(value = "toDate", required = false) String toDate,
            @org.springframework.web.bind.annotation.RequestParam(value = "applicationType", required = false) String applicationType,
            Model model, Principal principal) {
        User user = populateRtoBaseModel(model, principal);
        if (user == null) return "redirect:/login";
        
        model.addAttribute("status", status);
        model.addAttribute("riskLevel", riskLevel);
        model.addAttribute("fromDate", fromDate);
        model.addAttribute("toDate", toDate);
        model.addAttribute("applicationType", applicationType);
        
        Specification<com.ivtms.entity.Application> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null && !status.isBlank()) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (applicationType != null && !applicationType.isBlank()) {
                predicates.add(cb.equal(root.get("type"), applicationType));
            }
            if (riskLevel != null && !riskLevel.isBlank()) {
                if ("LOW".equalsIgnoreCase(riskLevel)) {
                    predicates.add(cb.or(
                        cb.lessThanOrEqualTo(root.get("fraudRiskScore"), 30),
                        cb.isNull(root.get("fraudRiskScore"))
                    ));
                } else if ("MEDIUM".equalsIgnoreCase(riskLevel)) {
                    predicates.add(cb.and(
                        cb.greaterThan(root.get("fraudRiskScore"), 30),
                        cb.lessThanOrEqualTo(root.get("fraudRiskScore"), 70)
                    ));
                } else if ("HIGH".equalsIgnoreCase(riskLevel) || "CRITICAL".equalsIgnoreCase(riskLevel)) {
                    predicates.add(cb.greaterThan(root.get("fraudRiskScore"), 70));
                }
            }
            if (fromDate != null && !fromDate.isBlank()) {
                try {
                    java.time.LocalDateTime start = java.time.LocalDateTime.parse(fromDate + "T00:00:00");
                    predicates.add(cb.greaterThanOrEqualTo(root.get("submittedAt"), start));
                } catch (Exception e) {
                    // ignore
                }
            }
            if (toDate != null && !toDate.isBlank()) {
                try {
                    java.time.LocalDateTime end = java.time.LocalDateTime.parse(toDate + "T23:59:59");
                    predicates.add(cb.lessThanOrEqualTo(root.get("submittedAt"), end));
                } catch (Exception e) {
                    // ignore
                }
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        
        List<com.ivtms.entity.Application> filteredApps = applicationRepository.findAll(spec);
        
        var sortedApps = new java.util.ArrayList<>(filteredApps);
        sortedApps.sort((a1, a2) -> {
            if (a1.getSubmittedAt() == null) return 1;
            if (a2.getSubmittedAt() == null) return -1;
            return a2.getSubmittedAt().compareTo(a1.getSubmittedAt());
        });
        model.addAttribute("allApplications", sortedApps);
        model.addAttribute("recentApplicationsCount", sortedApps.size());
        model.addAttribute("pendingApplications", sortedApps.stream().filter(a -> "PENDING_APPROVAL".equalsIgnoreCase(a.getStatus()) || "PENDING_REVIEW".equalsIgnoreCase(a.getStatus()) || "ACTION_REQUIRED".equalsIgnoreCase(a.getStatus())).toList());
        
        model.addAttribute("activeSection", "applications");
        return "applications";
    }

    @GetMapping("/system-settings")
    public String rtoSettingsAlias(Model model, Principal principal) {
        User user = populateRtoBaseModel(model, principal);
        if (user == null) return "redirect:/login";
        model.addAttribute("activeSection", "settings");
        return "dashboard-rto";
    }

    @GetMapping("/dashboard/rto/insurance")
    public String rtoInsurance() {
        return "redirect:/insurance-verification";
    }

    @GetMapping("/dashboard/rto/puc")
    public String rtoPuc() {
        return "redirect:/puc-verification";
    }

    @GetMapping("/dashboard/rto/compliance")
    public String rtoCompliance() {
        return "redirect:/compliance";
    }

    @GetMapping("/dashboard/rto/fraud")
    public String rtoFraud() {
        return "redirect:/fraud-claims";
    }

    @GetMapping("/dashboard/rto/aqi")
    public String rtoAqi() {
        return "redirect:/aqi-monitoring";
    }

    @GetMapping("/dashboard/rto/registry")
    public String rtoRegistry() {
        return "redirect:/fleet-registry";
    }

    @GetMapping("/dashboard/rto/reports")
    public String rtoReports() {
        return "redirect:/compliance";
    }

    @GetMapping("/dashboard/rto/users")
    public String rtoUsers() {
        return "redirect:/user-management";
    }

    @GetMapping("/dashboard/rto/audit")
    public String rtoAudit() {
        return "redirect:/audit-logs";
    }

    @GetMapping("/dashboard/rto/settings")
    public String rtoSettings() {
        return "redirect:/system-settings";
    }


    @Autowired
    private PUCCertificateRepository pucCertificateRepository;

    @GetMapping({"/dashboard/inspector", "/dashboard/inspector/{section}"})
    public String inspectorDashboardRedirect() {
        return "redirect:/inspector/dashboard";
    }

    @GetMapping("/search")
    public String globalSearch(@org.springframework.web.bind.annotation.RequestParam String query, Model model, Principal principal) {
        if (principal != null) {
            User user = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
            model.addAttribute("user", user);
        }
        model.addAttribute("searchQuery", query);
        model.addAttribute("applicationResults",
            applicationRepository.findByOwnerNameContainingIgnoreCaseOrAppIdContainingIgnoreCase(query, query));
        model.addAttribute("vehicleResults",
            vehicleRepository.findByRegistrationNumberContainingIgnoreCaseOrOwnerNameContainingIgnoreCase(query, query));
        model.addAttribute("userResults",
            userRepository.findByFullNameContainingIgnoreCaseOrUsernameContainingIgnoreCase(query, query));
        return "search-results";
    }

    @GetMapping("/citizen/applications/{id}/reapply")
    public String showReapplyForm(@PathVariable("id") Long id, Model model, Principal principal) {
        if (principal == null) {
            return "redirect:/login";
        }

        User currentUser = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (currentUser == null) {
            return "redirect:/login";
        }

        Application app = applicationRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Invalid application ID: " + id));

        if (!app.getUser().getId().equals(currentUser.getId())) {
            return "redirect:/citizen/applications";
        }
        if (!"REJECTED".equalsIgnoreCase(app.getStatus())) {
            return "redirect:/citizen/applications";
        }

        model.addAttribute("user", currentUser);

        ApplicationDTO dto = ApplicationDTO.builder()
                .applicantName(app.getApplicantName())
                .userId(currentUser.getId())
                .aadhaarNumber(app.getAadhaarNumber())
                .phoneNumber(app.getPhoneNumber())
                .email(currentUser.getEmail())
                .dob(app.getDob())
                .gender(app.getGender())
                .address(app.getAddress())
                .city(app.getCity())
                .state(app.getState())
                .pincode(app.getPincode())
                .country(app.getCountry())
                .vehicleType(app.getVehicleType())
                .vehicleCategory(app.getVehicleCategory())
                .vehicleModel(app.getVehicleModel())
                .manufacturer(app.getManufacturer())
                .engineNumber(app.getEngineNumber())
                .chassisNumber(app.getChassisNumber())
                .manufacturingYear(app.getManufacturingYear())
                .fuelType(app.getFuelType())
                .vehicleColor(app.getVehicleColor())
                .seatingCapacity(app.getSeatingCapacity())
                .identityProofUrl(app.getIdentityProofUrl())
                .addressProofUrl(app.getAddressProofUrl())
                .insuranceDocUrl(app.getInsuranceDocUrl())
                .pucDocUrl(app.getPucDocUrl())
                .vehicleInvoiceUrl(app.getVehicleInvoiceUrl())
                .parentApplicationId(app.getId())
                .type("Re-Application")
                .build();

        model.addAttribute("applicationForm", dto);
        model.addAttribute("isOfficer", false);
        model.addAttribute("actionUrl", "/citizen/applications/reapply");
        return "applications-new";
    }

    @PostMapping("/citizen/applications/reapply")
    @Transactional
    public String handleReapplySubmission(
            @Valid @ModelAttribute("applicationForm") ApplicationDTO dto,
            BindingResult result,
            Principal principal,
            Model model,
            org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes
    ) {
        if (principal == null) {
            return "redirect:/login";
        }

        User loggedInUser = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (loggedInUser == null) {
            return "redirect:/login";
        }

        Application parentApp = null;
        if (dto.getParentApplicationId() != null) {
            parentApp = applicationRepository.findById(dto.getParentApplicationId()).orElse(null);
        }

        if ((dto.getIdentityProof() == null || dto.getIdentityProof().isEmpty()) && (parentApp == null || parentApp.getIdentityProofUrl() == null)) {
            result.rejectValue("identityProof", "NotEmpty", "Aadhaar/ID Proof document is required.");
        }
        if ((dto.getAddressProof() == null || dto.getAddressProof().isEmpty()) && (parentApp == null || parentApp.getAddressProofUrl() == null)) {
            result.rejectValue("addressProof", "NotEmpty", "Address Proof document is required.");
        }
        if ((dto.getInsuranceDoc() == null || dto.getInsuranceDoc().isEmpty()) && (parentApp == null || parentApp.getInsuranceDocUrl() == null)) {
            result.rejectValue("insuranceDoc", "NotEmpty", "Insurance Certificate document is required.");
        }

        if (result.hasErrors()) {
            model.addAttribute("user", loggedInUser);
            model.addAttribute("isOfficer", false);
            model.addAttribute("actionUrl", "/citizen/applications/reapply");
            return "applications-new";
        }

        try {
            String idUrl = (dto.getIdentityProof() != null && !dto.getIdentityProof().isEmpty()) ?
                    fileStorageService.storeFile(dto.getIdentityProof()) : (parentApp != null ? parentApp.getIdentityProofUrl() : null);

            String addrUrl = (dto.getAddressProof() != null && !dto.getAddressProof().isEmpty()) ?
                    fileStorageService.storeFile(dto.getAddressProof()) : (parentApp != null ? parentApp.getAddressProofUrl() : null);

            String insUrl = (dto.getInsuranceDoc() != null && !dto.getInsuranceDoc().isEmpty()) ?
                    fileStorageService.storeFile(dto.getInsuranceDoc()) : (parentApp != null ? parentApp.getInsuranceDocUrl() : null);

            String pucUrl = (dto.getPucDoc() != null && !dto.getPucDoc().isEmpty()) ?
                    fileStorageService.storeFile(dto.getPucDoc()) : (parentApp != null ? parentApp.getPucDocUrl() : null);

            String invoiceUrl = (dto.getVehicleInvoice() != null && !dto.getVehicleInvoice().isEmpty()) ?
                    fileStorageService.storeFile(dto.getVehicleInvoice()) : (parentApp != null ? parentApp.getVehicleInvoiceUrl() : null);

            String cleanChassis = dto.getChassisNumber().trim().toUpperCase();
            Vehicle vehicle = vehicleRepository.findByChassisNumber(cleanChassis).stream()
                    .findFirst()
                    .orElse(null);

            if (vehicle == null) {
                vehicle = Vehicle.builder()
                        .registrationNumber("TEMP-" + cleanChassis)
                        .manufacturer(dto.getManufacturer().trim())
                        .model(dto.getVehicleModel().trim())
                        .manufacturingYear(Integer.parseInt(dto.getManufacturingYear().trim()))
                        .engineNumber(dto.getEngineNumber().trim().toUpperCase())
                        .chassisNumber(cleanChassis)
                        .fuelType(dto.getFuelType())
                        .vehicleCategory(dto.getVehicleCategory())
                        .color(dto.getVehicleColor().trim())
                        .seatingCapacity(dto.getSeatingCapacity())
                        .status("PENDING")
                        .owner(loggedInUser)
                        .build();
            } else {
                vehicle.setManufacturer(dto.getManufacturer().trim());
                vehicle.setModel(dto.getVehicleModel().trim());
                vehicle.setManufacturingYear(Integer.parseInt(dto.getManufacturingYear().trim()));
                vehicle.setEngineNumber(dto.getEngineNumber().trim().toUpperCase());
                vehicle.setFuelType(dto.getFuelType());
                vehicle.setVehicleCategory(dto.getVehicleCategory());
                vehicle.setColor(dto.getVehicleColor().trim());
                vehicle.setSeatingCapacity(dto.getSeatingCapacity());
            }
            Vehicle savedVehicle = vehicleRepository.save(vehicle);

            String generatedAppId = "APP-" + System.currentTimeMillis();
            Application newApp = Application.builder()
                    .appId(generatedAppId)
                    .applicantName(dto.getApplicantName().trim())
                    .type("Re-Application")
                    .status("PENDING_REVIEW")
                    .submittedAt(LocalDateTime.now())
                    .dob(dto.getDob())
                    .gender(dto.getGender())
                    .address(dto.getAddress().trim())
                    .city(dto.getCity().trim())
                    .state(dto.getState().trim())
                    .pincode(dto.getPincode().trim())
                    .country(dto.getCountry() != null ? dto.getCountry().trim() : "India")
                    .aadhaarNumber(dto.getAadhaarNumber().trim())
                    .phoneNumber(dto.getPhoneNumber().trim())
                    .manufacturer(dto.getManufacturer().trim())
                    .vehicleModel(dto.getVehicleModel().trim())
                    .vehicleType(dto.getVehicleType())
                    .vehicleCategory(dto.getVehicleCategory())
                    .fuelType(dto.getFuelType())
                    .chassisNumber(cleanChassis)
                    .engineNumber(dto.getEngineNumber().trim().toUpperCase())
                    .manufacturingYear(dto.getManufacturingYear().trim())
                    .vehicleColor(dto.getVehicleColor().trim())
                    .seatingCapacity(dto.getSeatingCapacity())
                    .identityProofUrl(idUrl)
                    .addressProofUrl(addrUrl)
                    .insuranceDocUrl(insUrl)
                    .pucDocUrl(pucUrl)
                    .vehicleInvoiceUrl(invoiceUrl)
                    .user(loggedInUser)
                    .vehicle(savedVehicle)
                    .complianceStatus("PENDING")
                    .parentApplicationId(dto.getParentApplicationId())
                    .build();

            newApp.setFraudRiskScore(riskEngineService.calculateRiskScore(newApp));

            Application savedApp = applicationRepository.save(newApp);

            saveDocumentForApp(savedApp.getId(), "AADHAAR_PROOF", idUrl, dto.getAadhaarNumber(), "UIDAI", loggedInUser, savedVehicle);
            saveDocumentForApp(savedApp.getId(), "ADDRESS_PROOF", addrUrl, "ADDR-PROOF", "Govt", loggedInUser, savedVehicle);
            saveDocumentForApp(savedApp.getId(), "INSURANCE_CERTIFICATE", insUrl, "INS-PROOF", "Insurance Co", loggedInUser, savedVehicle);
            if (pucUrl != null) {
                saveDocumentForApp(savedApp.getId(), "PUC_CERTIFICATE", pucUrl, "PUC-PROOF", "RTO Center", loggedInUser, savedVehicle);
            }
            if (invoiceUrl != null) {
                saveDocumentForApp(savedApp.getId(), "SALE_INVOICE", invoiceUrl, "INV-PROOF", dto.getManufacturer() != null ? dto.getManufacturer() : "Manufacturer", loggedInUser, savedVehicle);
            }

            try {
                notificationService.sendNotification(
                        loggedInUser,
                        "Your reapplication " + savedApp.getAppId() + " has been submitted successfully and is under review.",
                        "APPLICATION_SUBMITTED"
                );
                notificationService.broadcastNewApplication(
                        savedApp.getAppId(),
                        savedApp.getApplicantName(),
                        savedApp.getType(),
                        savedApp.getFraudRiskScore()
                );
            } catch (Exception ne) {
                log.warn("Non-fatal broadcast notification error: {}", ne.getMessage());
            }

            auditLogService.log(
                    loggedInUser.getEmail(),
                    "RESUBMIT_APPLICATION",
                    "Application:" + savedApp.getAppId(),
                    "PENDING_REVIEW",
                    "127.0.0.1",
                    "Reapplied for vehicle registration from rejected application ID: " + dto.getParentApplicationId()
            );

            redirectAttributes.addFlashAttribute("successMessage", 
                    "Your reapplication has been submitted successfully with ID " + savedApp.getAppId() + " and is now under review.");

            return "redirect:/citizen/applications";

        } catch (Exception e) {
            log.error("Failed to submit reapplication", e);
            model.addAttribute("error", "Failed to submit reapplication due to internal processing error.");
            model.addAttribute("user", loggedInUser);
            model.addAttribute("isOfficer", false);
            model.addAttribute("actionUrl", "/citizen/applications/reapply");
            return "applications-new";
        }
    }

    private void saveDocumentForApp(Long appId, String type, String url, String num, String provider, User user, Vehicle vehicle) {
        if (url == null || url.isEmpty()) return;
        
        boolean exists = documentRepository.findAll().stream()
                .anyMatch(d -> appId.equals(d.getApplicationId()) && type.equals(d.getDocumentType()));
        
        if (!exists) {
            com.ivtms.entity.Document d = new com.ivtms.entity.Document();
            d.setOwner(user);
            d.setVehicle(vehicle);
            d.setApplicationId(appId);
            d.setDocumentType(type);
            d.setDocumentNumber(num != null ? num.trim() : "N/A");
            d.setProvider(provider);
            d.setUploadDate(LocalDateTime.now());
            d.setUploadedAt(LocalDateTime.now());
            d.setStatus("PENDING");
            d.setFileUrl(url);
            d.setFileName(url);
            d.setFilePath("uploads/" + url);
            d.setFileSize(1572864L);
            d.setActive(true);
            documentRepository.save(d);
        }
    }

    public static class VehicleRowDto {
        private Long id;
        private String registrationNumber;
        private String manufacturerAndModel;
        private String fuelType;
        private String vehicleType;
        private String color;
        private Integer manufacturingYear;
        private String ownerName;
        private String operationalStatus;
        private String insuranceStatus;
        private String pucStatus;
        private String assignedDepot;
        private String chassisNumber;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getRegistrationNumber() { return registrationNumber; }
        public void setRegistrationNumber(String registrationNumber) { this.registrationNumber = registrationNumber; }
        public String getManufacturerAndModel() { return manufacturerAndModel; }
        public void setManufacturerAndModel(String manufacturerAndModel) { this.manufacturerAndModel = manufacturerAndModel; }
        public String getFuelType() { return fuelType; }
        public void setFuelType(String fuelType) { this.fuelType = fuelType; }
        public String getVehicleType() { return vehicleType; }
        public void setVehicleType(String vehicleType) { this.vehicleType = vehicleType; }
        public String getColor() { return color; }
        public void setColor(String color) { this.color = color; }
        public Integer getManufacturingYear() { return manufacturingYear; }
        public void setManufacturingYear(Integer manufacturingYear) { this.manufacturingYear = manufacturingYear; }
        public String getOwnerName() { return ownerName; }
        public void setOwnerName(String ownerName) { this.ownerName = ownerName; }
        public String getOperationalStatus() { return operationalStatus; }
        public void setOperationalStatus(String operationalStatus) { this.operationalStatus = operationalStatus; }
        public String getInsuranceStatus() { return insuranceStatus; }
        public void setInsuranceStatus(String insuranceStatus) { this.insuranceStatus = insuranceStatus; }
        public String getPucStatus() { return pucStatus; }
        public void setPucStatus(String pucStatus) { this.pucStatus = pucStatus; }
        public String getAssignedDepot() { return assignedDepot; }
        public void setAssignedDepot(String assignedDepot) { this.assignedDepot = assignedDepot; }
        public String getChassisNumber() { return chassisNumber; }
        public void setChassisNumber(String chassisNumber) { this.chassisNumber = chassisNumber; }
    }
}




