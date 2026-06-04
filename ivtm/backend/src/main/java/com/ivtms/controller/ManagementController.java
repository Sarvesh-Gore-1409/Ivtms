package com.ivtms.controller;

import com.ivtms.entity.Application;
import com.ivtms.entity.AuditLog;
import com.ivtms.entity.FraudCase;
import com.ivtms.entity.User;
import com.ivtms.repository.ApplicationRepository;
import com.ivtms.repository.AuditLogRepository;
import com.ivtms.repository.FraudCaseRepository;
import com.ivtms.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.lang.management.ManagementFactory;
import java.security.Principal;
import java.util.List;

@Controller
@RequestMapping("/management")
public class ManagementController {

    @Autowired
    private ApplicationRepository applicationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private FraudCaseRepository fraudCaseRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    private void populateUser(Model model, Principal principal) {
        if (principal != null) {
            User user = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
            model.addAttribute("user", user);
        }
    }

    @GetMapping("/overview")
    public String overview(
            @RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate,
            @RequestParam(required = false) String module,
            Model model,
            Principal principal) {
        populateUser(model, principal);
        
        java.time.LocalDateTime from = fromDate != null && !fromDate.isEmpty()
            ? java.time.LocalDate.parse(fromDate).atStartOfDay()
            : java.time.LocalDateTime.now().minusDays(30);
        java.time.LocalDateTime to = toDate != null && !toDate.isEmpty()
            ? java.time.LocalDate.parse(toDate).atTime(23, 59, 59)
            : java.time.LocalDateTime.now();

        long liveApplications = applicationRepository.countByStatusAndSubmittedAtBetween("PENDING_REVIEW", from, to);
        long activeUsers = userRepository.countByStatus("Active");
        long openIncidents = fraudCaseRepository.countByStatusAndReportedDateBetween("Open", from, to);

        if (module != null && !module.isEmpty()) {
            if ("APPLICATIONS".equals(module)) {
                activeUsers = 0;
                openIncidents = 0;
            } else if ("USERS".equals(module)) {
                liveApplications = 0;
                openIncidents = 0;
            } else if ("FRAUD".equals(module)) {
                liveApplications = 0;
                activeUsers = 0;
            }
        }

        String systemHealth = "HEALTHY";
        double systemHealthPercent = 98.5;

        model.addAttribute("liveApplicationsCount", liveApplications);
        model.addAttribute("activeUsersCount", activeUsers);
        model.addAttribute("openIncidentsCount", openIncidents);
        model.addAttribute("systemHealth", systemHealth);
        model.addAttribute("systemHealthPercent", systemHealthPercent);
        
        model.addAttribute("fromDate", fromDate);
        model.addAttribute("toDate", toDate);
        model.addAttribute("module", module);

        // Keep original variables for backward compatibility
        model.addAttribute("totalLiveApps", liveApplications);
        model.addAttribute("activeUsers", activeUsers);
        model.addAttribute("recentIncidents", openIncidents);

        model.addAttribute("recentActivities", auditLogRepository.findTop10ByOrderByTimestampDesc());
        model.addAttribute("activeMenu", "overview");
        return "management/overview";
    }

    @GetMapping("/live-applications")
    public String liveApplications(Model model, Principal principal) {
        populateUser(model, principal);
        model.addAttribute("applications", applicationRepository.findByStatusOrderBySubmittedAtDesc("PENDING_REVIEW"));
        model.addAttribute("activeMenu", "live-applications");
        return "management/live-applications";
    }

    @GetMapping("/fraud-security")
    public String fraudSecurity(Model model, Principal principal) {
        populateUser(model, principal);
        model.addAttribute("fraudCases", fraudCaseRepository.findAllByOrderByReportedDateDesc());
        model.addAttribute("openCases", fraudCaseRepository.countByStatus("Open"));
        model.addAttribute("confirmedCases", fraudCaseRepository.countByStatus("Escalated") + fraudCaseRepository.countByStatus("Blacklisted"));
        model.addAttribute("recentFailedLogins", auditLogRepository.findByActionOrderByTimestampDesc("LOGIN_FAILED"));
        model.addAttribute("activeMenu", "fraud-security");
        return "management/fraud-security";
    }

    @GetMapping("/user-directory")
    public String userDirectory(Model model, Principal principal) {
        populateUser(model, principal);
        model.addAttribute("users", userRepository.findAllByOrderByCreatedAtDesc());
        model.addAttribute("totalUsers", userRepository.count());
        model.addAttribute("activeUsers", userRepository.countByStatus("Active"));
        model.addAttribute("activeMenu", "user-directory");
        return "management/user-directory";
    }

    @GetMapping("/infrastructure")
    public String infrastructure(Model model, Principal principal) {
        populateUser(model, principal);
        model.addAttribute("dbStatus", "CONNECTED");
        model.addAttribute("serverUptime", ManagementFactory.getRuntimeMXBean().getUptime());
        model.addAttribute("totalMemory", Runtime.getRuntime().totalMemory() / (1024 * 1024));
        model.addAttribute("freeMemory", Runtime.getRuntime().freeMemory() / (1024 * 1024));
        model.addAttribute("usedMemory", (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / (1024 * 1024));
        model.addAttribute("availableProcessors", Runtime.getRuntime().availableProcessors());
        model.addAttribute("activeMenu", "infrastructure");
        return "management/infrastructure";
    }

    @GetMapping("/system-logs")
    public String systemLogs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String user,
            Model model,
            Principal principal) {
        populateUser(model, principal);
        Pageable pageable = PageRequest.of(page, 20, Sort.by("timestamp").descending());
        
        Page<AuditLog> logs;
        if (action != null && !action.isEmpty() && user != null && !user.isEmpty()) {
            logs = auditLogRepository.findByActionContainingAndPerformedByContaining(action, user, pageable);
        } else if (action != null && !action.isEmpty()) {
            logs = auditLogRepository.findByActionContaining(action, pageable);
        } else if (user != null && !user.isEmpty()) {
            logs = auditLogRepository.findByPerformedByContaining(user, pageable);
        } else {
            logs = auditLogRepository.findAll(pageable);
        }
        
        model.addAttribute("logs", logs);
        model.addAttribute("currentPage", page);
        model.addAttribute("totalPages", logs.getTotalPages());
        model.addAttribute("activeMenu", "system-logs");
        return "management/system-logs";
    }
}
