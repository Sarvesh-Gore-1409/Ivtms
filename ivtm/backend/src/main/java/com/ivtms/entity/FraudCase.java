package com.ivtms.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "fraud_cases")
@EntityListeners(FraudCaseEntityListener.class)
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FraudCase {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String vehicleNo;
    private String flagType; // Stolen Vehicle, Fake Insurance, Duplicate RC, Other
    private String reportedBy;
    private LocalDateTime reportedDate;
    private String severity; // High, Medium, Low
    private String status; // Open, Escalated, Resolved, Blacklisted
    private String details;
    private String remarks;

    private Integer riskScore;
    private String evidenceLinks;

    public String getCaseNumber() {
        return "FRD-" + (id != null ? id : "PENDING");
    }

    public String getVehicleRegistrationNumber() { return this.vehicleNo; }
    public void setVehicleRegistrationNumber(String reg) { this.vehicleNo = reg; }
    public String getOwnerName() { return this.reportedBy; }
    public void setOwnerName(String name) { this.reportedBy = name; }
    public String getFraudType() { return this.flagType; }
    public void setFraudType(String type) { this.flagType = type; }
    public String getInvestigationStatus() { return this.status; }
    public void setInvestigationStatus(String status) { this.status = status; }
    public String getReviewerComments() { return this.remarks; }
    public void setReviewerComments(String comments) { this.remarks = comments; }
}
