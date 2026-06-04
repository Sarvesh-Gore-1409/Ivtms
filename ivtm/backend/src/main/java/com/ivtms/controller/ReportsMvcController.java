package com.ivtms.controller;

import com.ivtms.entity.User;
import com.ivtms.entity.Vehicle;
import com.ivtms.entity.FraudCase;
import com.ivtms.entity.Application;
import com.ivtms.entity.PUCCertificate;
import com.ivtms.entity.InsurancePolicy;
import com.ivtms.entity.AqiRecord;
import com.ivtms.repository.UserRepository;
import com.ivtms.repository.VehicleRepository;
import com.ivtms.repository.FraudCaseRepository;
import com.ivtms.repository.ApplicationRepository;
import com.ivtms.repository.PUCCertificateRepository;
import com.ivtms.repository.InsurancePolicyRepository;
import com.ivtms.repository.AqiRecordRepository;
import com.ivtms.service.ComplianceService;
import java.time.LocalDate;
import java.util.Map;
import java.util.HashMap;
import java.util.stream.Collectors;

import java.util.List;
import java.util.ArrayList;
import java.util.Optional;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.time.LocalDateTime;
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

import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.io.IOException;
import java.security.Principal;
import java.util.List;

@Controller
@RequestMapping("/reports")
public class ReportsMvcController {

    private static final Logger log = LoggerFactory.getLogger(ReportsMvcController.class);

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private VehicleRepository vehicleRepository;

    @Autowired
    private FraudCaseRepository fraudCaseRepository;

    @Autowired
    private ApplicationRepository applicationRepository;

    @Autowired
    private ComplianceService complianceService;

    @Autowired
    private PUCCertificateRepository pucCertificateRepository;

    @Autowired
    private InsurancePolicyRepository insurancePolicyRepository;

    @Autowired
    private AqiRecordRepository aqiRecordRepository;

    @GetMapping
    public String generateReport(
            @RequestParam(value = "module", required = false) String module,
            @RequestParam(value = "startDate", required = false) String startDate,
            @RequestParam(value = "endDate", required = false) String endDate,
            @RequestParam(value = "format", required = false) String format,
            Model model,
            Principal principal,
            HttpServletResponse response
    ) throws IOException {
        if (principal == null) {
            return "redirect:/login";
        }

        User currentUser = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (currentUser == null) {
            return "redirect:/login";
        }

        model.addAttribute("user", currentUser);
        model.addAttribute("module", module);
        model.addAttribute("startDate", startDate);
        model.addAttribute("endDate", endDate);
        model.addAttribute("format", format);

        // Aggregation: total applications by status
        List<Application> allApps = applicationRepository.findAll();
        Map<String, Long> totalApplicationsByStatus = allApps.stream()
                .filter(a -> a.getStatus() != null)
                .collect(Collectors.groupingBy(Application::getStatus, Collectors.counting()));

        long totalAppsCount = allApps.size();
        long approvedAppsCount = totalApplicationsByStatus.getOrDefault("APPROVED", 0L);
        long pendingAppsCount = totalApplicationsByStatus.getOrDefault("PENDING_APPROVAL", 0L) + totalApplicationsByStatus.getOrDefault("PENDING_REVIEW", 0L);
        long rejectedAppsCount = totalApplicationsByStatus.getOrDefault("REJECTED", 0L);
        long actionRequiredAppsCount = totalApplicationsByStatus.getOrDefault("ACTION_REQUIRED", 0L);

        // Compliance rate
        double complianceRate = 0.0;
        try {
            complianceRate = complianceService.getSummary().getComplianceRate();
        } catch (Exception e) {
            // fallback
        }

        // Fraud cases by type
        List<FraudCase> allFraud = fraudCaseRepository.findAll();
        Map<String, Long> fraudCasesByType = allFraud.stream()
                .filter(f -> f.getFlagType() != null)
                .collect(Collectors.groupingBy(FraudCase::getFlagType, Collectors.counting()));

        long stolenFraudCount = fraudCasesByType.getOrDefault("Stolen Vehicle", 0L);
        long fakeInsuranceFraudCount = fraudCasesByType.getOrDefault("Fake Insurance", 0L);
        long duplicateRCFraudCount = fraudCasesByType.getOrDefault("Duplicate RC", 0L);
        long otherFraudCount = fraudCasesByType.getOrDefault("Other", 0L);
        long openFraudCount = allFraud.stream().filter(f -> "Open".equalsIgnoreCase(f.getStatus())).count();

        // PUC Expiry trends
        List<PUCCertificate> allPuc = pucCertificateRepository.findAll();
        LocalDate today = LocalDate.now();
        long expiredPucCount = allPuc.stream()
                .filter(p -> p.getExpiryDate() != null && p.getExpiryDate().isBefore(today))
                .count();
        long activePucCount = allPuc.stream()
                .filter(p -> p.getExpiryDate() != null && p.getExpiryDate().isAfter(today) && "PASS".equalsIgnoreCase(p.getResult()))
                .count();
        long failedPucCount = allPuc.stream()
                .filter(p -> "FAIL".equalsIgnoreCase(p.getResult()))
                .count();

        // Insurance coverage gap
        List<Vehicle> allVehicles = vehicleRepository.findAll();
        long totalVehiclesCount = allVehicles.size();
        long validInsuranceCount = allVehicles.stream()
                .filter(v -> insurancePolicyRepository.findByVehicleId(v.getId()).stream()
                        .anyMatch(p -> "VERIFIED".equalsIgnoreCase(p.getStatus()) && p.getExpiryDate() != null && p.getExpiryDate().isAfter(today)))
                .count();
        long insuranceGapCount = totalVehiclesCount - validInsuranceCount;

        // AQI alerts by region
        List<AqiRecord> allAqi = aqiRecordRepository.findAll();
        Map<String, Long> aqiAlertsByRegion = allAqi.stream()
                .filter(a -> a.getAlertTriggered() != null && a.getAlertTriggered() && a.getRegion() != null)
                .collect(Collectors.groupingBy(AqiRecord::getRegion, Collectors.counting()));
        long aqiAlertCount = allAqi.stream().filter(a -> a.getAlertTriggered() != null && a.getAlertTriggered()).count();

        // Add to model
        model.addAttribute("totalApplicationsByStatus", totalApplicationsByStatus);
        model.addAttribute("totalAppsCount", totalAppsCount);
        model.addAttribute("approvedAppsCount", approvedAppsCount);
        model.addAttribute("pendingAppsCount", pendingAppsCount);
        model.addAttribute("rejectedAppsCount", rejectedAppsCount);
        model.addAttribute("actionRequiredAppsCount", actionRequiredAppsCount);

        model.addAttribute("complianceRate", complianceRate);

        model.addAttribute("fraudCasesByType", fraudCasesByType);
        model.addAttribute("stolenFraudCount", stolenFraudCount);
        model.addAttribute("fakeInsuranceFraudCount", fakeInsuranceFraudCount);
        model.addAttribute("duplicateRCFraudCount", duplicateRCFraudCount);
        model.addAttribute("otherFraudCount", otherFraudCount);
        model.addAttribute("openFraudCount", openFraudCount);

        model.addAttribute("expiredPucCount", expiredPucCount);
        model.addAttribute("activePucCount", activePucCount);
        model.addAttribute("failedPucCount", failedPucCount);

        model.addAttribute("totalVehiclesCount", totalVehiclesCount);
        model.addAttribute("insuranceGapCount", insuranceGapCount);

        model.addAttribute("aqiAlertsByRegion", aqiAlertsByRegion);
        model.addAttribute("aqiAlertCount", aqiAlertCount);

        model.addAttribute("activeSection", "reports");

        if (module == null || module.trim().isEmpty()) {
            model.addAttribute("hasReport", false);
            return "reports";
        }

        // Check if download is requested
        if ("csv".equalsIgnoreCase(format)) {
            response.setContentType("text/csv");
            response.setHeader("Content-Disposition", "attachment; filename=" + module.toLowerCase() + "_report.csv");

            StringBuilder csv = new StringBuilder();
            if ("vehicles".equalsIgnoreCase(module)) {
                csv.append("Registration No,Manufacturer,Model,Year,Fuel Type,Status\n");
                for (Vehicle v : vehicleRepository.findAll()) {
                    csv.append(String.format("%s,%s,%s,%d,%s,%s\n",
                            v.getRegistrationNumber(), v.getManufacturer(), v.getModel(), v.getManufacturingYear(), v.getFuelType(), v.getStatus()));
                }
            } else if ("fraud".equalsIgnoreCase(module)) {
                csv.append("Case No,Vehicle No,Flag Type,Severity,Status,Details\n");
                for (FraudCase f : fraudCaseRepository.findAll()) {
                    csv.append(String.format("%s,%s,%s,%s,%s,%s\n",
                            f.getCaseNumber(), f.getVehicleNo(), f.getFlagType(), f.getSeverity(), f.getStatus(), f.getDetails()));
                }
            } else if ("applications".equalsIgnoreCase(module)) {
                csv.append("App ID,Applicant Name,Type,Status,Submitted At\n");
                for (Application a : applicationRepository.findAll()) {
                    csv.append(String.format("%s,%s,%s,%s,%s\n",
                            a.getAppId(), a.getApplicantName(), a.getType(), a.getStatus(), a.getSubmittedAt()));
                }
            } else if ("compliance".equalsIgnoreCase(module)) {
                String report = complianceService.exportComplianceReport();
                csv.append(report);
            }

            response.getWriter().write(csv.toString());
            response.getWriter().flush();
            return null;
        }

        // On-screen table preview
        model.addAttribute("hasReport", true);
        if ("vehicles".equalsIgnoreCase(module)) {
            model.addAttribute("vehicleList", vehicleRepository.findAll());
        } else if ("fraud".equalsIgnoreCase(module)) {
            model.addAttribute("fraudList", fraudCaseRepository.findAll());
        } else if ("applications".equalsIgnoreCase(module)) {
            model.addAttribute("applicationList", applicationRepository.findAll());
        } else if ("compliance".equalsIgnoreCase(module)) {
            model.addAttribute("complianceList", complianceService.getAllComplianceRecords());
        }

        return "reports";
    }
}
