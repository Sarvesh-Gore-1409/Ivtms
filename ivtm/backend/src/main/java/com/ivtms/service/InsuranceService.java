package com.ivtms.service;

import com.ivtms.dto.ClaimDTO;
import com.ivtms.dto.InsuranceDTO;
import com.ivtms.entity.InsuranceClaim;
import com.ivtms.entity.InsurancePolicy;
import com.ivtms.entity.Vehicle;
import com.ivtms.exception.ResourceNotFoundException;
import com.ivtms.repository.InsuranceClaimRepository;
import com.ivtms.repository.InsurancePolicyRepository;
import com.ivtms.repository.VehicleRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.Map;
import java.util.HashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.Optional;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.time.LocalDateTime;
import java.time.LocalDate;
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

@Service
@Transactional(readOnly = true)
public class InsuranceService {

    @Autowired
    private InsurancePolicyRepository policyRepository;

    @Autowired
    private InsuranceClaimRepository claimRepository;

    @Autowired
    private VehicleRepository vehicleRepository;

    @Autowired
    private FileStorageService fileStorageService;

    @Autowired
    private MLService mlService;

    @Autowired
    private NotificationService notificationService;

    public List<ClaimDTO> getAllClaims() {
        return claimRepository.findAll().stream()
                .map(this::mapClaimToDTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public Map<String, Object> verifyClaim(String claimNumber) {
        InsuranceClaim claim = claimRepository.findByClaimNumber(claimNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Claim not found: " + claimNumber));
        
        // Build ML request — map InsuranceClaim fields to FraudPredictionRequest
        int vehicleAge = 5; // default
        if (claim.getPolicy() != null && claim.getPolicy().getVehicle() != null && claim.getPolicy().getVehicle().getManufacturingYear() != null) {
            vehicleAge = java.time.LocalDate.now().getYear() - claim.getPolicy().getVehicle().getManufacturingYear();
        }
        int numberOfClaims = 0;
        if (claim.getPolicy() != null && claim.getPolicy().getClaimHistory() != null) {
            try { numberOfClaims = Integer.parseInt(claim.getPolicy().getClaimHistory().trim()); } catch (NumberFormatException ignored) {}
        }
        com.ivtms.dto.FraudPredictionRequest request = new com.ivtms.dto.FraudPredictionRequest(
            claim.getClaimAmount(),
            vehicleAge,
            numberOfClaims,
            1 // simplified policy duration
        );
        var prediction = mlService.predictFraud(request);
        
        Map<String, Object> result = new java.util.HashMap<>();
        result.put("claim", mapClaimToDTO(claim));
        result.put("mlVerdict", prediction.getPrediction());
        result.put("fraudScore", prediction.getFraud_score());
        result.put("details", "ML fraud check completed.");
        
        if ("FRAUD".equalsIgnoreCase(prediction.getPrediction()) || (prediction.getFraud_score() != null && prediction.getFraud_score() > 70.0)) {
            claim.setClaimStatus("FLAGGED");
            if (claim.getPolicy() != null && claim.getPolicy().getVehicle() != null && claim.getPolicy().getVehicle().getOwner() != null) {
                notificationService.sendNotification(claim.getPolicy().getVehicle().getOwner(), 
                    "Your insurance claim " + claimNumber + " has been FLAGGED for manual review due to potential anomalies.", "INSURANCE_CLAIM_FLAGGED");
            }
        } else {
            claim.setClaimStatus("CLEARED");
            if (claim.getPolicy() != null && claim.getPolicy().getVehicle() != null && claim.getPolicy().getVehicle().getOwner() != null) {
                notificationService.sendNotification(claim.getPolicy().getVehicle().getOwner(), 
                    "Your insurance claim " + claimNumber + " has been CLEARED after automated verification.", "INSURANCE_CLAIM_CLEARED");
            }
        }
        claimRepository.save(claim);
        
        return result;
    }

    public Map<String, Long> getClaimStats() {
        return Map.of(
            "total", claimRepository.count(),
            "pending", claimRepository.countByClaimStatus("PENDING"),
            "flagged", claimRepository.countByClaimStatus("FLAGGED"),
            "cleared", claimRepository.countByClaimStatus("CLEARED")
        );
    }

    @Transactional
    public InsuranceDTO addPolicy(String registrationNumber, InsuranceDTO dto, org.springframework.web.multipart.MultipartFile file) {
        Vehicle vehicle = vehicleRepository.findByRegistrationNumber(registrationNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found: " + registrationNumber));
        
        String fileName = fileStorageService.storeFile(file);

        InsurancePolicy policy = InsurancePolicy.builder()
                .policyNumber(dto.getPolicyNumber())
                .policyType(dto.getPolicyType())
                .insuranceProvider(dto.getInsuranceProvider())
                .startDate(dto.getStartDate())
                .expiryDate(dto.getExpiryDate())
                .premiumAmount(dto.getPremiumAmount())
                .coverageAmount(dto.getCoverageAmount())
                .claimHistory(dto.getClaimHistory())
                .documentPath(fileName)
                .status("PENDING_VERIFICATION")
                .vehicle(vehicle)
                .build();

        InsurancePolicy saved = policyRepository.save(policy);
        
        if (vehicle.getOwner() != null) {
            notificationService.sendNotification(vehicle.getOwner(), 
                "New insurance policy " + dto.getPolicyNumber() + " submitted for vehicle " + registrationNumber + ". Awaiting RTO verification.", "INSURANCE_SUBMITTED");
        }

        return mapPolicyToDTO(saved);
    }

    @Transactional
    public InsuranceDTO verifyPolicy(Long policyId, boolean approve, String reason) {
        InsurancePolicy policy = policyRepository.findById(policyId)
                .orElseThrow(() -> new ResourceNotFoundException("Policy not found: " + policyId));
        
        if (approve) {
            policy.setStatus("VERIFIED");
            policy.setRejectionReason(null);
            if (policy.getVehicle() != null && policy.getVehicle().getOwner() != null) {
                notificationService.sendNotification(policy.getVehicle().getOwner(), 
                    "Insurance policy " + policy.getPolicyNumber() + " for vehicle " + policy.getVehicle().getRegistrationNumber() + " has been VERIFIED.", "INSURANCE_VERIFIED");
            }
        } else {
            policy.setStatus("REJECTED");
            policy.setRejectionReason(reason);
            if (policy.getVehicle() != null && policy.getVehicle().getOwner() != null) {
                notificationService.sendNotification(policy.getVehicle().getOwner(), 
                    "Insurance policy " + policy.getPolicyNumber() + " for vehicle " + policy.getVehicle().getRegistrationNumber() + " was REJECTED. Reason: " + reason, "INSURANCE_REJECTED");
            }
        }
        
        return mapPolicyToDTO(policyRepository.save(policy));
    }

    @Transactional
    public InsuranceDTO flagPolicy(Long policyId, String reason) {
        InsurancePolicy policy = policyRepository.findById(policyId)
                .orElseThrow(() -> new ResourceNotFoundException("Policy not found: " + policyId));
        
        policy.setStatus("SUSPICIOUS");
        policy.setRejectionReason(reason);
        if (policy.getVehicle() != null && policy.getVehicle().getOwner() != null) {
            notificationService.sendNotification(policy.getVehicle().getOwner(), 
                "Insurance policy " + policy.getPolicyNumber() + " for vehicle " + policy.getVehicle().getRegistrationNumber() + " has been FLAGGED as SUSPICIOUS. Reason: " + reason, "INSURANCE_SUSPICIOUS");
        }
        
        return mapPolicyToDTO(policyRepository.save(policy));
    }

    public List<InsuranceDTO> getPendingPolicies() {
        return policyRepository.findByStatus("PENDING_VERIFICATION").stream()
                .map(this::mapPolicyToDTO)
                .collect(Collectors.toList());
    }

    public List<InsuranceDTO> getCitizenPolicies(String email) {
        return policyRepository.findByVehicle_Owner_EmailIgnoreCase(email).stream()
                .map(this::mapPolicyToDTO)
                .collect(Collectors.toList());
    }

    public List<ClaimDTO> getCitizenClaims(String email) {
        return claimRepository.findByPolicy_Vehicle_Owner_EmailIgnoreCase(email).stream()
                .map(this::mapClaimToDTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public ClaimDTO fileClaim(String policyNumber, ClaimDTO dto) {
        InsurancePolicy policy = policyRepository.findByPolicyNumber(policyNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Policy not found: " + policyNumber));
        
        InsuranceClaim claim = InsuranceClaim.builder()
                .claimNumber(dto.getClaimNumber())
                .claimDate(dto.getClaimDate())
                .claimAmount(dto.getClaimAmount())
                .description(dto.getDescription())
                .claimStatus("PENDING")
                .policy(policy)
                .build();

        return mapClaimToDTO(claimRepository.save(claim));
    }

    public List<InsuranceDTO> getPoliciesByVehicle(String registrationNumber) {
        Vehicle vehicle = vehicleRepository.findByRegistrationNumber(registrationNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found: " + registrationNumber));
        
        return policyRepository.findByVehicleId(vehicle.getId()).stream()
                .map(this::mapPolicyToDTO)
                .collect(Collectors.toList());
    }

    public byte[] generatePolicyPdf(String policyNumber) {
        InsurancePolicy policy = policyRepository.findByPolicyNumber(policyNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Policy not found: " + policyNumber));
        
        try (java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream()) {
            com.lowagie.text.Document document = new com.lowagie.text.Document();
            com.lowagie.text.pdf.PdfWriter.getInstance(document, baos);
            document.open();
            
            com.lowagie.text.Font titleFont = new com.lowagie.text.Font(com.lowagie.text.Font.HELVETICA, 18, com.lowagie.text.Font.BOLD);
            com.lowagie.text.Paragraph title = new com.lowagie.text.Paragraph("IVTMS - Vehicle Insurance Policy", titleFont);
            title.setAlignment(com.lowagie.text.Element.ALIGN_CENTER);
            document.add(title);
            document.add(new com.lowagie.text.Paragraph(" "));
            
            document.add(new com.lowagie.text.Paragraph("Policy Number: " + policy.getPolicyNumber()));
            document.add(new com.lowagie.text.Paragraph("Provider: " + policy.getInsuranceProvider()));
            document.add(new com.lowagie.text.Paragraph("Vehicle Registration: " + policy.getVehicle().getRegistrationNumber()));
            document.add(new com.lowagie.text.Paragraph("Start Date: " + policy.getStartDate()));
            document.add(new com.lowagie.text.Paragraph("Expiry Date: " + policy.getExpiryDate()));
            document.add(new com.lowagie.text.Paragraph("Premium Amount: Rs. " + policy.getPremiumAmount()));
            document.add(new com.lowagie.text.Paragraph("Coverage Amount: Rs. " + policy.getCoverageAmount()));
            document.add(new com.lowagie.text.Paragraph("Status: " + policy.getStatus()));
            
            document.close();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Error generating PDF", e);
        }
    }

    private InsuranceDTO mapPolicyToDTO(InsurancePolicy policy) {
        String regNo = "N/A";
        String vehInfo = "N/A";
        if (policy.getVehicle() != null) {
            try {
                regNo = policy.getVehicle().getRegistrationNumber();
                if (regNo == null) regNo = "N/A";
                
                String man = policy.getVehicle().getManufacturer();
                String mod = policy.getVehicle().getModel();
                vehInfo = (man != null ? man : "") + " " + (mod != null ? mod : "");
                vehInfo = vehInfo.trim();
                if (vehInfo.isEmpty()) vehInfo = "N/A";
            } catch (Exception e) {
                regNo = "N/A";
                vehInfo = "N/A";
            }
        }
        return InsuranceDTO.builder()
                .id(policy.getId())
                .policyNumber(policy.getPolicyNumber())
                .policyType(policy.getPolicyType())
                .insuranceProvider(policy.getInsuranceProvider())
                .startDate(policy.getStartDate())
                .expiryDate(policy.getExpiryDate())
                .premiumAmount(policy.getPremiumAmount())
                .coverageAmount(policy.getCoverageAmount())
                .claimHistory(policy.getClaimHistory())
                .documentPath(policy.getDocumentPath())
                .status(policy.getStatus())
                .rejectionReason(policy.getRejectionReason())
                .vehicleRegistration(regNo)
                .vehicleInfo(vehInfo)
                .build();
    }

    private ClaimDTO mapClaimToDTO(InsuranceClaim claim) {
        String regNo = "N/A";
        if (claim.getPolicy() != null && claim.getPolicy().getVehicle() != null) {
            try {
                regNo = claim.getPolicy().getVehicle().getRegistrationNumber();
                if (regNo == null) regNo = "N/A";
            } catch (Exception e) {
                regNo = "N/A";
            }
        }
        return ClaimDTO.builder()
                .claimNumber(claim.getClaimNumber())
                .claimDate(claim.getClaimDate())
                .claimAmount(claim.getClaimAmount())
                .description(claim.getDescription())
                .claimStatus(claim.getClaimStatus())
                .vehicleRegistration(regNo)
                .policyNumber(claim.getPolicy() != null ? claim.getPolicy().getPolicyNumber() : "N/A")
                .build();
    }
}
