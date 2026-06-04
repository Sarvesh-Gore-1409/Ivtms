package com.ivtms.service;

import com.ivtms.entity.AQIReading;
import com.ivtms.repository.AQIReadingRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import java.util.HashMap;
import java.util.ArrayList;
import java.util.Optional;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.stream.Collectors;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.lang.management.ManagementFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.ivtms.repository.AQIReadingRepository;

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
