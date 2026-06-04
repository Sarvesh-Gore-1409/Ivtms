package com.ivtms.controller;

import com.ivtms.entity.FraudCase;
import com.ivtms.entity.User;
import com.ivtms.repository.FraudCaseRepository;
import com.ivtms.repository.UserRepository;
import com.ivtms.service.AuditLogService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@Controller
@RequestMapping("/fraud-review")
public class FraudCaseMvcController {

    private static final Logger log = LoggerFactory.getLogger(FraudCaseMvcController.class);

    @Autowired
    private FraudCaseRepository fraudCaseRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AuditLogService auditLogService;

    @GetMapping
    public String listFraudCases(Model model, Principal principal) {
        if (principal == null) {
            return "redirect:/login";
        }

        User currentUser = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (currentUser == null) {
            return "redirect:/login";
        }

        List<FraudCase> openCases = fraudCaseRepository.findAll().stream()
                .filter(c -> "Open".equalsIgnoreCase(c.getStatus()) || "Escalated".equalsIgnoreCase(c.getStatus()))
                .toList();

        model.addAttribute("user", currentUser);
        model.addAttribute("cases", openCases);
        model.addAttribute("allCases", fraudCaseRepository.findAll());
        return "fraud-review";
    }

    @GetMapping("/{id}")
    public String viewFraudCaseDetails(@PathVariable("id") Long id, Model model, Principal principal) {
        if (principal == null) {
            return "redirect:/login";
        }

        User currentUser = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (currentUser == null) {
            return "redirect:/login";
        }

        FraudCase caseDetail = fraudCaseRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Invalid fraud case ID: " + id));

        model.addAttribute("user", currentUser);
        model.addAttribute("c", caseDetail);
        return "fraud-review-detail";
    }

    @PostMapping("/{id}")
    public String updateFraudCase(
            @PathVariable("id") Long id,
            @RequestParam("status") String status,
            @RequestParam("remarks") String remarks,
            Principal principal
    ) {
        if (principal == null) {
            return "redirect:/login";
        }

        User officer = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (officer == null) {
            return "redirect:/login";
        }

        FraudCase fraudCase = fraudCaseRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Invalid fraud case ID: " + id));

        String oldStatus = fraudCase.getStatus();
        fraudCase.setStatus(status);
        fraudCase.setRemarks(remarks);
        fraudCaseRepository.save(fraudCase);

        log.info("Fraud Case ID {} status updated from {} to {} by {}", id, oldStatus, status, officer.getEmail());

        // Audit Log
        auditLogService.log(
                officer.getEmail(),
                "UPDATE_FRAUD_CASE",
                "FraudCase:" + fraudCase.getCaseNumber(),
                status,
                "127.0.0.1",
                "Updated case status from " + oldStatus + " to " + status + ". Remarks: " + remarks
        );

        return "redirect:/fraud-review";
    }
}
