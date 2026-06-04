package com.ivtms.service;

import com.ivtms.dto.InspectorStatsDTO;
import com.ivtms.dto.PUCCertificateSummaryDTO;
import com.ivtms.dto.PUCStatusDTO;
import com.ivtms.entity.PUCCertificate;
import com.ivtms.entity.User;
import com.ivtms.entity.Vehicle;
import com.ivtms.exception.BadRequestException;
import com.ivtms.exception.ResourceNotFoundException;
import com.ivtms.repository.DocumentRepository;
import com.ivtms.repository.PUCCertificateRepository;
import com.ivtms.repository.VehicleRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import java.util.Map;
import java.util.HashMap;
import java.util.Optional;
import java.util.Collections;
import java.util.LinkedHashMap;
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
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class PUCService {

    @Autowired
    private PUCCertificateRepository pucRepository;

    @Autowired
    private com.ivtms.repository.PUCAppointmentRepository appointmentRepository;

    @Autowired
    private com.ivtms.repository.UserRepository userRepository;

    @Autowired
    private VehicleRepository vehicleRepository;

    @Autowired
    private DocumentRepository documentRepository;

    @Autowired
    private NotificationService notificationService;

    @Transactional
    public com.ivtms.entity.PUCAppointment bookAppointment(String userEmail, String registrationNumber, com.ivtms.entity.PUCAppointment appointment) {
        User user = userRepository.findByEmailIgnoreCase(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userEmail));
        
        appointment.setUser(user);
        appointment.setRegistrationNumber(registrationNumber);
        appointment.setStatus("SCHEDULED");
        
        return appointmentRepository.save(appointment);
    }

    public List<com.ivtms.entity.PUCAppointment> getUserAppointments(String email) {
        User user = userRepository.findByEmailIgnoreCase(email).orElseThrow();
        return appointmentRepository.findByUserId(user.getId());
    }

    @Transactional
    public PUCCertificate addPUCCertificate(String registrationNumber, PUCCertificate certificate, String inspectorEmail) {
        Vehicle vehicle = vehicleRepository.findByRegistrationNumber(registrationNumber)
                .orElseThrow(() -> new BadRequestException("Test incomplete — cannot generate certificate."));
        
        if (vehicle.getOwner() == null) {
            throw new BadRequestException("Test incomplete — cannot generate certificate.");
        }
        
        // Validate analyzer status
        if (certificate.getAnalyzerStatus() == null || !"ONLINE".equalsIgnoreCase(certificate.getAnalyzerStatus().trim())) {
            throw new BadRequestException("Test incomplete — cannot generate certificate.");
        }
        
        // Validate required telemetry and emission parameters
        if (certificate.getCarbonMonoxideLevel() == null ||
            certificate.getCarbonDioxideLevel() == null ||
            certificate.getHydrocarbonLevel() == null ||
            certificate.getRpm() == null ||
            certificate.getFuelType() == null || certificate.getFuelType().trim().isEmpty() ||
            certificate.getVehicleCategory() == null || certificate.getVehicleCategory().trim().isEmpty() ||
            certificate.getEngineTemperature() == null) {
            throw new BadRequestException("Test incomplete — cannot generate certificate.");
        }
        
        // Check if test completed successfully (result is PASS or FAIL)
        if (!"PASS".equalsIgnoreCase(certificate.getResult()) && !"FAIL".equalsIgnoreCase(certificate.getResult())) {
            throw new BadRequestException("Test incomplete — cannot generate certificate.");
        }

        certificate.setVehicle(vehicle);
        
        if (inspectorEmail != null) {
            User inspector = userRepository.findByEmailIgnoreCase(inspectorEmail).orElse(null);
            certificate.setInspector(inspector);
        }
        
        // Update vehicle status based on PUC result
        if ("PASS".equalsIgnoreCase(certificate.getResult())) {
            vehicle.setStatus("COMPLIANT");
            certificate.setStatus("ACTIVE");
        } else {
            vehicle.setStatus("NON_COMPLIANT");
            certificate.setStatus("NON_COMPLIANT");
        }
        
        vehicleRepository.save(vehicle);
        PUCCertificate savedCertificate = pucRepository.save(certificate);
        
        // Create and save a new Document entity representing the PUC document
        com.ivtms.entity.Document doc = com.ivtms.entity.Document.builder()
                .owner(vehicle.getOwner())
                .vehicle(vehicle)
                .documentType("PUC")
                .documentNumber(savedCertificate.getCertificateNumber())
                .provider(savedCertificate.getCenterName() != null ? savedCertificate.getCenterName() : "IVTMS PUC Center")
                .issueDate(savedCertificate.getTestDate())
                .expiryDate(savedCertificate.getExpiryDate())
                .status("PASS".equalsIgnoreCase(savedCertificate.getResult()) ? "VERIFIED" : "REJECTED")
                .fileUrl("puc_" + savedCertificate.getCertificateNumber() + ".pdf")
                .isActive(true)
                .build();
        doc.setFilePath("uploads/documents/puc_" + savedCertificate.getCertificateNumber() + ".pdf");
        documentRepository.save(doc);
        
        // Send push notification to the owner
        String notificationMsg = "PASS".equalsIgnoreCase(savedCertificate.getResult())
                ? "Your PUC Certificate for vehicle " + vehicle.getRegistrationNumber() + " has been successfully issued. Certificate Number: " + savedCertificate.getCertificateNumber()
                : "Your vehicle " + vehicle.getRegistrationNumber() + " failed the PUC test. Certificate Number: " + savedCertificate.getCertificateNumber() + ". Please address emission compliance immediately.";
        String notificationType = "PASS".equalsIgnoreCase(savedCertificate.getResult()) ? "PUC_ISSUED" : "PUC_FAILED";
        
        notificationService.sendNotification(
                vehicle.getOwner(),
                notificationMsg,
                notificationType
        );
        
        return savedCertificate;
    }

    public List<PUCCertificate> getPUCHistory(String registrationNumber) {
        Vehicle vehicle = vehicleRepository.findByRegistrationNumber(registrationNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with registration number: " + registrationNumber));
        return pucRepository.findByVehicleId(vehicle.getId());
    }

    public byte[] generateLatestPucPdfForVehicle(String registrationNumber) {
        Vehicle vehicle = vehicleRepository.findByRegistrationNumber(registrationNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with registration number: " + registrationNumber));
        PUCCertificate certificate = pucRepository.findTopByVehicleIdOrderByTestDateDesc(vehicle.getId())
                .orElseThrow(() -> new ResourceNotFoundException("No PUC Certificate found for vehicle: " + registrationNumber));
        return generatePucPdf(certificate.getCertificateNumber());
    }

    public byte[] generatePucPdf(String certificateNumber) {
        PUCCertificate certificate = pucRepository.findByCertificateNumber(certificateNumber)
                .orElseThrow(() -> new ResourceNotFoundException("PUC Certificate not found: " + certificateNumber));
        
        try (java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream()) {
            com.lowagie.text.Document document = new com.lowagie.text.Document();
            com.lowagie.text.pdf.PdfWriter.getInstance(document, baos);
            document.open();
            
            com.lowagie.text.Font titleFont = new com.lowagie.text.Font(com.lowagie.text.Font.HELVETICA, 18, com.lowagie.text.Font.BOLD);
            com.lowagie.text.Paragraph title = new com.lowagie.text.Paragraph("IVTMS - PUC Certificate", titleFont);
            title.setAlignment(com.lowagie.text.Element.ALIGN_CENTER);
            document.add(title);
            document.add(new com.lowagie.text.Paragraph(" "));
            
            document.add(new com.lowagie.text.Paragraph("Certificate Number: " + certificate.getCertificateNumber()));
            document.add(new com.lowagie.text.Paragraph("Vehicle Registration: " + certificate.getVehicle().getRegistrationNumber()));
            document.add(new com.lowagie.text.Paragraph("Test Date: " + certificate.getTestDate()));
            document.add(new com.lowagie.text.Paragraph("Valid Until: " + certificate.getExpiryDate()));
            document.add(new com.lowagie.text.Paragraph("Carbon Monoxide (CO): " + certificate.getCarbonMonoxideLevel()));
            document.add(new com.lowagie.text.Paragraph("Hydrocarbon (HC): " + certificate.getHydrocarbonLevel()));
            document.add(new com.lowagie.text.Paragraph("Result: " + certificate.getStatus()));
            
            document.close();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Error generating PDF", e);
        }
    }

    @Transactional(readOnly = true)
    public List<PUCCertificateSummaryDTO> getInspectorHistory(String inspectorEmail, String rcFilter) {
        User inspector = userRepository.findByEmailIgnoreCase(inspectorEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Inspector not found"));
        List<PUCCertificate> certs = pucRepository.findByInspectorIdOrderByTestDateDesc(inspector.getId());
        if (rcFilter != null && !rcFilter.isBlank()) {
            String needle = rcFilter.trim().toUpperCase();
            certs = certs.stream()
                    .filter(c -> c.getVehicle() != null
                            && c.getVehicle().getRegistrationNumber() != null
                            && c.getVehicle().getRegistrationNumber().toUpperCase().contains(needle))
                    .collect(Collectors.toList());
        }
        return certs.stream().map(this::toSummaryDto).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public InspectorStatsDTO getInspectorStats(String inspectorEmail) {
        User inspector = userRepository.findByEmailIgnoreCase(inspectorEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Inspector not found"));
        List<PUCCertificate> certs = pucRepository.findByInspectorIdOrderByTestDateDesc(inspector.getId());

        LocalDate today = LocalDate.now();
        YearMonth thisMonth = YearMonth.now();
        long totalTests = certs.size();
        long compliantCount = certs.stream().filter(c -> "PASS".equalsIgnoreCase(c.getResult())).count();
        long violationCount = certs.stream().filter(c -> "FAIL".equalsIgnoreCase(c.getResult())).count();
        long retestCount = certs.stream()
                .filter(c -> "NON_COMPLIANT".equalsIgnoreCase(c.getStatus()))
                .filter(c -> !"PASS".equalsIgnoreCase(c.getResult()))
                .count();
        long testsToday = certs.stream().filter(c -> today.equals(c.getTestDate())).count();
        long certificatesThisMonth = certs.stream()
                .filter(c -> c.getTestDate() != null && YearMonth.from(c.getTestDate()).equals(thisMonth))
                .count();
        String passRate = totalTests > 0 ? String.format("%.0f%%", compliantCount * 100.0 / totalTests) : "0%";

        List<String> weekLabels = new ArrayList<>();
        List<Long> weeklyTests = new ArrayList<>();
        LocalDate weekStart = today.with(DayOfWeek.MONDAY);
        for (int i = 0; i < 7; i++) {
            LocalDate day = weekStart.plusDays(i);
            weekLabels.add(day.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH));
            long count = certs.stream().filter(c -> day.equals(c.getTestDate())).count();
            weeklyTests.add(count);
        }

        return InspectorStatsDTO.builder()
                .weekLabels(weekLabels)
                .weeklyTests(weeklyTests)
                .compliantCount(compliantCount)
                .violationCount(violationCount)
                .retestCount(retestCount)
                .passRate(passRate)
                .testsToday(testsToday)
                .certificatesThisMonth(certificatesThisMonth)
                .totalTests(totalTests)
                .build();
    }

    @Transactional(readOnly = true)
    public List<PUCStatusDTO> getCitizenFleetPucStatus(String citizenEmail) {
        User user = userRepository.findByEmailIgnoreCase(citizenEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return vehicleRepository.findByOwnerId(user.getId()).stream()
                .map(this::buildPucStatus)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public PUCStatusDTO getCitizenPucStatus(String citizenEmail, String registrationNumber) {
        User user = userRepository.findByEmailIgnoreCase(citizenEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Vehicle vehicle = vehicleRepository.findByRegistrationNumber(registrationNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found"));
        if (vehicle.getOwner() == null || !vehicle.getOwner().getId().equals(user.getId())) {
            throw new BadRequestException("You do not have access to this vehicle's PUC status.");
        }
        return buildPucStatus(vehicle);
    }

    @Transactional(readOnly = true)
    public PUCStatusDTO getPucStatusByRegistration(String registrationNumber) {
        Vehicle vehicle = vehicleRepository.findByRegistrationNumber(registrationNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found"));
        return buildPucStatus(vehicle);
    }

    private PUCStatusDTO buildPucStatus(Vehicle vehicle) {
        PUCCertificate latest = pucRepository.findTopByVehicleIdOrderByTestDateDesc(vehicle.getId()).orElse(null);
        if (latest == null) {
            return PUCStatusDTO.builder()
                    .registrationNumber(vehicle.getRegistrationNumber())
                    .displayStatus("No Certificate")
                    .vehicleCompliance(vehicle.getStatus() != null ? vehicle.getStatus() : "UNKNOWN")
                    .build();
        }
        String displayStatus = resolveDisplayStatus(latest);
        return PUCStatusDTO.builder()
                .registrationNumber(vehicle.getRegistrationNumber())
                .result(latest.getResult())
                .status(latest.getStatus())
                .displayStatus(displayStatus)
                .testDate(latest.getTestDate())
                .expiryDate(latest.getExpiryDate())
                .certificateNumber(latest.getCertificateNumber())
                .carbonMonoxideLevel(latest.getCarbonMonoxideLevel())
                .hydrocarbonLevel(latest.getHydrocarbonLevel())
                .vehicleCompliance(vehicle.getStatus())
                .build();
    }

    private String resolveDisplayStatus(PUCCertificate cert) {
        if (cert.getExpiryDate() != null && cert.getExpiryDate().isBefore(LocalDate.now())) {
            return "Expired";
        }
        if ("FAIL".equalsIgnoreCase(cert.getResult()) || "NON_COMPLIANT".equalsIgnoreCase(cert.getStatus())) {
            return "Failed";
        }
        if ("PASS".equalsIgnoreCase(cert.getResult()) && "ACTIVE".equalsIgnoreCase(cert.getStatus())) {
            return "Valid";
        }
        return cert.getResult() != null ? cert.getResult() : "Unknown";
    }

    private PUCCertificateSummaryDTO toSummaryDto(PUCCertificate cert) {
        String regNo = null;
        if (cert.getVehicle() != null) {
            try {
                regNo = cert.getVehicle().getRegistrationNumber();
            } catch (Exception e) {
                regNo = "N/A";
            }
        }
        return PUCCertificateSummaryDTO.builder()
                .id(cert.getId())
                .certificateNumber(cert.getCertificateNumber())
                .registrationNumber(regNo)
                .testDate(cert.getTestDate())
                .expiryDate(cert.getExpiryDate())
                .carbonMonoxideLevel(cert.getCarbonMonoxideLevel())
                .hydrocarbonLevel(cert.getHydrocarbonLevel())
                .carbonDioxideLevel(cert.getCarbonDioxideLevel())
                .result(cert.getResult())
                .status(cert.getStatus())
                .fuelType(cert.getFuelType())
                .build();
    }

    @Transactional
    public PUCCertificate overridePUCStatus(Long pucId, String newStatus, String result, String officerEmail) {
        PUCCertificate cert = pucRepository.findById(pucId)
                .orElseThrow(() -> new ResourceNotFoundException("PUC Certificate not found: " + pucId));
        
        cert.setStatus(newStatus);
        cert.setResult(result);
        
        Vehicle vehicle = cert.getVehicle();
        if (vehicle != null) {
            if ("PASS".equalsIgnoreCase(result) && "ACTIVE".equalsIgnoreCase(newStatus)) {
                vehicle.setStatus("COMPLIANT");
            } else {
                vehicle.setStatus("NON_COMPLIANT");
            }
            vehicleRepository.save(vehicle);
        }
        
        pucRepository.save(cert);
        
        if (vehicle != null && vehicle.getOwner() != null) {
            notificationService.sendNotification(vehicle.getOwner(),
                    "Your PUC Certificate " + cert.getCertificateNumber() + " has been manually overridden to " + newStatus + " (" + result + ") by RTO.",
                    "PUC_OVERRIDDEN");
        }
        
        return cert;
    }
}
