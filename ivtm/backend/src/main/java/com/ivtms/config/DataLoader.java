package com.ivtms.config;

import com.ivtms.entity.*;
import com.ivtms.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import java.util.Map;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.Optional;
import java.util.LinkedHashMap;
import java.util.stream.Collectors;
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

@Component
public class DataLoader implements CommandLineRunner {

    @Autowired private UserRepository userRepository;
    @Autowired private VehicleRepository vehicleRepository;
    @Autowired private InsurancePolicyRepository insuranceRepository;
    @Autowired private PUCCertificateRepository pucRepository;
    @Autowired private ComplianceCaseRepository complianceCaseRepository;
    @Autowired private FraudCaseRepository fraudCaseRepository;
    @Autowired private AqiRecordRepository aqiRecordRepository;
    @Autowired private AuditLogRepository auditLogRepository;
    @Autowired private SystemSettingRepository systemSettingRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) throws Exception {
        System.out.println("Starting comprehensive database seeding...");

        // 1. Base / Official Accounts Seeding
        User admin = createUser("admin@ivtms.gov.in", "111122223333", "System Admin", "ADMIN", "admin_password", "Admin", "9876543210");
        User rto = createUser("rto@ivtms.gov.in", "222233334444", "RTO Officer", "RTO", "rto_password", "Operations", "9876543211");
        User inspector = createUser("inspector@ivtms.gov.in", "333344445555", "PUC Inspector", "INSPECTOR", "inspector_password", "MH-12-0045", "9876543212");
        User citizen = createUser("john@example.com", "444455556666", "John Doe", "CITIZEN", "user_password", "General", "9876543213");
        User citizen2 = createUser("sarah@example.com", "555566667777", "Sarah Jenkins", "CITIZEN", "user_password", "General", "9876543214");
        User citizen3 = createUser("amit@example.com", "666677778888", "Amit Sharma", "CITIZEN", "user_password", "General", "9876543215");
        User citizen4 = createUser("robert@example.com", "777788889999", "Robert Smith", "CITIZEN", "user_password", "General", "9876543216");
        User citizen5 = createUser("priya@example.com", "888899990000", "Priya Patel", "CITIZEN", "user_password", "General", "9876543217");
        User auditor = createUser("auditor@ivtms.gov.in", "999900001111", "Senior Auditor", "AUDITOR", "auditor_password", "Audit", "9876543218");
        User officer2 = createUser("rto2@ivtms.gov.in", "101020203030", "Officer K. Mehta", "RTO", "rto_password", "West Pune", "9876543219");

        // 2. Vehicles Seeding (10 vehicles)
        Vehicle v1 = createVehicle("MH-12-AB-1234", "Tata", "Nexon EV", 2023, "Electric", "Four Wheeler", "White", 5, "MH-12-E-99999", "CH-TATA-EV-982183", citizen, "COMPLIANT", "ACTIVE", "Kothrud Depot");
        Vehicle v2 = createVehicle("MH-14-XY-5678", "Maruti Suzuki", "Swift", 2021, "Petrol", "Four Wheeler", "Red", 5, "MH-14-P-88888", "CH-MS-PET-182749", citizen, "NON_COMPLIANT", "ACTIVE", "Chinchwad Depot");
        Vehicle v3 = createVehicle("MH-01-BK-9999", "Toyota", "Innova Hycross", 2024, "Hybrid", "Four Wheeler", "Pearl White", 7, "MH-01-H-77777", "CH-TY-HYB-998811", citizen2, "COMPLIANT", "ACTIVE", "Mumbai Central Depot");
        Vehicle v4 = createVehicle("MH-12-RT-7777", "Mahindra", "XUV700", 2022, "Diesel", "Four Wheeler", "Midnight Blue", 7, "MH-12-D-66666", "CH-MHD-DSL-298374", citizen3, "COMPLIANT", "ACTIVE", "Kothrud Depot");
        Vehicle v5 = createVehicle("MH-14-GH-5555", "Hyundai", "i20", 2020, "Petrol", "Four Wheeler", "Polar White", 5, "MH-14-P-55555", "CH-HY-PET-553412", citizen2, "NON_COMPLIANT", "SUSPENDED", "Chinchwad Depot");
        Vehicle v6 = createVehicle("MH-12-QS-8888", "Ola Electric", "S1 Pro", 2023, "Electric", "Two Wheeler", "Jet Black", 2, "MH-12-O-11111", "CH-OLA-EV-772299", citizen4, "COMPLIANT", "ACTIVE", "Pune Depot");
        Vehicle v7 = createVehicle("MH-12-KK-1111", "Hero MotoCorp", "Splendor+", 2018, "Petrol", "Two Wheeler", "Black Silver", 2, "MH-12-H-22222", "CH-HM-PET-448833", citizen5, "NON_COMPLIANT", "ACTIVE", "Hadapsar Depot");
        Vehicle v8 = createVehicle("MH-14-LL-2222", "BharatBenz", "1917R Truck", 2019, "Diesel", "Heavy Vehicle", "Yellow", 3, "MH-14-B-33333", "CH-BB-HVY-909012", citizen3, "NON_COMPLIANT", "ACTIVE", "Chinchwad Depot");
        Vehicle v9 = createVehicle("MH-12-MM-3333", "Eicher", "Pro 2049 CNG", 2022, "CNG", "Commercial", "Blue", 3, "MH-12-C-44444", "CH-EI-CNG-887755", citizen4, "COMPLIANT", "ACTIVE", "Hadapsar Depot");
        Vehicle v10 = createVehicle("MH-02-ZZ-0001", "Tesla", "Model 3", 2024, "Electric", "Four Wheeler", "Solid Black", 5, "MH-02-T-00000", "CH-TS-EV-1002003", citizen5, "COMPLIANT", "ACTIVE", "Mumbai West Depot");

        // 3. Insurance Policies Seeding (10 policies)
        createInsurance(v1, "INS-10001", "HDFC ERGO", "Comprehensive", LocalDate.now().minusMonths(1), LocalDate.now().plusMonths(11), 15000.0, "VERIFIED");
        createInsurance(v2, "INS-10002", "ICICI Lombard", "Third Party", LocalDate.now().minusYears(1), LocalDate.now().minusDays(15), 6500.0, "EXPIRED");
        createInsurance(v3, "INS-10003", "Bajaj Allianz", "Comprehensive", LocalDate.now().minusMonths(3), LocalDate.now().plusMonths(9), 22000.0, "VERIFIED");
        createInsurance(v4, "INS-10004", "SBI General", "Comprehensive", LocalDate.now().minusMonths(2), LocalDate.now().plusMonths(10), 18500.0, "VERIFIED");
        createInsurance(v5, "INS-10005", "New India Assurance", "Comprehensive", LocalDate.now().minusMonths(6), LocalDate.now().plusMonths(6), 12000.0, "PENDING_VERIFICATION");
        createInsurance(v6, "INS-10006", "Acko General", "Comprehensive", LocalDate.now().minusMonths(4), LocalDate.now().plusMonths(8), 3500.0, "VERIFIED");
        createInsurance(v7, "INS-10007", "Tata AIG", "Third Party", LocalDate.now().minusYears(1), LocalDate.now().minusMonths(1), 2200.0, "REJECTED");
        createInsurance(v8, "INS-10008", "United India Insurance", "Commercial Comprehensive", LocalDate.now().minusMonths(5), LocalDate.now().plusMonths(7), 45000.0, "VERIFIED");
        createInsurance(v9, "INS-10009", "Reliance General", "Third Party", LocalDate.now().minusMonths(1), LocalDate.now().plusMonths(11), 8500.0, "VERIFIED");
        createInsurance(v10, "INS-10010", "HDFC ERGO", "Comprehensive", LocalDate.now().minusDays(5), LocalDate.now().plusMonths(12), 32000.0, "PENDING_VERIFICATION");

        // 4. PUC Certificates Seeding (10 certificates)
        createPUC(v1, "PUC-20001", "Kothrud PUC Center", LocalDate.now().minusMonths(1), LocalDate.now().plusMonths(5), 0.02, 35.0, "PASS", "ACTIVE", "GOOD", inspector);
        createPUC(v2, "PUC-20002", "Chinchwad Gas Emission Station", LocalDate.now().minusMonths(7), LocalDate.now().minusMonths(1), 1.25, 420.0, "FAIL", "EXPIRED", "UNHEALTHY", inspector);
        createPUC(v3, "PUC-20003", "Central Eco Check", LocalDate.now().minusMonths(2), LocalDate.now().plusMonths(4), 0.00, 0.0, "PASS", "ACTIVE", "GOOD", inspector);
        createPUC(v4, "PUC-20004", "Kothrud PUC Center", LocalDate.now().minusMonths(5), LocalDate.now().plusMonths(1), 0.35, 120.0, "PASS", "ACTIVE", "MODERATE", inspector);
        createPUC(v5, "PUC-20005", "Chinchwad Gas Emission Station", LocalDate.now().minusMonths(3), LocalDate.now().plusMonths(3), 2.45, 850.0, "FAIL", "NON_COMPLIANT", "HAZARDOUS", inspector);
        createPUC(v6, "PUC-20006", "Pune Green Zone Station", LocalDate.now().minusMonths(4), LocalDate.now().plusMonths(8), 0.00, 0.0, "PASS", "ACTIVE", "GOOD", inspector);
        createPUC(v7, "PUC-20007", "Hadapsar Eco Check", LocalDate.now().minusYears(1), LocalDate.now().minusMonths(6), 0.98, 220.0, "PASS", "EXPIRED", "MODERATE", inspector);
        createPUC(v8, "PUC-20008", "Chinchwad Gas Emission Station", LocalDate.now().minusMonths(1), LocalDate.now().plusMonths(5), 3.20, 1120.0, "FAIL", "NON_COMPLIANT", "HAZARDOUS", inspector);
        createPUC(v9, "PUC-20009", "Hadapsar Eco Check", LocalDate.now().minusMonths(2), LocalDate.now().plusMonths(4), 0.12, 60.0, "PASS", "ACTIVE", "GOOD", inspector);
        createPUC(v10, "PUC-20010", "Mumbai Coastal Emission Station", LocalDate.now().minusMonths(1), LocalDate.now().plusMonths(11), 0.00, 0.0, "PASS", "ACTIVE", "GOOD", inspector);
        createPUC(v1, "PUC-20011", "Pune North RTO Center", LocalDate.now().minusDays(2), LocalDate.now().plusMonths(6), 0.15, 75.0, "PASS", "PENDING", "GOOD", inspector);
        createPUC(v3, "PUC-20012", "Pune East RTO Center", LocalDate.now().minusDays(1), LocalDate.now().plusMonths(6), 0.22, 90.0, "PASS", "PENDING", "GOOD", inspector);

        // 5. Compliance Cases Seeding (5 cases)
        createComplianceCase("MH-12-AB-1234", "John Doe", "VERIFIED", "ACTIVE", "ACTIVE", "ACTIVE", "COMPLIANT", LocalDateTime.now().minusHours(2), Collections.emptyList());
        createComplianceCase("MH-14-XY-5678", "John Doe", "EXPIRED", "EXPIRED", "ACTIVE", "ACTIVE", "NON_COMPLIANT", LocalDateTime.now().minusHours(6), Arrays.asList("Insurance Expired 15 days ago", "PUC Test Expired 30 days ago"));
        createComplianceCase("MH-12-RT-7777", "Amit Sharma", "VERIFIED", "ACTIVE", "EXPIRED", "ACTIVE", "PARTIAL", LocalDateTime.now().minusHours(1), Arrays.asList("Road Tax Overdue"));
        createComplianceCase("MH-14-GH-5555", "Sarah Jenkins", "PENDING_VERIFICATION", "FAIL", "ACTIVE", "EXPIRED", "NON_COMPLIANT", LocalDateTime.now().minusDays(1), Arrays.asList("Emission Test Failed (HAZARDOUS)", "Pending Insurance Document Verification"));
        createComplianceCase("MH-14-LL-2222", "Amit Sharma", "VERIFIED", "FAIL", "ACTIVE", "ACTIVE", "NON_COMPLIANT", LocalDateTime.now().minusHours(4), Arrays.asList("Emission Test Failed (HAZARDOUS) for Heavy Diesel"));

        // 6. Fraud Cases Seeding (5 cases)
        createFraudCase("FRD-00001", "MH-14-XY-5678", "John Doe", "FAKE_INSURANCE", 94, "https://evidences.ivtms.gov.in/ins/MH14XY5678", "Open", LocalDateTime.now().minusDays(3), "The HDFC policy document uploaded has altered expiry date text.");
        createFraudCase("FRD-00002", "MH-14-GH-5555", "Sarah Jenkins", "DUPLICATE_REGISTRATION", 88, "https://evidences.ivtms.gov.in/reg/MH14GH5555", "Open", LocalDateTime.now().minusDays(5), "Chassis number CH-HY-PET-553412 matches an active vehicle in Gujarat.");
        createFraudCase("FRD-00003", "MH-12-KK-1111", "Priya Patel", "DOCUMENT_FORGERY", 75, "https://evidences.ivtms.gov.in/docs/MH12KK1111", "Open", LocalDateTime.now().minusDays(12), "Aadhaar Card copy of the applicant was verified as genuine after physical check.");
        createFraudCase("FRD-00004", "MH-14-LL-2222", "Amit Sharma", "IDENTITY_THEFT", 95, "https://evidences.ivtms.gov.in/id/MH14LL2222", "Open", LocalDateTime.now().minusDays(2), "The biometric authentication of Aadhaar linked to vehicle did not match the owner footprint.");
        createFraudCase("FRD-00005", "MH-12-MM-3333", "Robert Smith", "FAKE_INSURANCE", 82, "https://evidences.ivtms.gov.in/ins/MH12MM3333", "Open", LocalDateTime.now().minusDays(15), "Case resolved; correct policy verified through digital Vahan API.");

        // 7. AQI Monitoring Seeding (5 cases)
        createAqiRecord("West Pune", "Kothrud Bus Depot", 92, "MODERATE", 240, 18, false);
        createAqiRecord("PCMC Region", "Chinchwad Transport Hub", 185, "UNHEALTHY", 450, 48, true);
        createAqiRecord("Pune East", "Hadapsar Industrial Depot", 112, "MODERATE", 310, 24, false);
        createAqiRecord("South Pune", "Swargate Central Terminus", 225, "HAZARDOUS", 620, 89, true);
        createAqiRecord("Mumbai Central", "Mumbai Depot A", 45, "GOOD", 180, 2, false);

        // 8. Audit Logs Seeding (10 logs)
        createAuditLog("admin@ivtms.gov.in", "System Admin", "LOGIN", "SystemSecurity", "SUCCESS", "192.168.1.10", "System Admin logged in successfully from Chrome/Windows.", 1L, "", "");
        createAuditLog("rto@ivtms.gov.in", "RTO Officer", "APPROVE", "InsurancePolicy", "SUCCESS", "192.168.1.15", "Approved pending insurance policy for vehicle MH-12-AB-1234.", 1L, "PENDING", "VERIFIED");
        createAuditLog("rto@ivtms.gov.in", "RTO Officer", "REJECT", "InsurancePolicy", "SUCCESS", "192.168.1.15", "Rejected forged insurance policy INS-10007 for vehicle MH-12-KK-1111.", 7L, "PENDING", "REJECTED");
        createAuditLog("inspector@ivtms.gov.in", "PUC Inspector", "CREATE", "PUCCertificate", "SUCCESS", "192.168.1.20", "Generated new emission PUC certificate (PASS) for vehicle MH-01-BK-9999.", 3L, "", "");
        createAuditLog("rto@ivtms.gov.in", "RTO Officer", "UPDATE", "SystemSettings", "SUCCESS", "192.168.1.15", "Changed notification threshold period from 15 days to 30 days.", 1L, "15", "30");
        createAuditLog("admin@ivtms.gov.in", "System Admin", "UPDATE", "UserAccount", "SUCCESS", "192.168.1.10", "Suspended inactive/uncompliant citizen account sarah@example.com.", 5L, "Active", "Suspended");
        createAuditLog("rto@ivtms.gov.in", "RTO Officer", "UPDATE", "ComplianceCase", "SUCCESS", "192.168.1.15", "Marked vehicle MH-14-XY-5678 as NON_COMPLIANT due to expired credentials.", 2L, "COMPLIANT", "NON_COMPLIANT");
        createAuditLog("rto@ivtms.gov.in", "RTO Officer", "UPDATE", "FraudCase", "SUCCESS", "192.168.1.15", "Escalated high-risk duplicate RC anomaly for vehicle MH-14-GH-5555 to Under Review.", 2L, "OPEN", "UNDER_REVIEW");
        createAuditLog("admin@ivtms.gov.in", "System Admin", "DELETE", "UserAccount", "SUCCESS", "192.168.1.10", "Deleted corrupted test registration entries from local database.", 999L, "", "");
        createAuditLog("rto@ivtms.gov.in", "RTO Officer", "LOGOUT", "SystemSecurity", "SUCCESS", "192.168.1.15", "RTO Officer logged out successfully.", 2L, "", "");

        // 9. Master System Settings Seeding
        createSetting("rto.jurisdiction.name", "West Zone RTO - Pune", "General Parameters", "Name of the local RTO region");
        createSetting("rto.autoapprove.enabled", "false", "General Parameters", "If enabled, matches Vahan API and auto approves genuine docs");
        createSetting("system.session.timeout", "30", "General Parameters", "Session timeout inside administration dashboard");
        createSetting("ml.chassis.sensitivity", "92", "ML Fraud Thresholds", "Minimum similarity percentage for chassis matching scans");
        createSetting("ml.risk.threshold", "75", "ML Fraud Thresholds", "AI Flag threshold trigger for fraud review list");
        createSetting("notification.insurance.expiry", "30", "Notification Rules", "Trigger warning notifications N days before insurance expiry");
        createSetting("notification.puc.expiry", "15", "Notification Rules", "Trigger warning notifications N days before PUC expiry");
        createSetting("regional.depot.emission.limit", "150", "Regional Settings", "Depot carbon AQI standard emission threshold level");

        System.out.println("Comprehensive database seeding finished successfully!");
    }

    private User createUser(String email, String aadhaar, String name, String role, String password, String dept, String phone) {
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            user = userRepository.findByAadhaarNumber(aadhaar).orElse(null);
        }

        if (user == null) {
            user = User.builder()
                    .fullName(name)
                    .email(email)
                    .password(passwordEncoder.encode(password))
                    .aadhaarNumber(aadhaar)
                    .role(role)
                    .status("Active")
                    .department(dept)
                    .phone(phone)
                    .address("RTO Road, Sector 5, Pune")
                    .createdAt(LocalDateTime.now())
                    .build();
            System.out.println("Seeding User: " + email);
        } else {
            user.setPassword(passwordEncoder.encode(password));
            user.setRole(role);
            user.setDepartment(dept);
            user.setPhone(phone);
        }
        return userRepository.save(user);
    }

    private Vehicle createVehicle(String regNo, String make, String model, int year, String fuel, String category, String color, int seats, String engNo, String chNo, User owner, String status, String opStatus, String depot) {
        Vehicle v = vehicleRepository.findByRegistrationNumber(regNo).orElse(null);
        if (v == null) {
            v = Vehicle.builder()
                    .registrationNumber(regNo)
                    .manufacturer(make)
                    .model(model)
                    .manufacturingYear(year)
                    .fuelType(fuel)
                    .vehicleCategory(category)
                    .color(color)
                    .seatingCapacity(seats)
                    .engineNumber(engNo)
                    .chassisNumber(chNo)
                    .owner(owner)
                    .status(status)
                    .vehicleType(category)
                    .operationalStatus(opStatus)
                    .assignedDepot(depot)
                    .build();
            System.out.println("Seeding Vehicle: " + regNo);
            return vehicleRepository.save(v);
        }
        return v;
    }

    private void createInsurance(Vehicle v, String polNo, String provider, String type, LocalDate start, LocalDate expiry, Double premium, String status) {
        if (!insuranceRepository.findByPolicyNumber(polNo).isPresent()) {
            InsurancePolicy p = InsurancePolicy.builder()
                    .vehicle(v)
                    .policyNumber(polNo)
                    .insuranceProvider(provider)
                    .policyType(type)
                    .startDate(start)
                    .expiryDate(expiry)
                    .premiumAmount(premium)
                    .coverageAmount(premium * 10.0)
                    .status(status)
                    .build();
            insuranceRepository.save(p);
        }
    }

    private void createPUC(Vehicle v, String certNo, String center, LocalDate test, LocalDate expiry, Double co, Double hc, String result, String status, String aqi, User inspector) {
        var existing = pucRepository.findByCertificateNumber(certNo);
        if (!existing.isPresent()) {
            PUCCertificate p = PUCCertificate.builder()
                    .vehicle(v)
                    .certificateNumber(certNo)
                    .centerName(center)
                    .testDate(test)
                    .expiryDate(expiry)
                    .carbonMonoxideLevel(co)
                    .hydrocarbonLevel(hc)
                    .result(result)
                    .status(status)
                    .aqiZone(aqi)
                    .inspector(inspector)
                    .build();
            pucRepository.save(p);
        } else {
            existing.ifPresent(existingPuc -> {
                existingPuc.setStatus(status);
                existingPuc.setResult(result);
                pucRepository.save(existingPuc);
            });
        }
    }

    private void createComplianceCase(String regNo, String owner, String ins, String puc, String tax, String fitness, String status, LocalDateTime checked, List<String> issues) {
        if (!complianceCaseRepository.findByVehicleRegistrationNumber(regNo).isPresent()) {
            ComplianceCase c = ComplianceCase.builder()
                    .vehicleRegistrationNumber(regNo)
                    .ownerName(owner)
                    .insuranceStatus(ins)
                    .pucStatus(puc)
                    .taxStatus(tax)
                    .fitnessStatus(fitness)
                    .overallStatus(status)
                    .lastChecked(checked)
                    .openIssues(issues)
                    .build();
            complianceCaseRepository.save(c);
        }
    }

    private void createFraudCase(String caseNo, String regNo, String owner, String type, int risk, String evidence, String status, LocalDateTime reported, String comments) {
        List<FraudCase> existing = java.util.Optional.ofNullable(fraudCaseRepository.findByVehicleNo(regNo)).orElse(java.util.Collections.emptyList());
        if (existing.isEmpty()) {
            FraudCase f = FraudCase.builder()
                    .vehicleNo(regNo)
                    .reportedBy(owner)
                    .flagType(type)
                    .reportedDate(reported)
                    .severity(risk >= 85 ? "High" : risk >= 50 ? "Medium" : "Low")
                    .status(status)
                    .riskScore(risk)
                    .evidenceLinks(evidence)
                    .details(comments)
                    .remarks(comments)
                    .build();
            fraudCaseRepository.save(f);
        } else {
            for (FraudCase f : existing) {
                f.setStatus(status);
                fraudCaseRepository.save(f);
            }
        }
    }

    private void createAqiRecord(String region, String depot, int level, String category, int count, int nonCompliant, boolean alert) {
        AqiRecord a = AqiRecord.builder()
                .region(region)
                .depotName(depot)
                .aqiLevel(level)
                .emissionCategory(category)
                .measuredAt(LocalDateTime.now().minusMinutes(30))
                .vehicleCount(count)
                .nonCompliantVehicleCount(nonCompliant)
                .alertTriggered(alert)
                .build();
        aqiRecordRepository.save(a);
    }

    private void createAuditLog(String email, String user, String action, String resource, String status, String ip, String details, Long entityId, String oldVal, String newVal) {
        AuditLog log = AuditLog.builder()
                .userEmail(email)
                .performedBy(user)
                .action(action)
                .resource(resource)
                .status(status)
                .ipAddress(ip)
                .details(details)
                .entityId(entityId)
                .oldValue(oldVal)
                .newValue(newVal)
                .timestamp(LocalDateTime.now().minusHours(3))
                .build();
        auditLogRepository.save(log);
    }

    private void createSetting(String key, String val, String category, String desc) {
        if (!systemSettingRepository.findByKey(key).isPresent()) {
            SystemSetting s = SystemSetting.builder()
                    .key(key)
                    .value(val)
                    .category(category)
                    .description(desc)
                    .build();
            systemSettingRepository.save(s);
        }
    }
}
