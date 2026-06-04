package com.ivtms.scheduler;

import com.ivtms.entity.ComplianceCase;
import com.ivtms.entity.User;
import com.ivtms.entity.Vehicle;
import com.ivtms.repository.VehicleRepository;
import com.ivtms.service.ComplianceService;
import com.ivtms.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Component
public class ComplianceScheduler {

    private static final Logger log = LoggerFactory.getLogger(ComplianceScheduler.class);

    @Autowired
    private VehicleRepository vehicleRepository;

    @Autowired
    private ComplianceService complianceService;

    @Autowired
    private NotificationService notificationService;

    @Scheduled(cron = "0 0 1 * * *")
    public void runNightlyComplianceCheck() {
        log.info("Starting nightly vehicle compliance verification check...");
        List<Vehicle> vehicles = vehicleRepository.findAll();
        for (Vehicle v : vehicles) {
            try {
                String oldStatus = null;
                var oldCaseOpt = complianceService.getRecordByRegistration(v.getRegistrationNumber());
                if (oldCaseOpt.isPresent()) {
                    oldStatus = oldCaseOpt.get().getOverallStatus();
                }

                ComplianceCase compCase = complianceService.recomputeComplianceForVehicle(v.getId());
                
                // If it became NON_COMPLIANT, send warning notification to citizen
                if ("NON_COMPLIANT".equals(compCase.getOverallStatus()) && !"NON_COMPLIANT".equals(oldStatus)) {
                    User owner = v.getOwner();
                    if (owner != null) {
                        notificationService.sendNotification(
                                owner,
                                "Compliance Warning: Your vehicle " + v.getRegistrationNumber() + " has been flagged as NON_COMPLIANT due to document expiry or failed tests.",
                                "COMPLIANCE_ALERT"
                        );
                        log.info("Compliance alert notification sent to owner of vehicle: {}", v.getRegistrationNumber());
                    }
                }
            } catch (Exception e) {
                log.error("Failed to run nightly compliance audit check for vehicle: {}", v.getRegistrationNumber(), e);
            }
        }
        log.info("Nightly compliance check completed.");
    }
}
