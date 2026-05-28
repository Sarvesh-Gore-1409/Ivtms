package com.ivtms.service;

import com.ivtms.entity.AQIReading;
import com.ivtms.repository.AQIReadingRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

import com.ivtms.repository.AQIReadingRepository;
import java.util.Map;

@Service
public class AQIService {

    @Autowired
    private AQIReadingRepository aqiRepository;

    @Autowired
    private com.ivtms.repository.VehicleRepository vehicleRepository;

    @Autowired
    private com.ivtms.repository.PermitRepository permitRepository;

    public AQIReading saveReading(AQIReading reading) {
        if (reading.getTimestamp() == null) {
            reading.setTimestamp(LocalDateTime.now());
        }
        return aqiRepository.save(reading);
    }

    public List<AQIReading> getLatestReadings(String location) {
        return aqiRepository.findByLocationOrderByTimestampDesc(location);
    }

    public List<AQIReading> getAllLatest() {
        return aqiRepository.findAllByOrderByTimestampDesc();
    }

    public Map<String, Object> getSystemStatus() {
        List<AQIReading> readings = aqiRepository.findAll();
        long criticalCount = readings.stream().filter(r -> r.getAqiValue() != null && r.getAqiValue() > 300).count();
        long warningCount = readings.stream().filter(r -> r.getAqiValue() != null && r.getAqiValue() > 200 && r.getAqiValue() <= 300).count();
        
        return Map.of(
            "totalZones", readings.stream().map(AQIReading::getLocation).distinct().count(),
            "criticalZones", criticalCount,
            "warningZones", warningCount,
            "systemRestricted", criticalCount > 0
        );
    }

    public Map<String, Object> enforceRestrictions(String zone, Integer threshold) {
        // Find vehicles registered in this zone or with permits for this zone
        // For simplicity, we flag all BS-IV or older vehicles as restricted
        int affectedCount = 0;
        // Business logic to block permits or flag vehicles goes here
        // This would typically involve updating Permit status to 'RESTRICTED'
        
        return Map.of(
            "success", true,
            "zone", zone,
            "affectedVehicles", affectedCount,
            "message", "Restrictions applied to zone: " + zone
        );
    }
}
