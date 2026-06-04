package com.ivtms.entity;

import jakarta.persistence.*;
import lombok.*;
import java.util.List;

@Entity
@Table(name = "vehicles", indexes = {
    @Index(name = "idx_vehicle_reg", columnList = "registrationNumber"),
    @Index(name = "idx_vehicle_owner", columnList = "user_id"),
    @Index(name = "idx_vehicle_op_status", columnList = "operationalStatus"),
    @Index(name = "idx_vehicle_fuel", columnList = "fuelType")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Vehicle {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String registrationNumber;

    @Column(nullable = false)
    private String manufacturer;

    private String model;
    private Integer manufacturingYear;
    private String engineNumber;
    private String chassisNumber;

    @Column(nullable = false)
    private String fuelType;

    private String status; // COMPLIANT, NON_COMPLIANT

    // Added vehicle specifications
    private String vehicleCategory; // Two Wheeler / Four Wheeler / Commercial / Heavy Vehicle
    private String color;
    private Integer seatingCapacity;
    private String vehicleType;
    private String operationalStatus; // ACTIVE, INACTIVE, SUSPENDED
    private String assignedDepot;


    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User owner;

    @OneToMany(mappedBy = "vehicle", cascade = CascadeType.ALL)
    private List<InsurancePolicy> insurancePolicies;

    @OneToMany(mappedBy = "vehicle", cascade = CascadeType.ALL)
    private List<PUCCertificate> pucCertificates;

    @OneToMany(mappedBy = "vehicle", cascade = CascadeType.ALL)
    private List<TaxRecord> taxRecords;

    @OneToMany(mappedBy = "vehicle", cascade = CascadeType.ALL)
    private List<Permit> permits;
}
