package com.ivtms.entity;

import jakarta.persistence.PostPersist;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class FraudCaseEntityListener {

    private static com.ivtms.service.NotificationService notificationService;
    private static com.ivtms.repository.UserRepository userRepository;
    private static com.ivtms.repository.VehicleRepository vehicleRepository;

    @Autowired
    public void init(com.ivtms.service.NotificationService notificationService,
                     com.ivtms.repository.UserRepository userRepository,
                     com.ivtms.repository.VehicleRepository vehicleRepository) {
        FraudCaseEntityListener.notificationService = notificationService;
        FraudCaseEntityListener.userRepository = userRepository;
        FraudCaseEntityListener.vehicleRepository = vehicleRepository;
    }

    @PostPersist
    public void onPostPersist(FraudCase fraudCase) {
        if (notificationService == null) return;
        
        try {
            // Find owner of vehicle
            User owner = null;
            if (fraudCase.getVehicleNo() != null && vehicleRepository != null) {
                owner = vehicleRepository.findByRegistrationNumber(fraudCase.getVehicleNo())
                    .map(v -> v.getOwner())
                    .orElse(null);
            }
            
            // Notify the owner (if citizen/user)
            if (owner != null) {
                String message = String.format("Alert: Fraud case (%s) has been opened for your vehicle %s. Details: %s",
                        fraudCase.getFlagType(), fraudCase.getVehicleNo(), fraudCase.getDetails());
                notificationService.sendNotification(owner, message, "FRAUD_ALERT");
            }
            
            // Also notify RTO officers
            if (userRepository != null) {
                String officerMsg = String.format("New Fraud Case #%s opened for Vehicle %s. Type: %s. Risk Score: %d%%.",
                        fraudCase.getId(), fraudCase.getVehicleNo(), fraudCase.getFlagType(), fraudCase.getRiskScore() != null ? fraudCase.getRiskScore() : 0);
                
                // Fetch all RTO/ADMIN users
                java.util.List<User> rtoOfficers = userRepository.findAll().stream()
                        .filter(u -> u.getRole() != null && (u.getRole().contains("RTO") || u.getRole().contains("ADMIN")))
                        .toList();
                        
                for (User officer : rtoOfficers) {
                    notificationService.sendNotification(officer, officerMsg, "NEW_FRAUD_CASE");
                }
            }
        } catch (Exception e) {
            org.slf4j.LoggerFactory.getLogger(FraudCaseEntityListener.class)
                .warn("Failed to generate notifications for new fraud case: {}", e.getMessage());
        }
    }
}
