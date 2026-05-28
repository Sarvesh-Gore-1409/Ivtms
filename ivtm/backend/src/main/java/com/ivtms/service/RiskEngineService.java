package com.ivtms.service;

import com.ivtms.entity.Application;
import com.ivtms.entity.FraudCase;
import com.ivtms.repository.FraudCaseRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class RiskEngineService {

    @Autowired
    private FraudCaseRepository fraudCaseRepository;

    /**
     * Calculates the fraud risk score (0-100) for a given application.
     * LOW Risk: < 30
     * MEDIUM Risk: 31-70
     * HIGH Risk: > 70
     */
    public int calculateRiskScore(Application app) {
        int riskScore = 10; // Base risk

        // 1. Check document availability
        if (app.getIdentityProofUrl() == null || app.getIdentityProofUrl().isEmpty()) riskScore += 15;
        if (app.getAddressProofUrl() == null || app.getAddressProofUrl().isEmpty()) riskScore += 15;
        
        if ("New Registration".equalsIgnoreCase(app.getType())) {
            if (app.getVehicleInvoiceUrl() == null || app.getVehicleInvoiceUrl().isEmpty()) riskScore += 20;
            if (app.getInsuranceDocUrl() == null || app.getInsuranceDocUrl().isEmpty()) riskScore += 20;
        }

        if ("Ownership Transfer".equalsIgnoreCase(app.getType())) {
            if (app.getRcTransferDocUrl() == null || app.getRcTransferDocUrl().isEmpty()) riskScore += 25;
            if (app.getExistingRcUrl() == null || app.getExistingRcUrl().isEmpty()) riskScore += 20;
        }

        // 2. Check fraud history via engine/chassis or vehicle number
        if (app.getVehicleNumber() != null && !app.getVehicleNumber().isEmpty()) {
            List<FraudCase> cases = fraudCaseRepository.findByVehicleNo(app.getVehicleNumber());
            for (FraudCase fc : cases) {
                if ("Open".equalsIgnoreCase(fc.getStatus()) || "Escalated".equalsIgnoreCase(fc.getStatus())) {
                    riskScore += 40;
                } else if ("Resolved".equalsIgnoreCase(fc.getStatus())) {
                    riskScore += 10;
                }
            }
        }

        // 3. Status related rules
        if ("REJECTED".equalsIgnoreCase(app.getStatus())) {
            riskScore += 20;
        }

        return Math.min(riskScore, 100);
    }
}
