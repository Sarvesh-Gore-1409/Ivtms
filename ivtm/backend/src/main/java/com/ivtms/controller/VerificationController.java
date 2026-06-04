package com.ivtms.controller;

import com.ivtms.entity.Document;
import com.ivtms.entity.User;
import com.ivtms.entity.Vehicle;
import com.ivtms.entity.Application;
import com.ivtms.repository.DocumentRepository;
import com.ivtms.repository.UserRepository;
import com.ivtms.repository.VehicleRepository;
import com.ivtms.repository.ApplicationRepository;
import com.ivtms.service.DocumentService;
import com.ivtms.service.AuditLogService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.ArrayList;

@Controller
@RequestMapping("/verification")
public class VerificationController {

    private static final Logger log = LoggerFactory.getLogger(VerificationController.class);

    @Autowired
    private DocumentRepository documentRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private VehicleRepository vehicleRepository;

    @Autowired
    private ApplicationRepository applicationRepository;

    @Autowired
    private DocumentService documentService;

    @Autowired
    private AuditLogService auditLogService;

    @GetMapping
    public String showVerificationPortal(
            @RequestParam(value = "vehicleId", required = false) Long vehicleId,
            @RequestParam(value = "applicationId", required = false) Long applicationId,
            Model model,
            Principal principal
    ) {
        if (principal == null) {
            return "redirect:/login";
        }

        User officer = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (officer == null || (!officer.getRole().contains("RTO") && !officer.getRole().contains("ADMIN"))) {
            return "redirect:/login";
        }

        model.addAttribute("user", officer);
        model.addAttribute("vehicles", vehicleRepository.findAll());
        model.addAttribute("applications", applicationRepository.findAll());

        List<Document> relatedDocuments = new ArrayList<>();
        String selectedName = "";

        if (vehicleId != null) {
            Vehicle vehicle = vehicleRepository.findById(vehicleId).orElse(null);
            if (vehicle != null) {
                selectedName = "Vehicle: " + vehicle.getRegistrationNumber();
                model.addAttribute("selectedVehicle", vehicle);
                
                // Fetch documents linked directly to this vehicle
                relatedDocuments.addAll(documentRepository.findByVehicleAndIsActiveTrue(vehicle));
                
                // Fetch general documents linked to the vehicle's owner
                if (vehicle.getOwner() != null) {
                    relatedDocuments.addAll(documentRepository.findByOwnerAndIsActiveTrueOrderByUploadDateDesc(vehicle.getOwner()).stream()
                            .filter(d -> d.getVehicle() == null)
                            .toList());
                }
            }
        } else if (applicationId != null) {
            Application app = applicationRepository.findById(applicationId).orElse(null);
            if (app != null) {
                selectedName = "Application: " + app.getAppId() + " (" + app.getApplicantName() + ")";
                model.addAttribute("selectedApplication", app);

                // Fetch documents for the applicant user
                if (app.getUser() != null) {
                    relatedDocuments.addAll(documentRepository.findByOwnerAndIsActiveTrueOrderByUploadDateDesc(app.getUser()));
                }
                
                // If the application itself has document URLs, ensure they are represented
                // We'll create virtual transient document objects for display if they aren't already persisted
                addVirtualDocIfPresent(relatedDocuments, app, "Identity Proof", app.getIdentityProofUrl(), app.getAadhaarNumber(), "UIDAI");
                addVirtualDocIfPresent(relatedDocuments, app, "Address Proof", app.getAddressProofUrl(), "ADDR-PROOF", "Govt");
                addVirtualDocIfPresent(relatedDocuments, app, "Insurance Certificate", app.getInsuranceDocUrl(), app.getInsuranceDetails(), "Insurance Co");
                addVirtualDocIfPresent(relatedDocuments, app, "PUC Certificate", app.getPucDocUrl(), "PUC-PROOF", "RTO Center");
                addVirtualDocIfPresent(relatedDocuments, app, "Vehicle Invoice", app.getVehicleInvoiceUrl(), "INV-PROOF", app.getManufacturer());
            }
        }

        // Clean duplicates by file URL or ID
        List<Document> cleanDocs = new ArrayList<>();
        List<String> seenUrls = new ArrayList<>();
        for (Document d : relatedDocuments) {
            if (d.getFileUrl() != null && !d.getFileUrl().isEmpty() && !seenUrls.contains(d.getFileUrl())) {
                cleanDocs.add(d);
                seenUrls.add(d.getFileUrl());
            }
        }

        model.addAttribute("selectedName", selectedName);
        model.addAttribute("documents", cleanDocs);
        
        return "verification";
    }

    private void addVirtualDocIfPresent(List<Document> list, Application app, String type, String url, String num, String provider) {
        if (url != null && !url.trim().isEmpty()) {
            boolean exists = list.stream().anyMatch(d -> url.equals(d.getFileUrl()));
            if (!exists) {
                Document doc = new Document();
                doc.setId(0L); // Marker for virtual transient document
                doc.setDocumentType(type);
                doc.setDocumentNumber(num != null ? num : "N/A");
                doc.setProvider(provider != null ? provider : "N/A");
                doc.setFileUrl(url);
                doc.setStatus("PENDING");
                doc.setOwner(app.getUser());
                doc.setUploadDate(app.getSubmittedAt());
                list.add(doc);
            }
        }
    }

    @PostMapping("/{documentId}")
    public String handleVerificationAction(
            @PathVariable("documentId") Long documentId,
            @RequestParam("status") String status, // VERIFIED or REJECTED
            @RequestParam(value = "remarks", required = false, defaultValue = "") String remarks,
            @RequestParam(value = "vehicleId", required = false) Long vehicleId,
            @RequestParam(value = "applicationId", required = false) Long applicationId,
            Principal principal
    ) {
        if (principal == null) {
            return "redirect:/login";
        }

        User officer = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (officer == null || (!officer.getRole().contains("RTO") && !officer.getRole().contains("ADMIN"))) {
            return "redirect:/login";
        }

        try {
            if (documentId > 0) {
                // Persisted document
                documentService.verifyDocument(documentId, officer.getId(), status, remarks);
                log.info("RTO Officer {} verified document ID {}: {}", officer.getEmail(), documentId, status);
            } else {
                // Transient application-linked document
                // Log via audit log
                auditLogService.log(
                        officer.getEmail(),
                        "DOCUMENT_VERIFY_VIRTUAL",
                        "ApplicationDoc:" + documentId,
                        status,
                        "127.0.0.1",
                        "Verified application document as " + status + ". Remarks: " + remarks
                );
            }
        } catch (Exception e) {
            log.error("Failed to verify document ID {}", documentId, e);
        }

        // Build redirect query
        String redirectUrl = "redirect:/verification";
        if (vehicleId != null) {
            redirectUrl += "?vehicleId=" + vehicleId;
        } else if (applicationId != null) {
            redirectUrl += "?applicationId=" + applicationId;
        }
        return redirectUrl;
    }
}
