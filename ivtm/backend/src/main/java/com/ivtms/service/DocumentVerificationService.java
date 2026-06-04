package com.ivtms.service;

import com.ivtms.entity.Application;
import com.ivtms.entity.Document;
import com.ivtms.entity.User;
import com.ivtms.repository.ApplicationRepository;
import com.ivtms.repository.DocumentRepository;
import com.ivtms.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class DocumentVerificationService {

    private static final Logger log = LoggerFactory.getLogger(DocumentVerificationService.class);

    @Autowired
    private DocumentRepository documentRepository;

    @Autowired
    private ApplicationRepository applicationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AuditLogService auditLogService;

    @Autowired
    private com.ivtms.service.NotificationService notificationService;

    @Transactional
    public List<Document> getDocumentsByApplicationId(Long applicationId) {
        List<Document> docs = documentRepository.findByApplicationId(applicationId);
        if (!docs.isEmpty()) {
            return docs;
        }

        // Auto-initialize documents if they exist in the Application URL fields but not in documents table
        Application app = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new IllegalArgumentException("Invalid application ID: " + applicationId));

        List<Document> initialized = new ArrayList<>();
        User owner = app.getUser();

        // 1. Aadhaar Proof
        if (app.getIdentityProofUrl() != null && !app.getIdentityProofUrl().trim().isEmpty()) {
            initialized.add(createTransientDoc(app, owner, "AADHAAR_PROOF", 
                    app.getAadhaarNumber() != null ? app.getAadhaarNumber() : "N/A", 
                    app.getIdentityProofUrl(), "UIDAI", 1048576L));
        }

        // 2. Address Proof
        if (app.getAddressProofUrl() != null && !app.getAddressProofUrl().trim().isEmpty()) {
            initialized.add(createTransientDoc(app, owner, "ADDRESS_PROOF", 
                    "ADDR-PROOF", 
                    app.getAddressProofUrl(), "Govt", 2097152L));
        }

        // 3. Insurance Certificate
        if (app.getInsuranceDocUrl() != null && !app.getInsuranceDocUrl().trim().isEmpty()) {
            initialized.add(createTransientDoc(app, owner, "INSURANCE_CERTIFICATE", 
                    app.getInsuranceDetails() != null ? app.getInsuranceDetails() : "INS-PROOF", 
                    app.getInsuranceDocUrl(), "Insurance Co", 1572864L));
        }

        // 4. PUC Certificate
        if (app.getPucDocUrl() != null && !app.getPucDocUrl().trim().isEmpty()) {
            initialized.add(createTransientDoc(app, owner, "PUC_CERTIFICATE", 
                    "PUC-PROOF", 
                    app.getPucDocUrl(), "RTO Center", 512000L));
        }

        // 5. Sale Invoice
        if (app.getVehicleInvoiceUrl() != null && !app.getVehicleInvoiceUrl().trim().isEmpty()) {
            initialized.add(createTransientDoc(app, owner, "SALE_INVOICE", 
                    "INV-PROOF", 
                    app.getVehicleInvoiceUrl(), 
                    app.getManufacturer() != null ? app.getManufacturer() : "Manufacturer", 
                    3145728L));
        }

        if (!initialized.isEmpty()) {
            log.info("Auto-initializing {} documents for Application ID: {}", initialized.size(), applicationId);
            return documentRepository.saveAll(initialized);
        }

        return docs;
    }

    private Document createTransientDoc(Application app, User owner, String type, String docNum, String url, String provider, Long size) {
        Document doc = new Document();
        doc.setOwner(owner);
        doc.setVehicle(app.getVehicle());
        doc.setApplicationId(app.getId());
        doc.setDocumentType(type);
        doc.setDocumentNumber(docNum);
        doc.setProvider(provider);
        doc.setUploadDate(app.getSubmittedAt() != null ? app.getSubmittedAt() : LocalDateTime.now());
        doc.setUploadedAt(app.getSubmittedAt() != null ? app.getSubmittedAt() : LocalDateTime.now());
        doc.setStatus("PENDING");
        doc.setFileUrl(url);
        doc.setFileName(url);
        doc.setFilePath("uploads/" + url);
        doc.setFileSize(size);
        doc.setActive(true);
        return doc;
    }

    @Transactional
    public Document verifyDocument(Long docId, String officerUsername) {
        Document doc = documentRepository.findById(docId)
                .orElseThrow(() -> new IllegalArgumentException("Document not found with ID: " + docId));

        User officer = userRepository.findByEmailIgnoreCase(officerUsername).orElse(null);

        doc.setStatus("VERIFIED");
        doc.setVerifiedBy(officer);
        doc.setVerifiedByOfficer(officerUsername);
        doc.setVerifiedAt(LocalDateTime.now());
        doc.setRejectionReason(null);
        doc.setRemarks("Verified by officer " + officerUsername);

        Document saved = documentRepository.save(doc);

        if (doc.getOwner() != null) {
            String docLabel = doc.getDocumentType() != null ? doc.getDocumentType().replace("_", " ") : "Document";
            Application app = applicationRepository.findById(doc.getApplicationId()).orElse(null);
            String appIdStr = app != null ? app.getAppId() : "APP-" + doc.getApplicationId();
            notificationService.createNotification(doc.getOwner().getId(),
                "Document Verified",
                "Your " + docLabel + " has been verified successfully for application " + appIdStr + ".",
                com.ivtms.entity.NotificationType.SUCCESS,
                doc.getId(),
                "DOCUMENT");
        }

        auditLogService.log(
                officerUsername,
                "DOCUMENT_VERIFY",
                "Document:" + docId,
                "VERIFIED",
                "127.0.0.1",
                "Document of type " + doc.getDocumentType() + " verified successfully."
        );

        // Update overall application status if compliance was affected
        updateApplicationComplianceStatus(doc.getApplicationId());

        return saved;
    }

    @Transactional
    public Document rejectDocument(Long docId, String rejectionReason, String officerUsername) {
        if (rejectionReason == null || rejectionReason.trim().isEmpty()) {
            throw new IllegalArgumentException("Rejection reason is mandatory.");
        }

        Document doc = documentRepository.findById(docId)
                .orElseThrow(() -> new IllegalArgumentException("Document not found with ID: " + docId));

        User officer = userRepository.findByEmailIgnoreCase(officerUsername).orElse(null);

        doc.setStatus("REJECTED");
        doc.setVerifiedBy(officer);
        doc.setVerifiedByOfficer(officerUsername);
        doc.setVerifiedAt(LocalDateTime.now());
        doc.setRejectionReason(rejectionReason);
        doc.setRemarks("Rejected: " + rejectionReason);

        Document saved = documentRepository.save(doc);

        if (doc.getOwner() != null) {
            String docLabel = doc.getDocumentType() != null ? doc.getDocumentType().replace("_", " ") : "Document";
            Application app = applicationRepository.findById(doc.getApplicationId()).orElse(null);
            String appIdStr = app != null ? app.getAppId() : "APP-" + doc.getApplicationId();
            notificationService.createNotification(doc.getOwner().getId(),
                "Document Rejected",
                "Your " + docLabel + " was rejected for application " + appIdStr + ". Reason: " + rejectionReason + ". Please resubmit the correct document.",
                com.ivtms.entity.NotificationType.ALERT,
                doc.getId(),
                "DOCUMENT");
        }

        auditLogService.log(
                officerUsername,
                "DOCUMENT_REJECT",
                "Document:" + docId,
                "REJECTED",
                "127.0.0.1",
                "Document of type " + doc.getDocumentType() + " rejected. Reason: " + rejectionReason
        );

        updateApplicationComplianceStatus(doc.getApplicationId());

        return saved;
    }

    @Transactional
    public Document requestResubmission(Long docId, String resubmitInstructions, String officerUsername) {
        if (resubmitInstructions == null || resubmitInstructions.trim().isEmpty()) {
            throw new IllegalArgumentException("Resubmission instructions are mandatory.");
        }

        Document doc = documentRepository.findById(docId)
                .orElseThrow(() -> new IllegalArgumentException("Document not found with ID: " + docId));

        User officer = userRepository.findByEmailIgnoreCase(officerUsername).orElse(null);

        doc.setStatus("RESUBMISSION_REQUIRED");
        doc.setVerifiedBy(officer);
        doc.setVerifiedByOfficer(officerUsername);
        doc.setVerifiedAt(LocalDateTime.now());
        doc.setRejectionReason(resubmitInstructions);
        doc.setRemarks("Resubmission requested: " + resubmitInstructions);

        Document saved = documentRepository.save(doc);

        auditLogService.log(
                officerUsername,
                "DOCUMENT_RESUBMIT",
                "Document:" + docId,
                "RESUBMISSION_REQUIRED",
                "127.0.0.1",
                "Resubmission required for document of type " + doc.getDocumentType() + ". Remarks: " + resubmitInstructions
        );

        updateApplicationComplianceStatus(doc.getApplicationId());

        return saved;
    }

    private void updateApplicationComplianceStatus(Long applicationId) {
        if (applicationId == null) return;
        Application app = applicationRepository.findById(applicationId).orElse(null);
        if (app == null) return;

        List<Document> docs = documentRepository.findByApplicationId(applicationId);
        boolean anyRejected = docs.stream().anyMatch(d -> "REJECTED".equals(d.getStatus()));
        boolean anyResubmission = docs.stream().anyMatch(d -> "RESUBMISSION_REQUIRED".equals(d.getStatus()));

        if (anyRejected) {
            app.setComplianceStatus("NON_COMPLIANT");
        } else if (anyResubmission) {
            app.setComplianceStatus("ACTION_REQUIRED");
        } else {
            app.setComplianceStatus("PENDING");
        }
        applicationRepository.save(app);
    }
}
