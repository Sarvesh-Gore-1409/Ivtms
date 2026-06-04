package com.ivtms.controller;

import com.ivtms.entity.Document;
import com.ivtms.repository.DocumentRepository;
import com.ivtms.service.PUCService;
import com.ivtms.service.DocumentVerificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.security.Principal;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Controller
public class DocumentViewController {

    @Autowired
    private DocumentRepository documentRepository;

    @Autowired
    private PUCService pucService;

    @Autowired
    private DocumentVerificationService documentVerificationService;

    @GetMapping("/documents/{id}/preview")
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public void previewDocument(@PathVariable Long id, 
                                 HttpServletResponse response) throws IOException {
        Document document = documentRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Document not found with id: " + id));
        
        String pathStr = document.getFilePath();
        if (pathStr == null || pathStr.isEmpty()) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND, "File path is null/empty for document: " + id);
        }
        
        Path filePath = Paths.get(pathStr);
        
        // Dynamic generation fallback for PUC documents
        if (!Files.exists(filePath)) {
            if ("PUC".equalsIgnoreCase(document.getDocumentType()) || "PUC_CERTIFICATE".equalsIgnoreCase(document.getDocumentType())) {
                try {
                    Files.createDirectories(filePath.getParent());
                    byte[] pdfBytes = pucService.generatePucPdf(document.getDocumentNumber());
                    Files.write(filePath, pdfBytes);
                } catch (Exception e) {
                    throw new ResponseStatusException(
                        HttpStatus.INTERNAL_SERVER_ERROR, "Failed to dynamically generate PUC PDF: " + e.getMessage(), e);
                }
            }
        }
        
        if (!Files.exists(filePath)) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND, "File not found on server: " + filePath);
        }
        
        String contentType = null;
        String fileName = document.getFileName();
        if (fileName != null) {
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
            try {
                contentType = Files.probeContentType(filePath);
            } catch (Exception e) {
                // Ignore
            }
        }
        if (contentType == null) {
            contentType = "application/octet-stream";
        }
        
        response.setContentType(contentType);
        response.setHeader("Content-Disposition", 
            "inline; filename=\"" + document.getFileName() + "\"");
        response.setContentLengthLong(Files.size(filePath));
        
        Files.copy(filePath, response.getOutputStream());
        response.getOutputStream().flush();
    }

    @GetMapping("/documents/{id}/download")
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public void downloadDocument(@PathVariable Long id,
                                  HttpServletResponse response) throws IOException {
        Document document = documentRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Document not found with id: " + id));
        
        String pathStr = document.getFilePath();
        if (pathStr == null || pathStr.isEmpty()) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND, "File path is null/empty for document: " + id);
        }
        
        Path filePath = Paths.get(pathStr);
        
        // Dynamic generation fallback for PUC documents
        if (!Files.exists(filePath)) {
            if ("PUC".equalsIgnoreCase(document.getDocumentType()) || "PUC_CERTIFICATE".equalsIgnoreCase(document.getDocumentType())) {
                try {
                    Files.createDirectories(filePath.getParent());
                    byte[] pdfBytes = pucService.generatePucPdf(document.getDocumentNumber());
                    Files.write(filePath, pdfBytes);
                } catch (Exception e) {
                    throw new ResponseStatusException(
                        HttpStatus.INTERNAL_SERVER_ERROR, "Failed to dynamically generate PUC PDF: " + e.getMessage(), e);
                }
            }
        }
        
        if (!Files.exists(filePath)) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND, "File not found on server: " + filePath);
        }
        
        String contentType = Files.probeContentType(filePath);
        if (contentType == null) {
            contentType = "application/octet-stream";
        }
        
        response.setContentType(contentType);
        response.setHeader("Content-Disposition",
            "attachment; filename=\"" + document.getFileName() + "\"");
        response.setContentLengthLong(Files.size(filePath));
        
        Files.copy(filePath, response.getOutputStream());
        response.getOutputStream().flush();
    }

    @PostMapping("/documents/{id}/verify")
    public String verifyDocument(@PathVariable Long id,
                                 RedirectAttributes redirectAttributes,
                                 Principal principal) {
        if (principal == null) {
            return "redirect:/login";
        }
        try {
            Document doc = documentVerificationService.verifyDocument(id, principal.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Document verified successfully");
            return "redirect:/applications/" + doc.getApplicationId();
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Failed to verify document: " + e.getMessage());
            return "redirect:/dashboard/rto";
        }
    }

    @PostMapping("/documents/{id}/reject")
    public String rejectDocument(@PathVariable Long id,
                                 @RequestParam("rejectionReason") String rejectionReason,
                                 RedirectAttributes redirectAttributes,
                                 Principal principal) {
        if (principal == null) {
            return "redirect:/login";
        }
        if (rejectionReason == null || rejectionReason.trim().isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Rejection reason is mandatory.");
            return "redirect:/dashboard/rto";
        }
        try {
            Document doc = documentVerificationService.rejectDocument(id, rejectionReason, principal.getName());
            redirectAttributes.addFlashAttribute("errorMessage", "Document rejected successfully");
            return "redirect:/applications/" + doc.getApplicationId();
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Failed to reject document: " + e.getMessage());
            return "redirect:/dashboard/rto";
        }
    }

    @PostMapping("/documents/{id}/resubmit")
    public String requestResubmit(@PathVariable Long id,
                                  @RequestParam("resubmitInstructions") String resubmitInstructions,
                                  RedirectAttributes redirectAttributes,
                                  Principal principal) {
        if (principal == null) {
            return "redirect:/login";
        }
        if (resubmitInstructions == null || resubmitInstructions.trim().isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Resubmit instructions are mandatory.");
            return "redirect:/dashboard/rto";
        }
        try {
            Document doc = documentVerificationService.requestResubmission(id, resubmitInstructions, principal.getName());
            redirectAttributes.addFlashAttribute("warningMessage", "Resubmission requested successfully");
            return "redirect:/applications/" + doc.getApplicationId();
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Failed to request resubmission: " + e.getMessage());
            return "redirect:/dashboard/rto";
        }
    }
}
