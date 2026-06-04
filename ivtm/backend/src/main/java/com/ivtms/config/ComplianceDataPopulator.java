package com.ivtms.config;

import com.ivtms.entity.*;
import com.ivtms.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;

// @Component
public class ComplianceDataPopulator implements CommandLineRunner {

    @Autowired private VehicleRepository vehicleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private InsurancePolicyRepository insuranceRepository;
    @Autowired private PUCCertificateRepository pucRepository;
    @Autowired private PermitRepository permitRepository;
    @Autowired private FraudCaseRepository fraudCaseRepository;

    @Override
    public void run(String... args) throws Exception {
        if (vehicleRepository.count() > 0) return;

        User owner = userRepository.findByEmail("john@example.com").orElse(null);
        if (owner == null) return;

        // 1. Fully Compliant Vehicle
        Vehicle v1 = createVehicle("MH-12-AB-1234", "Maruti", "Swift", 2022, "Petrol", owner);
        createInsurance(v1, "INS-1001", "HDFC ERGO", LocalDate.now().plusMonths(6), "VERIFIED");
        createPUC(v1, "PUC-2001", "PASS", LocalDate.now().plusMonths(3), "GOOD");
        createPermit(v1, "PRM-3001", "National", LocalDate.now().plusYears(1), "ACTIVE");

        // 2. Expired Insurance (Non-Compliant)
        Vehicle v2 = createVehicle("MH-14-XY-5678", "Toyota", "Innova", 2019, "Diesel", owner);
        createInsurance(v2, "INS-1002", "ICICI Lombard", LocalDate.now().minusDays(10), "EXPIRED");
        createPUC(v2, "PUC-2002", "PASS", LocalDate.now().plusMonths(2), "MODERATE");

        // 3. Expiring Soon (PUC expiring in 5 days)
        Vehicle v3 = createVehicle("MH-01-BK-9999", "Tata", "Nexon", 2023, "EV", owner);
        createInsurance(v3, "INS-1003", "Bajaj Allianz", LocalDate.now().plusMonths(11), "VERIFIED");
        createPUC(v3, "PUC-2003", "PASS", LocalDate.now().plusDays(5), "GOOD");

        // 4. Fraud Flagged
        Vehicle v4 = createVehicle("MH-14-GH-5555", "Hyundai", "Creta", 2021, "Petrol", owner);
        createInsurance(v4, "INS-1004", "SBI General", LocalDate.now().plusMonths(4), "VERIFIED");
        createPUC(v4, "PUC-2004", "PASS", LocalDate.now().plusMonths(1), "POOR");
        createFraud(v4, "Stolen vehicle reported", "Stolen", "HIGH", "Open");

        // 5. Minor Issue (Score >= 80 but not fully compliant, e.g., insurance pending)
        Vehicle v5 = createVehicle("MH-12-RT-7777", "Mahindra", "XUV700", 2023, "Diesel", owner);
        createInsurance(v5, "INS-1005", "New India", LocalDate.now().plusMonths(8), "PENDING_VERIFICATION");
        createPUC(v5, "PUC-2005", "PASS", LocalDate.now().plusMonths(6), "GOOD");

        System.out.println("Test compliance data populated.");
    }

    private Vehicle createVehicle(String regNo, String make, String model, int year, String fuel, User owner) {
        Vehicle v = Vehicle.builder()
                .registrationNumber(regNo)
                .manufacturer(make)
                .model(model)
                .manufacturingYear(year)
                .fuelType(fuel)
                .owner(owner)
                .status("ACTIVE")
                .build();
        return vehicleRepository.save(v);
    }

    private void createInsurance(Vehicle v, String polNo, String provider, LocalDate expiry, String status) {
        InsurancePolicy p = InsurancePolicy.builder()
                .vehicle(v)
                .policyNumber(polNo)
                .insuranceProvider(provider)
                .expiryDate(expiry)
                .status(status)
                .build();
        insuranceRepository.save(p);
    }

    private void createPUC(Vehicle v, String certNo, String result, LocalDate expiry, String aqi) {
        PUCCertificate p = PUCCertificate.builder()
                .vehicle(v)
                .certificateNumber(certNo)
                .testDate(LocalDate.now().minusMonths(1))
                .expiryDate(expiry)
                .result(result)
                .status("ACTIVE")
                .aqiZone(aqi)
                .build();
        pucRepository.save(p);
    }

    private void createPermit(Vehicle v, String permitNo, String type, LocalDate expiry, String status) {
        Permit p = Permit.builder()
                .vehicle(v)
                .permitNumber(permitNo)
                .permitType(type)
                .expiryDate(expiry)
                .status(status)
                .build();
        permitRepository.save(p);
    }

    private void createFraud(Vehicle v, String reason, String type, String severity, String status) {
        FraudCase f = FraudCase.builder()
                .vehicleNo(v.getRegistrationNumber())
                .details(reason)
                .flagType(type)
                .severity(severity)
                .status(status)
                .reportedDate(LocalDateTime.now())
                .build();
        fraudCaseRepository.save(f);
    }
}
