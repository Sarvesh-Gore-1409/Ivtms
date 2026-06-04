package com.ivtms.controller;

import com.ivtms.dto.ComplianceRecordDTO;
import com.ivtms.entity.User;
import com.ivtms.entity.Vehicle;
import com.ivtms.repository.UserRepository;
import com.ivtms.repository.VehicleRepository;
import com.ivtms.service.ComplianceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.security.Principal;
import java.util.ArrayList;
import java.util.List;

@Controller
@RequestMapping("/compliance-check")
public class ComplianceMvcController {

    private static final Logger log = LoggerFactory.getLogger(ComplianceMvcController.class);

    @Autowired
    private ComplianceService complianceService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private VehicleRepository vehicleRepository;

    @GetMapping
    public String runComplianceCheck(
            @RequestParam(value = "vehicleId", required = false) Long vehicleId,
            @RequestParam(value = "registrationNumber", required = false) String regNo,
            Model model,
            Principal principal
    ) {
        if (principal == null) {
            return "redirect:/login";
        }

        User currentUser = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (currentUser == null) {
            return "redirect:/login";
        }

        model.addAttribute("user", currentUser);
        model.addAttribute("vehicles", vehicleRepository.findAll());

        ComplianceRecordDTO record = null;
        List<String> violations = new ArrayList<>();

        if (vehicleId != null) {
            Vehicle v = vehicleRepository.findById(vehicleId).orElse(null);
            if (v != null) {
                record = complianceService.getRecordByRegistration(v.getRegistrationNumber()).orElse(null);
            }
        } else if (regNo != null && !regNo.trim().isEmpty()) {
            record = complianceService.getRecordByRegistration(regNo.trim()).orElse(null);
        }

        if (record != null) {
            // Evaluate business rules and populate violations list
            if ("EXPIRED".equalsIgnoreCase(record.getInsuranceStatus()) || "NONE".equalsIgnoreCase(record.getInsuranceStatus())) {
                violations.add("Active vehicle Insurance certificate is missing or expired.");
            }
            if ("EXPIRED".equalsIgnoreCase(record.getPucStatus()) || "NONE".equalsIgnoreCase(record.getPucStatus())) {
                violations.add("PUC Emission Certificate is expired or missing.");
            } else if ("NON_COMPLIANT".equalsIgnoreCase(record.getPucStatus())) {
                violations.add("Failed latest PUC emission test.");
            }
            if ("EXPIRED".equalsIgnoreCase(record.getPermitStatus())) {
                violations.add("Commercial vehicle road permit has expired.");
            }
            if (record.getFraudStatus() != null && !"NONE".equalsIgnoreCase(record.getFraudStatus()) && !"Resolved".equalsIgnoreCase(record.getFraudStatus())) {
                violations.add("Active Fraud review case flagged against vehicle: " + record.getFraudFlagType());
            }

            model.addAttribute("record", record);
            model.addAttribute("violations", violations);
            model.addAttribute("isChecked", true);
        } else {
            model.addAttribute("isChecked", false);
        }

        return "compliance-check";
    }
}
