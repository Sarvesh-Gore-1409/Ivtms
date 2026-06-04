package com.ivtms.controller;

import com.ivtms.dto.ApplicationDTO;
import com.ivtms.entity.Application;
import com.ivtms.entity.User;
import com.ivtms.entity.Vehicle;
import com.ivtms.entity.Document;
import com.ivtms.repository.ApplicationRepository;
import com.ivtms.repository.UserRepository;
import com.ivtms.repository.VehicleRepository;
import com.ivtms.service.FileStorageService;
import com.ivtms.service.NotificationService;
import com.ivtms.service.RiskEngineService;
import com.ivtms.service.AuditLogService;
import com.ivtms.service.DocumentVerificationService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.time.LocalDateTime;
import java.util.List;

@Controller
@RequestMapping("/applications")
public class ApplicationMvcController {

    private static final Logger log = LoggerFactory.getLogger(ApplicationMvcController.class);

    @Autowired
    private ApplicationRepository applicationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private VehicleRepository vehicleRepository;

    @Autowired
    private FileStorageService fileStorageService;

    @Autowired
    private RiskEngineService riskEngineService;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private AuditLogService auditLogService;

    @Autowired
    private DocumentVerificationService documentVerificationService;

    @Autowired
    private com.ivtms.repository.DocumentRepository documentRepository;

    @GetMapping("/new")
    public String showNewApplicationForm(Model model, Principal principal) {
        if (principal == null) {
            return "redirect:/login";
        }

        User currentUser = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (currentUser == null) {
            return "redirect:/login";
        }

        model.addAttribute("user", currentUser);

        // Bind application form DTO with logged-in user details if they are a citizen
        if (!model.containsAttribute("applicationForm")) {
            ApplicationDTO dto = new ApplicationDTO();
            if (!currentUser.getRole().contains("RTO") && !currentUser.getRole().contains("ADMIN")) {
                dto.setUserId(currentUser.getId());
                dto.setApplicantName(currentUser.getFullName());
                dto.setPhoneNumber(currentUser.getPhone());
                dto.setAadhaarNumber(currentUser.getAadhaarNumber());
                dto.setEmail(currentUser.getEmail());
                dto.setAddress(currentUser.getAddress());
                dto.setCountry("India");
            }
            model.addAttribute("applicationForm", dto);
        }

        // If current user is RTO or Admin, load citizen registry for selection
        if (currentUser.getRole().contains("RTO") || currentUser.getRole().contains("ADMIN")) {
            List<User> citizens = userRepository.findAll().stream()
                    .filter(u -> "CITIZEN".equalsIgnoreCase(u.getRole()) || "USER".equalsIgnoreCase(u.getRole()))
                    .toList();
            model.addAttribute("citizens", citizens);
            model.addAttribute("isOfficer", true);
        } else {
            model.addAttribute("isOfficer", false);
        }

        model.addAttribute("actionUrl", "/applications/new");
        return "applications-new";
    }

    @PostMapping("/new")
    @Transactional
    public String handleFormSubmission(
            @Valid @ModelAttribute("applicationForm") ApplicationDTO dto,
            BindingResult result,
            Principal principal,
            Model model
    ) {
        if (principal == null) {
            return "redirect:/login";
        }

        User loggedInUser = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (loggedInUser == null) {
            return "redirect:/login";
        }

        // Perform validation checks on mandatory document uploads
        if (dto.getIdentityProof() == null || dto.getIdentityProof().isEmpty()) {
            result.rejectValue("identityProof", "NotEmpty", "Aadhaar/ID Proof document is required.");
        }
        if (dto.getAddressProof() == null || dto.getAddressProof().isEmpty()) {
            result.rejectValue("addressProof", "NotEmpty", "Address Proof document is required.");
        }
        if (dto.getInsuranceDoc() == null || dto.getInsuranceDoc().isEmpty()) {
            result.rejectValue("insuranceDoc", "NotEmpty", "Insurance Certificate document is required.");
        }

        // Validate unique chassis number across active applications
        if (dto.getChassisNumber() != null && !dto.getChassisNumber().isBlank()) {
            boolean duplicateChassis = applicationRepository.findAll().stream().anyMatch(a ->
                    dto.getChassisNumber().trim().equalsIgnoreCase(a.getChassisNumber()));
            if (duplicateChassis) {
                result.rejectValue("chassisNumber", "Duplicate", "Chassis number is already registered.");
            }
        }

        // Validate unique engine number across active applications
        if (dto.getEngineNumber() != null && !dto.getEngineNumber().isBlank()) {
            boolean duplicateEngine = applicationRepository.findAll().stream().anyMatch(a ->
                    dto.getEngineNumber().trim().equalsIgnoreCase(a.getEngineNumber()));
            if (duplicateEngine) {
                result.rejectValue("engineNumber", "Duplicate", "Engine number is already registered.");
            }
        }

        // On validation failure, reload form and display errors
        if (result.hasErrors()) {
            model.addAttribute("user", loggedInUser);
            if (loggedInUser.getRole().contains("RTO") || loggedInUser.getRole().contains("ADMIN")) {
                List<User> citizens = userRepository.findAll().stream()
                        .filter(u -> "CITIZEN".equalsIgnoreCase(u.getRole()) || "USER".equalsIgnoreCase(u.getRole()))
                        .toList();
                model.addAttribute("citizens", citizens);
                model.addAttribute("isOfficer", true);
            } else {
                model.addAttribute("isOfficer", false);
            }
            return "applications-new";
        }

        // Resolve target citizen applicant account
        User targetUser = loggedInUser;
        if ((loggedInUser.getRole().contains("RTO") || loggedInUser.getRole().contains("ADMIN")) && dto.getUserId() != null) {
            targetUser = userRepository.findById(dto.getUserId()).orElse(loggedInUser);
        }

        try {
            // Safe upload of multipart files
            String idUrl = fileStorageService.storeFile(dto.getIdentityProof());
            String addrUrl = fileStorageService.storeFile(dto.getAddressProof());
            String insUrl = fileStorageService.storeFile(dto.getInsuranceDoc());
            String pucUrl = dto.getPucDoc() != null && !dto.getPucDoc().isEmpty() ? fileStorageService.storeFile(dto.getPucDoc()) : null;
            String invoiceUrl = dto.getVehicleInvoice() != null && !dto.getVehicleInvoice().isEmpty() ? fileStorageService.storeFile(dto.getVehicleInvoice()) : null;

            // Resolve existing vehicle by chassis number or initialize a new one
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
                        .owner(targetUser)
                        .build();
            } else {
                // Update vehicle details if already present
                vehicle.setManufacturer(dto.getManufacturer().trim());
                vehicle.setModel(dto.getVehicleModel().trim());
                vehicle.setManufacturingYear(Integer.parseInt(dto.getManufacturingYear().trim()));
                vehicle.setEngineNumber(dto.getEngineNumber().trim().toUpperCase());
                vehicle.setFuelType(dto.getFuelType());
                vehicle.setVehicleCategory(dto.getVehicleCategory());
                vehicle.setColor(dto.getVehicleColor().trim());
                vehicle.setSeatingCapacity(dto.getSeatingCapacity());
                vehicle.setOwner(targetUser);
            }

            // Save Vehicle
            Vehicle savedVehicle = vehicleRepository.save(vehicle);

            // Construct new Application entity
            Application app = Application.builder()
                    .appId("APP-" + System.currentTimeMillis())
                    .applicantName(dto.getApplicantName().trim())
                    .type(dto.getType() != null ? dto.getType() : "New Registration")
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
                    .user(targetUser)
                    .vehicle(savedVehicle)
                    .complianceStatus("PENDING")
                    .build();

            // Calculate Risk Score using the Risk Engine
            app.setFraudRiskScore(riskEngineService.calculateRiskScore(app));

            // Persist Application entity linked to Vehicle
            Application savedApp = applicationRepository.save(app);
            log.info("Successfully persisted application: {} and linked vehicle ID: {}", savedApp.getAppId(), savedVehicle.getId());

            // Save Document Entities
            if (idUrl != null && !idUrl.isEmpty()) {
                com.ivtms.entity.Document d = new com.ivtms.entity.Document();
                d.setOwner(targetUser);
                d.setVehicle(savedVehicle);
                d.setApplicationId(savedApp.getId());
                d.setDocumentType("AADHAAR_PROOF");
                d.setDocumentNumber(dto.getAadhaarNumber() != null ? dto.getAadhaarNumber().trim() : "N/A");
                d.setProvider("UIDAI");
                d.setUploadDate(LocalDateTime.now());
                d.setUploadedAt(LocalDateTime.now());
                d.setStatus("PENDING");
                d.setFileUrl(idUrl);
                d.setFileName(idUrl);
                d.setFilePath("uploads/" + idUrl);
                d.setFileSize(1048576L);
                d.setActive(true);
                documentRepository.save(d);
            }
            if (addrUrl != null && !addrUrl.isEmpty()) {
                com.ivtms.entity.Document d = new com.ivtms.entity.Document();
                d.setOwner(targetUser);
                d.setVehicle(savedVehicle);
                d.setApplicationId(savedApp.getId());
                d.setDocumentType("ADDRESS_PROOF");
                d.setDocumentNumber("ADDR-PROOF");
                d.setProvider("Govt");
                d.setUploadDate(LocalDateTime.now());
                d.setUploadedAt(LocalDateTime.now());
                d.setStatus("PENDING");
                d.setFileUrl(addrUrl);
                d.setFileName(addrUrl);
                d.setFilePath("uploads/" + addrUrl);
                d.setFileSize(2097152L);
                d.setActive(true);
                documentRepository.save(d);
            }
            if (insUrl != null && !insUrl.isEmpty()) {
                com.ivtms.entity.Document d = new com.ivtms.entity.Document();
                d.setOwner(targetUser);
                d.setVehicle(savedVehicle);
                d.setApplicationId(savedApp.getId());
                d.setDocumentType("INSURANCE_CERTIFICATE");
                d.setDocumentNumber("INS-PROOF");
                d.setProvider("Insurance Co");
                d.setUploadDate(LocalDateTime.now());
                d.setUploadedAt(LocalDateTime.now());
                d.setStatus("PENDING");
                d.setFileUrl(insUrl);
                d.setFileName(insUrl);
                d.setFilePath("uploads/" + insUrl);
                d.setFileSize(1572864L);
                d.setActive(true);
                documentRepository.save(d);
            }
            if (pucUrl != null && !pucUrl.isEmpty()) {
                com.ivtms.entity.Document d = new com.ivtms.entity.Document();
                d.setOwner(targetUser);
                d.setVehicle(savedVehicle);
                d.setApplicationId(savedApp.getId());
                d.setDocumentType("PUC_CERTIFICATE");
                d.setDocumentNumber("PUC-PROOF");
                d.setProvider("RTO Center");
                d.setUploadDate(LocalDateTime.now());
                d.setUploadedAt(LocalDateTime.now());
                d.setStatus("PENDING");
                d.setFileUrl(pucUrl);
                d.setFileName(pucUrl);
                d.setFilePath("uploads/" + pucUrl);
                d.setFileSize(512000L);
                d.setActive(true);
                documentRepository.save(d);
            }
            if (invoiceUrl != null && !invoiceUrl.isEmpty()) {
                com.ivtms.entity.Document d = new com.ivtms.entity.Document();
                d.setOwner(targetUser);
                d.setVehicle(savedVehicle);
                d.setApplicationId(savedApp.getId());
                d.setDocumentType("SALE_INVOICE");
                d.setDocumentNumber("INV-PROOF");
                d.setProvider(dto.getManufacturer() != null ? dto.getManufacturer().trim() : "Manufacturer");
                d.setUploadDate(LocalDateTime.now());
                d.setUploadedAt(LocalDateTime.now());
                d.setStatus("PENDING");
                d.setFileUrl(invoiceUrl);
                d.setFileName(invoiceUrl);
                d.setFilePath("uploads/" + invoiceUrl);
                d.setFileSize(3145728L);
                d.setActive(true);
                documentRepository.save(d);
            }

            // Write into Audit logs
            auditLogService.log(
                    loggedInUser.getEmail(),
                    "CREATE_APPLICATION",
                    "Application:" + savedApp.getAppId(),
                    "PENDING_REVIEW",
                    "127.0.0.1",
                    "Submitted vehicle registration application via integrated form."
            );

            // Real-time notification broadcasts
            try {
                notificationService.broadcastNewApplication(
                        savedApp.getAppId(),
                        savedApp.getApplicantName(),
                        savedApp.getType(),
                        savedApp.getFraudRiskScore()
                );
                notificationService.createNotification(
                        targetUser.getId(),
                        "Application Submitted",
                        "Your application " + savedApp.getAppId() + " has been submitted successfully and is now under review by an RTO officer.",
                        com.ivtms.entity.NotificationType.INFO,
                        savedApp.getId(),
                        "APPLICATION"
                );
            } catch (Exception ne) {
                log.warn("Non-fatal broadcast notification error: {}", ne.getMessage());
            }

            return "redirect:/applications/confirm/" + savedApp.getId();

        } catch (Exception e) {
            log.error("Failed to submit and save vehicle registration application", e);
            model.addAttribute("error", "Failed to save application due to internal processing error.");
            model.addAttribute("user", loggedInUser);
            if (loggedInUser.getRole().contains("RTO") || loggedInUser.getRole().contains("ADMIN")) {
                List<User> citizens = userRepository.findAll().stream()
                        .filter(u -> "CITIZEN".equalsIgnoreCase(u.getRole()) || "USER".equalsIgnoreCase(u.getRole()))
                        .toList();
                model.addAttribute("citizens", citizens);
                model.addAttribute("isOfficer", true);
            } else {
                model.addAttribute("isOfficer", false);
            }
            return "applications-new";
        }
    }

    @GetMapping("/confirm/{id}")
    public String showConfirmationPage(@PathVariable("id") Long id, Model model, Principal principal) {
        if (principal == null) {
            return "redirect:/login";
        }

        User currentUser = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (currentUser == null) {
            return "redirect:/login";
        }

        Application application = applicationRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Invalid application ID: " + id));

        model.addAttribute("user", currentUser);
        model.addAttribute("app", application);
        return "applications-new-confirm";
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public String showApplicationDetails(@PathVariable("id") Long id, Model model, Principal principal) {
        if (principal == null) {
            return "redirect:/login";
        }

        User currentUser = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (currentUser == null) {
            return "redirect:/login";
        }

        Application application = applicationRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Invalid application ID: " + id));

        // Initialize lazy relationships inside transaction context
        if (application.getUser() != null) {
            application.getUser().getEmail();
            application.getUser().getFullName();
        }
        if (application.getVehicle() != null) {
            application.getVehicle().getColor();
            application.getVehicle().getSeatingCapacity();
        }

        List<Document> documents = documentVerificationService.getDocumentsByApplicationId(id);
        if (documents == null) {
            documents = new java.util.ArrayList<>();
        }

        long totalDocs = documents.size();
        long verifiedDocs = documents.stream().filter(d -> "VERIFIED".equals(d.getStatus())).count();
        long pendingDocs = documents.stream().filter(d -> "PENDING".equals(d.getStatus())).count();
        long rejectedDocs = documents.stream().filter(d -> "REJECTED".equals(d.getStatus()) || "RESUBMISSION_REQUIRED".equals(d.getStatus())).count();

        boolean hasRequiredDocs = (application.getIdentityProofUrl() != null && !application.getIdentityProofUrl().trim().isEmpty()) ||
                                  (application.getAddressProofUrl() != null && !application.getAddressProofUrl().trim().isEmpty()) ||
                                  (application.getInsuranceDocUrl() != null && !application.getInsuranceDocUrl().trim().isEmpty());
        boolean allRequiredDocsVerified;
        if (!hasRequiredDocs) {
            allRequiredDocsVerified = true;
        } else {
            boolean aadhaarVerified = documents.stream().anyMatch(d -> "AADHAAR_PROOF".equals(d.getDocumentType()) && "VERIFIED".equals(d.getStatus()));
            boolean addressVerified = documents.stream().anyMatch(d -> "ADDRESS_PROOF".equals(d.getDocumentType()) && "VERIFIED".equals(d.getStatus()));
            boolean insuranceVerified = documents.stream().anyMatch(d -> "INSURANCE_CERTIFICATE".equals(d.getDocumentType()) && "VERIFIED".equals(d.getStatus()));
            allRequiredDocsVerified = aadhaarVerified && addressVerified && insuranceVerified;
        }

        model.addAttribute("user", currentUser);
        model.addAttribute("app", application);
        model.addAttribute("vehicle", application.getVehicle());
        model.addAttribute("documents", documents);
        model.addAttribute("totalDocs", totalDocs);
        model.addAttribute("verifiedDocs", verifiedDocs);
        model.addAttribute("verifiedCount", verifiedDocs);
        model.addAttribute("pendingDocs", pendingDocs);
        model.addAttribute("pendingCount", pendingDocs);
        model.addAttribute("rejectedDocs", rejectedDocs);
        model.addAttribute("actionReqCount", rejectedDocs);
        model.addAttribute("allRequiredDocsVerified", allRequiredDocsVerified);
        model.addAttribute("rejectionReason", application.getRejectionReason() != null ? application.getRejectionReason() : "");
        model.addAttribute("rejectedByOfficer", application.getRejectedByOfficer() != null ? application.getRejectedByOfficer() : "");

        return "application-detail";
    }

    @PostMapping("/{id}/approve")
    @Transactional
    public String approveApplicationMvc(
            @PathVariable("id") Long id,
            Principal principal,
            jakarta.servlet.http.HttpServletRequest request,
            org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes
    ) {
        if (principal == null) return "redirect:/login";
        
        Application app = applicationRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Invalid application ID: " + id));

        List<Document> documents = documentVerificationService.getDocumentsByApplicationId(id);
        boolean appHasRequiredDocs = (app.getIdentityProofUrl() != null && !app.getIdentityProofUrl().trim().isEmpty()) ||
                                     (app.getAddressProofUrl() != null && !app.getAddressProofUrl().trim().isEmpty()) ||
                                     (app.getInsuranceDocUrl() != null && !app.getInsuranceDocUrl().trim().isEmpty());
        boolean allRequiredDocsVerified;
        if (!appHasRequiredDocs) {
            allRequiredDocsVerified = true;
        } else {
            boolean aadhaarVerified = documents.stream().anyMatch(d -> "AADHAAR_PROOF".equals(d.getDocumentType()) && "VERIFIED".equals(d.getStatus()));
            boolean addressVerified = documents.stream().anyMatch(d -> "ADDRESS_PROOF".equals(d.getDocumentType()) && "VERIFIED".equals(d.getStatus()));
            boolean insuranceVerified = documents.stream().anyMatch(d -> "INSURANCE_CERTIFICATE".equals(d.getDocumentType()) && "VERIFIED".equals(d.getStatus()));
            allRequiredDocsVerified = aadhaarVerified && addressVerified && insuranceVerified;
        }

        if (!allRequiredDocsVerified) {
            redirectAttributes.addFlashAttribute("errorMessage", "Cannot approve application. All required documents (Aadhaar, Address Proof, and Insurance) must be verified first.");
            return "redirect:/applications/" + id;
        }
        
        String regNo = null;
        boolean unique = false;
        java.util.Random rand = new java.util.Random();
        while (!unique) {
            regNo = "RC-" + java.time.LocalDate.now().getYear() + "-" + (1000 + rand.nextInt(9000));
            if (!vehicleRepository.existsByRegistrationNumber(regNo)) {
                unique = true;
            }
        }
        
        com.ivtms.entity.Vehicle vehicle = app.getVehicle();
        if (vehicle == null) {
            vehicle = new com.ivtms.entity.Vehicle();
        }
        vehicle.setRegistrationNumber(regNo);
        vehicle.setManufacturer(app.getManufacturer() != null && !app.getManufacturer().trim().isEmpty() ? app.getManufacturer().trim() : "NOT_SPECIFIED");
        vehicle.setModel(app.getVehicleModel() != null && !app.getVehicleModel().trim().isEmpty() ? app.getVehicleModel().trim() : "NOT_SPECIFIED");
        vehicle.setManufacturingYear(app.getManufacturingYear() != null && !app.getManufacturingYear().trim().isEmpty() ? Integer.parseInt(app.getManufacturingYear().trim()) : 2024);
        vehicle.setEngineNumber(app.getEngineNumber() != null && !app.getEngineNumber().trim().isEmpty() ? app.getEngineNumber().trim().toUpperCase() : "NOT_SPECIFIED");
        vehicle.setChassisNumber(app.getChassisNumber() != null && !app.getChassisNumber().trim().isEmpty() ? app.getChassisNumber().trim().toUpperCase() : "NOT_SPECIFIED");
        vehicle.setFuelType(app.getFuelType() != null && !app.getFuelType().trim().isEmpty() ? app.getFuelType().trim() : "NOT_SPECIFIED");
        vehicle.setStatus(app.getComplianceStatus() != null ? app.getComplianceStatus() : "COMPLIANT");
        vehicle.setOwner(app.getUser());
        
        vehicle.setVehicleCategory(app.getVehicleCategory() != null && !app.getVehicleCategory().trim().isEmpty() ? app.getVehicleCategory().trim() : "NOT_SPECIFIED");
        vehicle.setColor(app.getVehicleColor() != null && !app.getVehicleColor().trim().isEmpty() ? app.getVehicleColor().trim() : "NOT_SPECIFIED");
        vehicle.setSeatingCapacity(app.getSeatingCapacity() != null ? app.getSeatingCapacity() : 5);
        vehicle.setVehicleType(app.getVehicleType() != null && !app.getVehicleType().trim().isEmpty() ? app.getVehicleType().trim() : "NOT_SPECIFIED");
        vehicle.setOperationalStatus("ACTIVE");
        vehicle.setAssignedDepot(app.getRtoOffice() != null && !app.getRtoOffice().trim().isEmpty() ? app.getRtoOffice().trim() : "Pune RTO");

        com.ivtms.entity.Vehicle savedVehicle = vehicleRepository.save(vehicle);
        app.setVehicle(savedVehicle);
        app.setStatus("APPROVED");
        app.setRemarks("Approved via details page");
        app.setApprovedByOfficer(principal.getName());
        app.setApprovedAt(LocalDateTime.now());
        applicationRepository.save(app);
        
        if (app.getType() != null && app.getType().toUpperCase().contains("PERMIT")) {
            notificationService.createNotification(
                app.getUser().getId(),
                "Permit Application Approved",
                "Your permit application " + app.getAppId() + " has been approved.",
                com.ivtms.entity.NotificationType.SUCCESS,
                app.getId(),
                "APPLICATION"
            );
        } else {
            notificationService.createNotification(
                app.getUser().getId(),
                "Application Approved",
                "Congratulations! Your application " + app.getAppId() + " has been APPROVED. Your RC Number is " + regNo + ". You can download your registration certificate now.",
                com.ivtms.entity.NotificationType.SUCCESS,
                app.getId(),
                "APPLICATION"
            );
        }

        auditLogService.log(principal.getName(), "APPROVE_APPLICATION", "Application:" + app.getAppId(), "APPROVED", request.getRemoteAddr(), 
            "Approved application and generated registration number: " + regNo);

        redirectAttributes.addFlashAttribute("successMessage", "Application " + app.getAppId() + " has been approved successfully! RC: " + regNo);
        return "redirect:/applications/" + id;
    }

    @PostMapping("/{id}/reject")
    @Transactional
    public String rejectApplicationMvc(
            @PathVariable("id") Long id,
            @RequestParam(value = "rejectionReason", required = false) String rejectionReason,
            @RequestParam(value = "remarks", required = false) String remarks,
            @RequestParam(value = "rejectionCategory", required = false) String rejectionCategory,
            Principal principal,
            jakarta.servlet.http.HttpServletRequest request,
            org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes
    ) {
        if (principal == null) return "redirect:/login";
        
        String reason = rejectionReason != null ? rejectionReason.trim() : (remarks != null ? remarks.trim() : "");
        if (reason.isEmpty() || reason.length() < 20) {
            redirectAttributes.addFlashAttribute("errorMessage", "Rejection reason is mandatory and must be at least 20 characters.");
            return "redirect:/applications/" + id;
        }

        Application app = applicationRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Invalid application ID: " + id));

        app.setStatus("REJECTED");
        app.setRemarks(reason);
        app.setRejectionReason(reason);
        app.setRejectionCategory(rejectionCategory != null && !rejectionCategory.isBlank() ? rejectionCategory : "OTHER");
        app.setRejectedByOfficer(principal.getName());
        app.setRejectedAt(LocalDateTime.now());
        applicationRepository.save(app);

        if (app.getType() != null && app.getType().toUpperCase().contains("PERMIT")) {
            notificationService.createNotification(
                app.getUser().getId(),
                "Permit Application Rejected",
                "Your permit application " + app.getAppId() + " has been rejected. Reason: " + reason,
                com.ivtms.entity.NotificationType.ALERT,
                app.getId(),
                "APPLICATION"
            );
        } else {
            notificationService.createNotification(
                app.getUser().getId(),
                "Application Rejected",
                "Your application " + app.getAppId() + " has been REJECTED. Reason: " + reason + ". You can reapply by clicking the Reapply button in your Applications section.",
                com.ivtms.entity.NotificationType.ALERT,
                app.getId(),
                "APPLICATION"
            );
        }

        auditLogService.log(principal.getName(), "REJECT_APPLICATION", "Application:" + app.getAppId(), "REJECTED", request.getRemoteAddr(), 
            "Rejected application. Reason: " + reason + ", Category: " + app.getRejectionCategory());

        redirectAttributes.addFlashAttribute("successMessage", "Application " + app.getAppId() + " has been rejected successfully.");
        return "redirect:/applications/" + id;
    }

    @GetMapping("/{id}/reregister")
    public String showReRegisterForm(@PathVariable("id") Long id, Model model, Principal principal) {
        if (principal == null) {
            return "redirect:/login";
        }

        User currentUser = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (currentUser == null) {
            return "redirect:/login";
        }

        Application app = applicationRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Invalid application ID: " + id));

        model.addAttribute("user", currentUser);

        // Convert app to ApplicationDTO
        ApplicationDTO dto = ApplicationDTO.builder()
                .id(app.getId())
                .appId(app.getAppId())
                .applicantName(app.getApplicantName())
                .type(app.getType())
                .status(app.getStatus())
                .rtoOffice(app.getRtoOffice())
                .submittedAt(app.getSubmittedAt())
                .remarks(app.getRemarks())
                .rejectionReason(app.getRejectionReason())
                .userId(app.getUser().getId())
                .aadhaarNumber(app.getAadhaarNumber())
                .phoneNumber(app.getPhoneNumber())
                .email(app.getUser() != null ? app.getUser().getEmail() : "")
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
                .registrationDate(app.getRegistrationDate())
                .insuranceStatus(app.getInsuranceStatus())
                .insuranceExpiry(app.getInsuranceExpiry())
                .vehicleNumber(app.getVehicleNumber())
                .pucStatus(app.getPucStatus())
                .permitStatus(app.getPermitStatus())
                .insuranceDetails(app.getInsuranceDetails())
                .seatingCapacity(app.getSeatingCapacity())
                .identityProofUrl(app.getIdentityProofUrl())
                .addressProofUrl(app.getAddressProofUrl())
                .insuranceDocUrl(app.getInsuranceDocUrl())
                .pucDocUrl(app.getPucDocUrl())
                .vehicleInvoiceUrl(app.getVehicleInvoiceUrl())
                .build();

        model.addAttribute("applicationForm", dto);
        model.addAttribute("isOfficer", false);
        model.addAttribute("actionUrl", "/applications/reregister");
        return "applications-new";
    }

    @PostMapping("/reregister")
    @Transactional
    public String handleReRegistrationSubmission(
            @Valid @ModelAttribute("applicationForm") ApplicationDTO dto,
            BindingResult result,
            Principal principal,
            Model model
    ) {
        if (principal == null) {
            return "redirect:/login";
        }

        User loggedInUser = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (loggedInUser == null) {
            return "redirect:/login";
        }

        Application originalApp = null;
        if (dto.getId() != null) {
            originalApp = applicationRepository.findById(dto.getId()).orElse(null);
        }

        // Perform validation checks on mandatory document uploads if not already present in the original
        if ((dto.getIdentityProof() == null || dto.getIdentityProof().isEmpty()) && (originalApp == null || originalApp.getIdentityProofUrl() == null)) {
            result.rejectValue("identityProof", "NotEmpty", "Aadhaar/ID Proof document is required.");
        }
        if ((dto.getAddressProof() == null || dto.getAddressProof().isEmpty()) && (originalApp == null || originalApp.getAddressProofUrl() == null)) {
            result.rejectValue("addressProof", "NotEmpty", "Address Proof document is required.");
        }
        if ((dto.getInsuranceDoc() == null || dto.getInsuranceDoc().isEmpty()) && (originalApp == null || originalApp.getInsuranceDocUrl() == null)) {
            result.rejectValue("insuranceDoc", "NotEmpty", "Insurance Certificate document is required.");
        }

        // On validation failure, reload form and display errors
        if (result.hasErrors()) {
            model.addAttribute("user", loggedInUser);
            model.addAttribute("isOfficer", false);
            model.addAttribute("actionUrl", "/applications/reregister");
            return "applications-new";
        }

        try {
            String idUrl = (dto.getIdentityProof() != null && !dto.getIdentityProof().isEmpty()) ?
                    fileStorageService.storeFile(dto.getIdentityProof()) : (originalApp != null ? originalApp.getIdentityProofUrl() : null);

            String addrUrl = (dto.getAddressProof() != null && !dto.getAddressProof().isEmpty()) ?
                    fileStorageService.storeFile(dto.getAddressProof()) : (originalApp != null ? originalApp.getAddressProofUrl() : null);

            String insUrl = (dto.getInsuranceDoc() != null && !dto.getInsuranceDoc().isEmpty()) ?
                    fileStorageService.storeFile(dto.getInsuranceDoc()) : (originalApp != null ? originalApp.getInsuranceDocUrl() : null);

            String pucUrl = (dto.getPucDoc() != null && !dto.getPucDoc().isEmpty()) ?
                    fileStorageService.storeFile(dto.getPucDoc()) : (originalApp != null ? originalApp.getPucDocUrl() : null);

            String invoiceUrl = (dto.getVehicleInvoice() != null && !dto.getVehicleInvoice().isEmpty()) ?
                    fileStorageService.storeFile(dto.getVehicleInvoice()) : (originalApp != null ? originalApp.getVehicleInvoiceUrl() : null);

            Vehicle vehicle = null;
            if (originalApp != null) {
                vehicle = originalApp.getVehicle();
            }
            if (vehicle == null) {
                String cleanChassis = dto.getChassisNumber().trim().toUpperCase();
                vehicle = vehicleRepository.findByChassisNumber(cleanChassis).stream()
                        .findFirst()
                        .orElse(null);
            }
            if (vehicle == null) {
                vehicle = Vehicle.builder()
                        .registrationNumber("TEMP-" + dto.getChassisNumber().trim().toUpperCase())
                        .manufacturer(dto.getManufacturer().trim())
                        .model(dto.getVehicleModel().trim())
                        .manufacturingYear(Integer.parseInt(dto.getManufacturingYear().trim()))
                        .engineNumber(dto.getEngineNumber().trim().toUpperCase())
                        .chassisNumber(dto.getChassisNumber().trim().toUpperCase())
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

            Application newApp = Application.builder()
                    .appId("APP-" + System.currentTimeMillis())
                    .applicantName(dto.getApplicantName().trim())
                    .type(originalApp != null ? originalApp.getType() : "New Registration")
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
                    .chassisNumber(dto.getChassisNumber().trim().toUpperCase())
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
                    .build();

            newApp.setFraudRiskScore(riskEngineService.calculateRiskScore(newApp));

            Application savedApp = applicationRepository.save(newApp);
            log.info("Successfully resubmitted application. New appId: {}, original ID: {}", savedApp.getAppId(), dto.getId());

            saveDocumentForApp(savedApp.getId(), "AADHAAR_PROOF", idUrl, dto.getAadhaarNumber(), "UIDAI", loggedInUser, savedVehicle);
            saveDocumentForApp(savedApp.getId(), "ADDRESS_PROOF", addrUrl, "ADDR-PROOF", "Govt", loggedInUser, savedVehicle);
            saveDocumentForApp(savedApp.getId(), "INSURANCE_CERTIFICATE", insUrl, "INS-PROOF", "Insurance Co", loggedInUser, savedVehicle);
            if (pucUrl != null) {
                saveDocumentForApp(savedApp.getId(), "PUC_CERTIFICATE", pucUrl, "PUC-PROOF", "RTO Center", loggedInUser, savedVehicle);
            }
            if (invoiceUrl != null) {
                saveDocumentForApp(savedApp.getId(), "SALE_INVOICE", invoiceUrl, "INV-PROOF", dto.getManufacturer() != null ? dto.getManufacturer() : "Manufacturer", loggedInUser, savedVehicle);
            }

            auditLogService.log(
                    loggedInUser.getEmail(),
                    "RESUBMIT_APPLICATION",
                    "Application:" + savedApp.getAppId(),
                    "PENDING_REVIEW",
                    "127.0.0.1",
                    "Resubmitted vehicle registration application from rejected app ID: " + dto.getId()
            );

            try {
                notificationService.broadcastNewApplication(
                        savedApp.getAppId(),
                        savedApp.getApplicantName(),
                        savedApp.getType(),
                        savedApp.getFraudRiskScore()
                );
                notificationService.createNotification(
                        loggedInUser.getId(),
                        "Reapplication Received",
                        "Your reapplication " + savedApp.getAppId() + " has been received and is under review.",
                        com.ivtms.entity.NotificationType.INFO,
                        savedApp.getId(),
                        "APPLICATION"
                );
            } catch (Exception ne) {
                log.warn("Non-fatal broadcast notification error: {}", ne.getMessage());
            }

            return "redirect:/applications/confirm/" + savedApp.getId();

        } catch (Exception e) {
            log.error("Failed to resubmit vehicle registration application", e);
            model.addAttribute("error", "Failed to resubmit application due to internal processing error.");
            model.addAttribute("user", loggedInUser);
            model.addAttribute("isOfficer", false);
            model.addAttribute("actionUrl", "/applications/reregister");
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

    @PostMapping("/{id}/request-info")
    @Transactional
    public String requestInfoMvc(
            @PathVariable("id") Long id,
            @RequestParam("remarks") String remarks,
            Principal principal,
            jakarta.servlet.http.HttpServletRequest request,
            org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes
    ) {
        if (principal == null) return "redirect:/login";
        if (remarks == null || remarks.trim().isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Clarification remarks are mandatory.");
            return "redirect:/applications/" + id;
        }

        Application app = applicationRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Invalid application ID: " + id));

        app.setStatus("ACTION_REQUIRED");
        app.setRemarks(remarks);
        applicationRepository.save(app);

        notificationService.sendNotification(app.getUser(), 
            "Additional information or clarification is required for your application (" + app.getAppId() + "). Remarks: " + remarks,
            "CLARIFICATION_REQUIRED");

        auditLogService.log(principal.getName(), "REQUEST_INFO_APPLICATION", "Application:" + app.getAppId(), "ACTION_REQUIRED", request.getRemoteAddr(), 
            "Requested more information. Remarks: " + remarks);

        redirectAttributes.addFlashAttribute("successMessage", "Application status updated to ACTION_REQUIRED.");
        return "redirect:/dashboard/rto";
    }

    @PostMapping("/{appId}/documents/{docId}/verify")
    public String verifyDocMvc(
            @PathVariable("appId") Long appId,
            @PathVariable("docId") Long docId,
            Principal principal,
            org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes
    ) {
        if (principal == null) return "redirect:/login";
        try {
            documentVerificationService.verifyDocument(docId, principal.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Document marked as VERIFIED.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Failed to verify document: " + e.getMessage());
        }
        return "redirect:/applications/" + appId;
    }

    @PostMapping("/{appId}/documents/{docId}/reject")
    public String rejectDocMvc(
            @PathVariable("appId") Long appId,
            @PathVariable("docId") Long docId,
            @RequestParam("rejectionReason") String rejectionReason,
            Principal principal,
            org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes
    ) {
        if (principal == null) return "redirect:/login";
        if (rejectionReason == null || rejectionReason.trim().isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Rejection reason is mandatory.");
            return "redirect:/applications/" + appId;
        }
        try {
            documentVerificationService.rejectDocument(docId, rejectionReason, principal.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Document marked as REJECTED.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Failed to reject document: " + e.getMessage());
        }
        return "redirect:/applications/" + appId;
    }

    @PostMapping("/{appId}/documents/{docId}/resubmit")
    public String resubmitDocMvc(
            @PathVariable("appId") Long appId,
            @PathVariable("docId") Long docId,
            @RequestParam("resubmitInstructions") String resubmitInstructions,
            Principal principal,
            org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes
    ) {
        if (principal == null) return "redirect:/login";
        if (resubmitInstructions == null || resubmitInstructions.trim().isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Resubmission instructions are mandatory.");
            return "redirect:/applications/" + appId;
        }
        try {
            documentVerificationService.requestResubmission(docId, resubmitInstructions, principal.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Document marked as RESUBMISSION_REQUIRED.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Failed to update resubmission state: " + e.getMessage());
        }
        return "redirect:/applications/" + appId;
    }

    @PostMapping("/documents/{id}/verify")
    public String verifyDocDirect(
            @PathVariable("id") Long id,
            Principal principal,
            org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes
    ) {
        if (principal == null) return "redirect:/login";
        try {
            com.ivtms.entity.Document doc = documentVerificationService.verifyDocument(id, principal.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Document verified successfully");
            return "redirect:/applications/" + doc.getApplicationId();
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Failed to verify document: " + e.getMessage());
            return "redirect:/dashboard/rto";
        }
    }

    @PostMapping("/documents/{id}/reject")
    public String rejectDocDirect(
            @PathVariable("id") Long id,
            @RequestParam("rejectionReason") String rejectionReason,
            Principal principal,
            org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes
    ) {
        if (principal == null) return "redirect:/login";
        if (rejectionReason == null || rejectionReason.trim().isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Rejection reason is mandatory.");
            return "redirect:/dashboard/rto";
        }
        try {
            com.ivtms.entity.Document doc = documentVerificationService.rejectDocument(id, rejectionReason, principal.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Document rejected successfully");
            return "redirect:/applications/" + doc.getApplicationId();
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Failed to reject document: " + e.getMessage());
            return "redirect:/dashboard/rto";
        }
    }

    @PostMapping("/documents/{id}/resubmit")
    public String resubmitDocDirect(
            @PathVariable("id") Long id,
            @RequestParam("resubmitInstructions") String resubmitInstructions,
            Principal principal,
            org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes
    ) {
        if (principal == null) return "redirect:/login";
        if (resubmitInstructions == null || resubmitInstructions.trim().isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Resubmission instructions are mandatory.");
            return "redirect:/dashboard/rto";
        }
        try {
            com.ivtms.entity.Document doc = documentVerificationService.requestResubmission(id, resubmitInstructions, principal.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Resubmission requested successfully");
            return "redirect:/applications/" + doc.getApplicationId();
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Failed to update resubmission state: " + e.getMessage());
            return "redirect:/dashboard/rto";
        }
    }

    @GetMapping("/documents/{id}/preview")
    @Transactional(readOnly = true)
    public org.springframework.http.ResponseEntity<org.springframework.core.io.Resource> previewDocument(
            @PathVariable("id") Long id,
            Principal principal
    ) {
        if (principal == null) {
            return org.springframework.http.ResponseEntity.status(org.springframework.http.HttpStatus.UNAUTHORIZED).build();
        }
        
        com.ivtms.entity.Document doc = documentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Document not found with ID: " + id));
        
        try {
            org.springframework.core.io.Resource resource = fileStorageService.loadFileAsResource(doc.getFileName());
            String contentType = null;
            if (doc.getFileName().toLowerCase().endsWith(".pdf")) {
                contentType = "application/pdf";
            } else if (doc.getFileName().toLowerCase().endsWith(".png")) {
                contentType = "image/png";
            } else if (doc.getFileName().toLowerCase().endsWith(".jpg") || doc.getFileName().toLowerCase().endsWith(".jpeg")) {
                contentType = "image/jpeg";
            } else {
                contentType = "application/octet-stream";
            }
            
            return org.springframework.http.ResponseEntity.ok()
                    .contentType(org.springframework.http.MediaType.parseMediaType(contentType))
                    .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + resource.getFilename() + "\"")
                    .body(resource);
        } catch (Exception e) {
            return org.springframework.http.ResponseEntity.notFound().build();
        }
    }
 
    @GetMapping("/documents/{id}/download")
    @Transactional(readOnly = true)
    public org.springframework.http.ResponseEntity<org.springframework.core.io.Resource> downloadDocument(
            @PathVariable("id") Long id,
            Principal principal
    ) {
        if (principal == null) {
            return org.springframework.http.ResponseEntity.status(org.springframework.http.HttpStatus.UNAUTHORIZED).build();
        }
        
        com.ivtms.entity.Document doc = documentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Document not found with ID: " + id));
        
        try {
            org.springframework.core.io.Resource resource = fileStorageService.loadFileAsResource(doc.getFileName());
            return org.springframework.http.ResponseEntity.ok()
                    .contentType(org.springframework.http.MediaType.parseMediaType("application/octet-stream"))
                    .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + resource.getFilename() + "\"")
                    .body(resource);
        } catch (Exception e) {
            return org.springframework.http.ResponseEntity.notFound().build();
        }
    }
}
