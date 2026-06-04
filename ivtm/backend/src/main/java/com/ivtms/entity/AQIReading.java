package com.ivtms.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "aqi_readings")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AQIReading {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String location;
    private Integer aqiValue;
    private String primaryPollutant;
    private LocalDateTime timestamp;
    private String category; // e.g., Good, Moderate, Poor
    
    // ML inputs
    private Double pm25;
    private Double pm10;
    private Double temperature;
    
    // ML output
    private Double predictedAqi;
}
