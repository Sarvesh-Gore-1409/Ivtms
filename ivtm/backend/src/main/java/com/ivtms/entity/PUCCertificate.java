package com.ivtms.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;

@Entity
@Table(name = "puc_certificates", indexes = {
    @Index(name = "idx_puc_status", columnList = "status"),
    @Index(name = "idx_puc_expiry", columnList = "expiry_date")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PUCCertificate {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(unique = true, nullable = false)
    private String certificateNumber;
    private LocalDate testDate;
    private LocalDate expiryDate;
    private Double carbonMonoxideLevel;
    private Double hydrocarbonLevel;
    private Double particulateMatterLevel;
    private Double nitrogenOxideLevel;
    private String centerName;
    private String result; // PASS, FAIL
    private String aqiZone;
    private String status; // ACTIVE, EXPIRED, NON_COMPLIANT
    private Double carbonDioxideLevel;
    private Integer rpm;
    private Double engineTemperature;
    private String fuelType;
    private String vehicleCategory;
    
    private String riskPrediction; // PASS, FAIL, HIGH RISK
    private String rejectionReason;
    
    @Transient
    private String analyzerStatus;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "inspector_id")
    private User inspector;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vehicle_id")
    private Vehicle vehicle;

    public String getIssuingCenter() { return this.centerName; }
    public void setIssuingCenter(String center) { this.centerName = center; }
    public LocalDate getIssueDate() { return this.testDate; }
    public void setIssueDate(LocalDate issueDate) { this.testDate = issueDate; }
    public String getEmissionResult() { return this.result; }
    public void setEmissionResult(String res) { this.result = res; }
    public String getVerificationStatus() { return this.status; }
    public void setVerificationStatus(String status) { this.status = status; }
    public String getVehicleRegistrationNumber() { return this.vehicle != null ? this.vehicle.getRegistrationNumber() : "N/A"; }
    public String getOwnerName() { return (this.vehicle != null && this.vehicle.getOwner() != null) ? this.vehicle.getOwner().getFullName() : "N/A"; }
}
