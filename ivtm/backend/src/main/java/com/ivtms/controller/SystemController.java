package com.ivtms.controller;

import com.ivtms.entity.AuditLog;
import com.ivtms.entity.User;
import com.ivtms.repository.AuditLogRepository;
import com.ivtms.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/system")
public class SystemController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    private void populateUser(Model model, Principal principal) {
        if (principal != null) {
            User user = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
            model.addAttribute("user", user);
        }
    }

    @GetMapping("/settings")
    public String settings(Model model, Principal principal) {
        populateUser(model, principal);
        model.addAttribute("roles", userRepository.findDistinctRoles());
        model.addAttribute("fuelTypes", List.of("Petrol", "Diesel", "CNG", "Electric", "Hybrid"));
        model.addAttribute("vehicleCategories", List.of("Two Wheeler", "Four Wheeler", "Commercial", "Heavy Vehicle"));
        model.addAttribute("insuranceExpiryAlertDays", 30);
        model.addAttribute("pucExpiryAlertDays", 15);
        model.addAttribute("activeMenu", "settings");
        return "system/settings";
    }

    @PostMapping("/settings")
    public String saveSettings(@RequestParam Map<String, String> settings,
                                RedirectAttributes redirectAttributes,
                                Authentication authentication) {
        AuditLog log = AuditLog.builder()
                .userEmail(authentication.getName())
                .performedBy(authentication.getName())
                .action("UPDATE_SETTINGS")
                .resource("SystemSettings")
                .status("SUCCESS")
                .timestamp(LocalDateTime.now())
                .details("System settings updated: " + settings.toString())
                .build();
        auditLogRepository.save(log);
        redirectAttributes.addFlashAttribute("successMessage", "Settings saved successfully");
        return "redirect:/system/settings";
    }
}
