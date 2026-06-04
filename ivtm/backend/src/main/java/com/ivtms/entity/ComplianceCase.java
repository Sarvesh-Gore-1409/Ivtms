package com.ivtms.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "compliance_cases", indexes = {
    @Index(name = "idx_comp_reg", columnList = "vehicleRegistrationNumber"),
    @Index(name = "idx_comp_status", columnList = "overallStatus")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ComplianceCase {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long vehicleId;

    @Column(nullable = false)
    private String vehicleRegistrationNumber;

    private String ownerName;
    private String insuranceStatus;
    private String pucStatus;
    private String taxStatus;
    private String fitnessStatus;
    private String overallStatus; // COMPLIANT, NON_COMPLIANT, PARTIAL
    private LocalDateTime lastChecked;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "compliance_issues", joinColumns = @JoinColumn(name = "compliance_case_id"))
    @Column(name = "issue")
    private List<String> openIssues;
}
