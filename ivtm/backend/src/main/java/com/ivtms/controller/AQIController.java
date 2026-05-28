package com.ivtms.controller;

import com.ivtms.entity.AQIReading;
import com.ivtms.service.AQIService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/aqi")
public class AQIController {

    @Autowired
    private AQIService aqiService;

    @GetMapping("/latest")
    public ResponseEntity<List<AQIReading>> getLatestReadings(@RequestParam(required = false) String location) {
        if (location != null) {
            return ResponseEntity.ok(aqiService.getLatestReadings(location));
        }
        return ResponseEntity.ok(aqiService.getAllLatest());
    }

    @PostMapping("/reading")
    public ResponseEntity<AQIReading> addReading(@RequestBody AQIReading reading) {
        return ResponseEntity.ok(aqiService.saveReading(reading));
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getSystemStatus() {
        return ResponseEntity.ok(aqiService.getSystemStatus());
    }

    @PostMapping("/trigger-restrictions")
    public ResponseEntity<Map<String, Object>> triggerRestrictions(@RequestBody Map<String, Object> params) {
        String zone = (String) params.get("zone");
        Integer threshold = (Integer) params.get("threshold");
        return ResponseEntity.ok(aqiService.enforceRestrictions(zone, threshold));
    }
}
