package com.ivtms.controller;

import com.ivtms.entity.Application;
import com.ivtms.entity.User;

import com.ivtms.repository.ApplicationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/applications")
public class ApplicationController {

    private static final Logger log = LoggerFactory.getLogger(ApplicationController.class);

    @Autowired
    private ApplicationRepository applicationRepository;

    @Autowired
    private com.ivtms.repository.DocumentRepository documentRepository;

    @Autowired
    private com.ivtms.service.FileStorageService fileStorageService;

    @Autowired
    private com.ivtms.repository.UserRepository userRepository;

    @Autowired
    private com.ivtms.service.NotificationService notificationService;

    @Autowired
    private com.ivtms.repository.VehicleRepository vehicleRepository;

    @Autowired
    private com.ivtms.service.AuditLogService auditLogService;

    @Autowired
    private com.ivtms.service.RiskEngineService riskEngineService;

    @GetMapping
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<java.util.List<com.ivtms.dto.ApplicationDTO>> listAll() {
        return ResponseEntity.ok(applicationRepository.findAll().stream()
                .map(this::convertToDTO)
                .collect(java.util.stream.Collectors.toList()));
    }

    @GetMapping("/{id}")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<?> getApplicationDetails(@PathVariable Long id) {
        if (id == null || id <= 0) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "Invalid application ID"
            ));
        }
        return applicationRepository.findById(id)
                .map(app -> ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Application fetched successfully",
                    "data", convertToDTO(app)
                )))
                .orElse(ResponseEntity.status(org.springframework.http.HttpStatus.NOT_FOUND)
                        .body(Map.of(
                            "success", false,
                            "message", "Application not found with ID: " + id
                        )));
    }

    /**
     * RESTful approve shortcut — delegates to the existing POST /{id}/status logic.
     * PATCH /api/applications/{id}/approve
     */
    @org.springframework.web.bind.annotation.PatchMapping("/{id}/approve")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<?> approveApplication(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> payload,
            java.security.Principal principal,
            jakarta.servlet.http.HttpServletRequest request) {
        Map<String, String> body = new java.util.HashMap<>();
        body.put("status", "APPROVED");
        if (payload != null && payload.containsKey("remarks")) {
            body.put("remarks", payload.get("remarks"));
        }
        return updateStatus(id, body, principal, request);
    }

    /**
     * RESTful reject shortcut — delegates to the existing POST /{id}/status logic.
     * PATCH /api/applications/{id}/reject
     * Body: { "remarks": "reason" }  (required for rejection)
     */
    @org.springframework.web.bind.annotation.PatchMapping("/{id}/reject")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<?> rejectApplication(
            @PathVariable Long id,
            @RequestBody Map<String, String> payload,
            java.security.Principal principal,
            jakarta.servlet.http.HttpServletRequest request) {
        Map<String, String> body = new java.util.HashMap<>();
        body.put("status", "REJECTED");
        body.put("remarks", payload != null ? payload.getOrDefault("remarks", "") : "");
        return updateStatus(id, body, principal, request);
    }

    private com.ivtms.dto.ApplicationDTO convertToDTO(Application app) {
        java.time.format.DateTimeFormatter formatter = java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");
        
        return com.ivtms.dto.ApplicationDTO.builder()
                .id(app.getId())
                .appId(app.getAppId())
                .applicantName(app.getApplicantName())
                .type(app.getType())
                .status(app.getStatus())
                .rtoOffice(app.getRtoOffice())
                .submittedAt(app.getSubmittedAt())
                .formattedSubmittedAt(app.getSubmittedAt() != null ? app.getSubmittedAt().format(formatter) : "N/A")
                .remarks(app.getRemarks())
                .rejectionReason(app.getRejectionReason())
                .aadhaarNumber(app.getAadhaarNumber())
                .phoneNumber(app.getPhoneNumber())
                .email(app.getUser() != null ? app.getUser().getEmail() : "N/A")
                .dob(app.getDob())
                .gender(app.getGender())
                .address(app.getAddress())
                .city(app.getCity())
                .state(app.getState())
                .pincode(app.getPincode())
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
                .identityProofUrl(app.getIdentityProofUrl())
                .addressProofUrl(app.getAddressProofUrl())
                .vehicleInvoiceUrl(app.getVehicleInvoiceUrl())
                .existingRcUrl(app.getExistingRcUrl())
                .insuranceDocUrl(app.getInsuranceDocUrl())
                .pucDocUrl(app.getPucDocUrl())
                .vehicleImageUrl(app.getVehicleImageUrl())
                .rcTransferDocUrl(app.getRcTransferDocUrl())
                .fraudRiskScore(app.getFraudRiskScore())
                .complianceStatus(app.getComplianceStatus())
                .requestedDocs(app.getRequestedDocs())
                .seatingCapacity(app.getSeatingCapacity())
                .country(app.getCountry())
                .build();
    }

    @GetMapping("/files/{fileName:.+}")
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public ResponseEntity<org.springframework.core.io.Resource> getFile(
            @PathVariable String fileName, 
            java.security.Principal principal,
            jakarta.servlet.http.HttpServletRequest request) {
        
        // Security Check: Only owner or RTO/Admin can view
        if (principal == null) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.UNAUTHORIZED).build();
        }

        Application app = applicationRepository.findByAnyDocumentUrl(fileName)
                .orElseThrow(() -> new RuntimeException("File mapping not found"));
        
        com.ivtms.entity.User user = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);

        boolean isOwner = app.getUser() != null && app.getUser().getEmail() != null && app.getUser().getEmail().equalsIgnoreCase(principal.getName());
        boolean isStaff = user != null && (user.getRole().contains("RTO") || user.getRole().contains("ADMIN"));

        if (!isOwner && !isStaff) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.FORBIDDEN).build();
        }

        org.springframework.core.io.Resource resource = fileStorageService.loadFileAsResource(fileName);
        
        String contentType = null;
        try {
            contentType = request.getServletContext().getMimeType(resource.getFile().getAbsolutePath());
        } catch (java.io.IOException ex) {
            // Fallback
        }
        if (contentType == null && fileName != null) {
            String lowerName = fileName.toLowerCase();
            if (lowerName.endsWith(".pdf")) {
                contentType = "application/pdf";
            } else if (lowerName.endsWith(".png")) {
                contentType = "image/png";
            } else if (lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg")) {
                contentType = "image/jpeg";
            } else if (lowerName.endsWith(".gif")) {
                contentType = "image/gif";
            } else if (lowerName.endsWith(".svg")) {
                contentType = "image/svg+xml";
            } else if (lowerName.endsWith(".yaml") || lowerName.endsWith(".yml")) {
                contentType = "text/yaml";
            }
        }
        if (contentType == null) {
            contentType = "application/octet-stream";
        }

        return ResponseEntity.ok()
                .contentType(org.springframework.http.MediaType.parseMediaType(contentType))
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + resource.getFilename() + "\"")
                .body(resource);
    }


    @PostMapping("/register")
    public ResponseEntity<?> registerVehicle(
            @RequestParam(value = "applicantName", required = false) String applicantName,
            @RequestParam(value = "vehicleType", required = false) String vehicleType,
            @RequestParam(value = "vehicleCategory", required = false) String vehicleCategory,
            @RequestParam(value = "vehicleModel", required = false) String vehicleModel,
            @RequestParam(value = "manufacturer", required = false) String manufacturer,
            @RequestParam(value = "engineNumber", required = false) String engineNumber,
            @RequestParam(value = "chassisNumber", required = false) String chassisNumber,
            @RequestParam(value = "fuelType", required = false) String fuelType,
            @RequestParam(value = "manufacturingYear", required = false) String manufacturingYear,
            @RequestParam(value = "vehicleColor", required = false) String vehicleColor,
            @RequestParam(value = "registrationDate", required = false) String registrationDate,
            @RequestParam(value = "insuranceDetails", required = false) String insuranceDetails,
            @RequestParam(value = "insuranceStatus", required = false) String insuranceStatus,
            @RequestParam(value = "pucStatus", required = false) String pucStatus,
            @RequestParam(value = "permitStatus", required = false) String permitStatus,
            @RequestParam(value = "insuranceExpiry", required = false) String insuranceExpiry,
            @RequestParam(value = "vehicleNumber", required = false) String vehicleNumber,
            @RequestParam(value = "userId", required = false) Long userId,
            @RequestParam(value = "identityProof", required = false) org.springframework.web.multipart.MultipartFile identityProof,
            @RequestParam(value = "addressProof", required = false) org.springframework.web.multipart.MultipartFile addressProof,
            @RequestParam(value = "vehicleInvoice", required = false) org.springframework.web.multipart.MultipartFile vehicleInvoice,
            @RequestParam(value = "existingRc", required = false) org.springframework.web.multipart.MultipartFile existingRc,
            @RequestParam(value = "insuranceDoc", required = false) org.springframework.web.multipart.MultipartFile insuranceDoc,
            @RequestParam(value = "pucDoc", required = false) org.springframework.web.multipart.MultipartFile pucDoc,
            @RequestParam(value = "vehicleImage", required = false) org.springframework.web.multipart.MultipartFile vehicleImage,
            @RequestParam(value = "rcTransferDoc", required = false) org.springframework.web.multipart.MultipartFile rcTransferDoc,
            @RequestParam(value = "aadhaarNumber", required = false) String aadhaarNumber,
            @RequestParam(value = "phoneNumber", required = false) String phoneNumber,
            @RequestParam(value = "dob", required = false) String dob,
            @RequestParam(value = "gender", required = false) String gender,
            @RequestParam(value = "address", required = false) String address,
            @RequestParam(value = "city", required = false) String city,
            @RequestParam(value = "state", required = false) String state,
            @RequestParam(value = "pincode", required = false) String pincode,
            @RequestParam(value = "country", required = false) String country,
            java.security.Principal principal
    ) {
        try {
            log.info("Vehicle registration request received. userId={}, applicantName={}", userId, applicantName);

            // Mandatory field validation
            if (applicantName == null || applicantName.trim().isEmpty() ||
                manufacturer == null || manufacturer.trim().isEmpty() ||
                engineNumber == null || engineNumber.trim().isEmpty() ||
                chassisNumber == null || chassisNumber.trim().isEmpty() ||
                fuelType == null || fuelType.trim().isEmpty() ||
                manufacturingYear == null) {
                return ResponseEntity.badRequest().body(Map.of("error", "Mandatory fields (Name, Manufacturer, Engine, Chassis, Year, Fuel Type) are missing."));
            }

            // Basic validation for duplicates
            if (applicationRepository.findAll().stream().anyMatch(a -> 
                engineNumber.equals(a.getEngineNumber()) || chassisNumber.equals(a.getChassisNumber()))) {
                return ResponseEntity.badRequest().body(Map.of("error", "Duplicate engine or chassis number detected."));
            }

            // Resolve user — prefer principal (authenticated user), fallback to userId param
            com.ivtms.entity.User user = null;
            if (principal != null) {
                user = userRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
            }
            if (user == null && userId != null) {
                user = userRepository.findById(userId).orElse(null);
            }
            if (user == null) {
                log.error("User not found. principal={}, userId={}", principal != null ? principal.getName() : "null", userId);
                return ResponseEntity.badRequest().body(Map.of("error", "User not found. Please re-login and try again."));
            }

            // Store files (each returns null safely if file is null/empty)
            String idUrl = fileStorageService.storeFile(identityProof);
            String addrUrl = fileStorageService.storeFile(addressProof);
            String invUrl = fileStorageService.storeFile(vehicleInvoice);
            String rcUrl = fileStorageService.storeFile(existingRc);
            String insUrl = fileStorageService.storeFile(insuranceDoc);
            String pucUrl = fileStorageService.storeFile(pucDoc);
            String imgUrl = fileStorageService.storeFile(vehicleImage);
            String rcTransUrl = fileStorageService.storeFile(rcTransferDoc);

            // ── Risk Engine ────────────────────────────────────────────────
            int riskScore = 0;
            String compliance = "COMPLIANT";

            // Rule 1: Vehicle age
            try {
                int year = Integer.parseInt(manufacturingYear);
                int age = java.time.Year.now().getValue() - year;
                if (age > 15) riskScore += 30;
                else if (age > 10) riskScore += 15;
            } catch (Exception ignored) {}

            // Rule 2: Missing mandatory documents
            int missingDocs = 0;
            if (identityProof == null || identityProof.isEmpty()) missingDocs++;
            if (addressProof == null || addressProof.isEmpty()) missingDocs++;
            if (vehicleInvoice == null || vehicleInvoice.isEmpty()) missingDocs++;
            if (missingDocs >= 2) riskScore += 25;
            else if (missingDocs == 1) riskScore += 10;

            // Rule 3: Insurance status
            if ("Expired".equalsIgnoreCase(insuranceStatus) || "Invalid".equalsIgnoreCase(insuranceStatus)) {
                riskScore += 35;
                compliance = "NON_COMPLIANT";
            }

            // Rule 4: PUC status
            if ("Fail".equalsIgnoreCase(pucStatus) || "Expired".equalsIgnoreCase(pucStatus)) {
                riskScore += 25;
                compliance = "NON_COMPLIANT";
            }

            // Cap at 100
            riskScore = Math.min(riskScore, 100);

            // Create application
            Application app = Application.builder()
                    .appId("APP-" + System.currentTimeMillis())
                    .applicantName(applicantName)
                    .type("New Registration")
                    .status("PENDING_APPROVAL")
                    .dob(dob)
                    .gender(gender)
                    .city(city)
                    .state(state)
                    .pincode(pincode)
                    .country(country != null ? country.trim() : "India")
                    .vehicleType(vehicleType)
                    .vehicleCategory(vehicleCategory)
                    .vehicleModel(vehicleModel)
                    .manufacturer(manufacturer)
                    .engineNumber(engineNumber)
                    .chassisNumber(chassisNumber)
                    .fuelType(fuelType)
                    .manufacturingYear(manufacturingYear)
                    .vehicleColor(vehicleColor)
                    .registrationDate(registrationDate)
                    .insuranceDetails(insuranceDetails)
                    .insuranceStatus(insuranceStatus)
                    .insuranceExpiry(insuranceExpiry)
                    .vehicleNumber(vehicleNumber)
                    .pucStatus(pucStatus)
                    .permitStatus(permitStatus)
                    .aadhaarNumber(aadhaarNumber)
                    .phoneNumber(phoneNumber)
                    .address(address)
                    .identityProofUrl(idUrl)
                    .addressProofUrl(addrUrl)
                    .vehicleInvoiceUrl(invUrl)
                    .existingRcUrl(rcUrl)
                    .insuranceDocUrl(insUrl)
                    .pucDocUrl(pucUrl)
                    .vehicleImageUrl(imgUrl)
                    .rcTransferDocUrl(rcTransUrl)
                    .fraudRiskScore(riskScore)
                    .complianceStatus(compliance)
                    .user(user)
                    .build();

            app.setFraudRiskScore(riskEngineService.calculateRiskScore(app));
            Application savedApp = applicationRepository.save(app);
            log.info("Application saved: appId={}", savedApp.getAppId());

            // Save Document Entities
            if (idUrl != null && !idUrl.isEmpty()) {
                com.ivtms.entity.Document d = new com.ivtms.entity.Document();
                d.setOwner(user);
                d.setApplicationId(savedApp.getId());
                d.setDocumentType("AADHAAR_PROOF");
                d.setDocumentNumber(aadhaarNumber != null ? aadhaarNumber.trim() : "N/A");
                d.setProvider("UIDAI");
                d.setUploadDate(java.time.LocalDateTime.now());
                d.setUploadedAt(java.time.LocalDateTime.now());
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
                d.setOwner(user);
                d.setApplicationId(savedApp.getId());
                d.setDocumentType("ADDRESS_PROOF");
                d.setDocumentNumber("ADDR-PROOF");
                d.setProvider("Govt");
                d.setUploadDate(java.time.LocalDateTime.now());
                d.setUploadedAt(java.time.LocalDateTime.now());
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
                d.setOwner(user);
                d.setApplicationId(savedApp.getId());
                d.setDocumentType("INSURANCE_CERTIFICATE");
                d.setDocumentNumber("INS-PROOF");
                d.setProvider("Insurance Co");
                d.setUploadDate(java.time.LocalDateTime.now());
                d.setUploadedAt(java.time.LocalDateTime.now());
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
                d.setOwner(user);
                d.setApplicationId(savedApp.getId());
                d.setDocumentType("PUC_CERTIFICATE");
                d.setDocumentNumber("PUC-PROOF");
                d.setProvider("RTO Center");
                d.setUploadDate(java.time.LocalDateTime.now());
                d.setUploadedAt(java.time.LocalDateTime.now());
                d.setStatus("PENDING");
                d.setFileUrl(pucUrl);
                d.setFileName(pucUrl);
                d.setFilePath("uploads/" + pucUrl);
                d.setFileSize(512000L);
                d.setActive(true);
                documentRepository.save(d);
            }
            if (invUrl != null && !invUrl.isEmpty()) {
                com.ivtms.entity.Document d = new com.ivtms.entity.Document();
                d.setOwner(user);
                d.setApplicationId(savedApp.getId());
                d.setDocumentType("SALE_INVOICE");
                d.setDocumentNumber("INV-PROOF");
                d.setProvider(manufacturer != null ? manufacturer.trim() : "Manufacturer");
                d.setUploadDate(java.time.LocalDateTime.now());
                d.setUploadedAt(java.time.LocalDateTime.now());
                d.setStatus("PENDING");
                d.setFileUrl(invUrl);
                d.setFileName(invUrl);
                d.setFilePath("uploads/" + invUrl);
                d.setFileSize(3145728L);
                d.setActive(true);
                documentRepository.save(d);
            }

            // Broadcast to all connected RTO officers via SSE
            try {
                notificationService.broadcastNewApplication(
                    app.getAppId(), applicantName, app.getType(), app.getFraudRiskScore());
            } catch (Exception ne) {
                log.warn("SSE broadcast failed (non-fatal): {}", ne.getMessage());
            }


            // Notify — sendNotification(user, message, type)
            try {
                notificationService.sendNotification(user,
                    "Your vehicle registration application " + app.getAppId() + " has been submitted for approval.",
                    "APPLICATION_SUBMITTED");
            } catch (Exception ne) {
                log.warn("Notification failed (non-fatal): {}", ne.getMessage());
            }

            return ResponseEntity.ok(Map.of(
                "message", "Application submitted successfully",
                "appId", app.getAppId()
            ));
        } catch (Exception e) {
            log.error("Vehicle registration failed", e);
            return ResponseEntity.status(500).body(Map.of("error", "Registration failed: " + e.getMessage()));
        }
    }

    @PostMapping("/{id}/update")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<?> updateApplication(
            @PathVariable Long id,
            @RequestParam(value = "applicantName", required = false) String applicantName,
            @RequestParam(value = "aadhaarNumber", required = false) String aadhaarNumber,
            @RequestParam(value = "phoneNumber", required = false) String phoneNumber,
            @RequestParam(value = "address", required = false) String address,
            @RequestParam(value = "identityProof", required = false) org.springframework.web.multipart.MultipartFile identityProof,
            @RequestParam(value = "addressProof", required = false) org.springframework.web.multipart.MultipartFile addressProof,
            java.security.Principal principal
    ) {
        try {
            Application app = applicationRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("Application not found"));

            // Security check
            if (principal == null || !app.getUser().getEmail().equalsIgnoreCase(principal.getName())) {
                return ResponseEntity.status(403).body(Map.of("error", "Unauthorized access"));
            }

            if (applicantName != null) app.setApplicantName(applicantName);
            if (aadhaarNumber != null) app.setAadhaarNumber(aadhaarNumber);
            if (phoneNumber != null) app.setPhoneNumber(phoneNumber);
            if (address != null) app.setAddress(address);

            if (identityProof != null && !identityProof.isEmpty()) {
                app.setIdentityProofUrl(fileStorageService.storeFile(identityProof));
            }
            if (addressProof != null && !addressProof.isEmpty()) {
                app.setAddressProofUrl(fileStorageService.storeFile(addressProof));
            }

            // Reset status to PENDING_APPROVAL after user updates
            app.setStatus("PENDING_APPROVAL");
            app.setRemarks("Updated by applicant");

            applicationRepository.save(app);
            log.info("Application updated and resubmitted: appId={}", app.getAppId());

            return ResponseEntity.ok(Map.of("message", "Application updated and resubmitted successfully"));
        } catch (Exception e) {
            log.error("Update failed", e);
            return ResponseEntity.status(500).body(Map.of("error", "Update failed: " + e.getMessage()));
        }
    }


    @PostMapping("/{id}/review")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<?> reviewApplication(@PathVariable Long id, @RequestBody Map<String, String> payload,
                                        java.security.Principal principal, jakarta.servlet.http.HttpServletRequest request) {
        return updateStatus(id, payload, principal, request);
    }

    @PostMapping("/{id}/status")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<?> updateStatus(@PathVariable Long id, @RequestBody Map<String, String> payload, 
                                        java.security.Principal principal, jakarta.servlet.http.HttpServletRequest request) {
        String status = payload.get("status");
        if (status == null) {
            return ResponseEntity.badRequest().body("Status is required");
        }

        Application app = applicationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Application not found"));

        String oldStatus = app.getStatus();
        String remarks = payload.get("remarks");
        
        if ("REJECTED".equals(status) && (remarks == null || remarks.trim().isEmpty())) {
            return ResponseEntity.badRequest().body("Rejection reason (remarks) is mandatory for REJECTED status.");
        }

        app.setStatus(status);
        if (remarks != null) {
            app.setRemarks(remarks);
        }
        
        // ── Handle UNDER_REVIEW ─────────────────────────────────────────
        if ("UNDER_REVIEW".equals(status)) {
            notificationService.sendNotification(app.getUser(),
                "Your application " + app.getAppId() + " is now under review by an RTO Officer.",
                "UNDER_REVIEW");
        }

        // ── Handle HOLD ─────────────────────────────────────────────────
        if ("HOLD".equals(status)) {
            String holdReason = remarks != null ? remarks : "No reason specified";
            notificationService.sendNotification(app.getUser(),
                "Your application " + app.getAppId() + " has been placed on hold. Reason: " + holdReason,
                "APPLICATION_HOLD");
            // Admin visibility is handled via audit log
        }

        // ── Handle ESCALATED ────────────────────────────────────────────
        if ("ESCALATED".equals(status)) {
            notificationService.sendNotification(app.getUser(),
                "Your application " + app.getAppId() + " has been escalated to senior authorities for review.",
                "APPLICATION_ESCALATED");
        }

        String regNo = null;
        if ("APPROVED".equals(status) && !"APPROVED".equals(oldStatus)) {
            // Generate Unique Registration Number
            boolean unique = false;
            while (!unique) {
                regNo = "MH-12-" + (char)('A' + (int)(Math.random() * 26)) + (char)('A' + (int)(Math.random() * 26)) + "-" + (1000 + (int)(Math.random() * 9000));
                if (!vehicleRepository.existsByRegistrationNumber(regNo)) {
                    unique = true;
                }
            }
            
            // Note: Required database columns like fuel_type must always be set before insert/update,
            // especially in critical flows like approval actions, to avoid DataIntegrityViolationException.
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
            
            // Set additional required specifications to avoid null pointer/data integrity issues
            vehicle.setVehicleCategory(app.getVehicleCategory() != null && !app.getVehicleCategory().trim().isEmpty() ? app.getVehicleCategory().trim() : "NOT_SPECIFIED");
            vehicle.setColor(app.getVehicleColor() != null && !app.getVehicleColor().trim().isEmpty() ? app.getVehicleColor().trim() : "NOT_SPECIFIED");
            vehicle.setSeatingCapacity(app.getSeatingCapacity() != null ? app.getSeatingCapacity() : 5);
            vehicle.setVehicleType(app.getVehicleType() != null && !app.getVehicleType().trim().isEmpty() ? app.getVehicleType().trim() : "NOT_SPECIFIED");
            vehicle.setOperationalStatus("ACTIVE");
            vehicle.setAssignedDepot(app.getRtoOffice() != null && !app.getRtoOffice().trim().isEmpty() ? app.getRtoOffice().trim() : "Pune RTO");

            com.ivtms.entity.Vehicle savedVehicle = vehicleRepository.save(vehicle);
            app.setVehicle(savedVehicle);
            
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
        } else if ("REJECTED".equals(status)) {
            app.setRejectionReason(remarks);
            app.setRejectedByOfficer(principal != null ? principal.getName() : "Officer");
            app.setRejectedAt(java.time.LocalDateTime.now());
            if (app.getType() != null && app.getType().toUpperCase().contains("PERMIT")) {
                notificationService.createNotification(
                    app.getUser().getId(),
                    "Permit Application Rejected",
                    "Your permit application " + app.getAppId() + " has been rejected. Reason: " + remarks,
                    com.ivtms.entity.NotificationType.ALERT,
                    app.getId(),
                    "APPLICATION"
                );
            } else {
                notificationService.createNotification(
                    app.getUser().getId(),
                    "Application Rejected",
                    "Your application " + app.getAppId() + " has been REJECTED. Reason: " + remarks + ". You can reapply by clicking the Reapply button in your Applications section.",
                    com.ivtms.entity.NotificationType.ALERT,
                    app.getId(),
                    "APPLICATION"
                );
            }
        } else if ("ACTION_REQUIRED".equals(status)) {
            notificationService.sendNotification(app.getUser(), 
                "Additional information or clarification is required for your application (" + app.getAppId() + "). Please check the remarks: " + app.getRemarks(),
                "CLARIFICATION_REQUIRED");
        }

        applicationRepository.save(app);

        // Push status-update event to the citizen in real-time via SSE
        try {
            notificationService.pushStatusUpdate(app.getUser(), app.getAppId(), status, remarks);
        } catch (Exception e) {
            log.warn("SSE status push failed (non-fatal): {}", e.getMessage());
        }

        // Audit Log
        String actor = principal != null ? principal.getName() : "SYSTEM";
        String ip = request.getRemoteAddr();
        auditLogService.log(actor, "UPDATE_APP_STATUS", "Application:" + app.getAppId(), status, ip, 
            "Status changed from " + oldStatus + " to " + status + (regNo != null ? ". RegNo: " + regNo : "") + ". Remarks: " + remarks);

        return ResponseEntity.ok(Map.of("message", "Application " + id + " status updated to " + status));
    }
}

