package com.ivtms.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "aqi_records")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AqiRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String region;

    @Column(nullable = false)
    private String depotName;

    private Integer aqiLevel;
    private String emissionCategory; // GOOD, MODERATE, UNHEALTHY, HAZARDOUS
    private LocalDateTime measuredAt;
    private Integer vehicleCount;
    private Integer nonCompliantVehicleCount;
    private Boolean alertTriggered;
}
